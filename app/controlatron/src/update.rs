//! In-app update from GitHub releases.
//!
//! The Java bridge (com.mouha.switchpad.rust.UpdateBridge) checks the latest
//! release quietly, picks the APK that matches the build installed on this
//! phone (universal, arm64-only or armv7-only), downloads it and hands it to
//! Android's PackageInstaller. This module only carries the state between that
//! bridge and the settings screen.

use android_activity::AndroidApp;
use std::os::raw::c_char;

use crate::hid::{clear_exc, env_for};

pub const ST_IDLE: i32 = 0;
pub const ST_CHECKING: i32 = 1;
pub const ST_UP_TO_DATE: i32 = 2;
pub const ST_AVAILABLE: i32 = 3;
pub const ST_DOWNLOADING: i32 = 4;
pub const ST_INSTALLING: i32 = 5;
pub const ST_FAILED: i32 = 6;
pub const ST_NEED_PERMISSION: i32 = 7;
pub const ST_NEED_OVERLAY: i32 = 8;
pub const ST_NEED_UNINSTALL: i32 = 9;

fn cstr(s: &'static [u8]) -> *const c_char {
    s.as_ptr() as *const c_char
}

unsafe fn jstr(env: *mut jni_sys::JNIEnv, t: &jni_sys::JNINativeInterface_, js: jni_sys::jstring) -> String {
    let mut text = String::new();
    if !js.is_null() {
        if let Some(get_chars) = t.GetStringUTFChars {
            if let Some(rel) = t.ReleaseStringUTFChars {
                let p = get_chars(env, js, std::ptr::null_mut());
                if !p.is_null() {
                    if let Ok(s) = std::ffi::CStr::from_ptr(p).to_str() {
                        text = s.to_string();
                    }
                    rel(env, js, p);
                }
            }
        }
        clear_exc(t, env);
        (t.DeleteLocalRef.unwrap())(env, js);
    }
    text
}

pub struct Update {
    vm: *mut jni_sys::JavaVM,
    class: jni_sys::jclass,
    m_start: jni_sys::jmethodID,
    m_refresh: jni_sys::jmethodID,
    m_install: jni_sys::jmethodID,
    m_state: jni_sys::jmethodID,
    m_progress: jni_sys::jmethodID,
    m_version: jni_sys::jmethodID,
    m_asset: jni_sys::jmethodID,
    m_notes: jni_sys::jmethodID,
    pub state: i32,
    pub progress: i32,
    pub version: String,
    pub asset: String,
    pub notes: String,
}

impl Update {
    pub fn new(app: &AndroidApp) -> Option<Update> {
        let vm = app.vm_as_ptr() as *mut jni_sys::JavaVM;
        let activity = app.activity_as_ptr() as jni_sys::jobject;
        if vm.is_null() || activity.is_null() {
            log::warn!("update: missing vm or activity");
            return None;
        }
        unsafe {
            let (env, t) = env_for(vm)?;
            let act_class = (t.GetObjectClass.unwrap())(env, activity);
            let get_loader = (t.GetMethodID.unwrap())(
                env,
                act_class,
                cstr(b"getClassLoader\0"),
                cstr(b"()Ljava/lang/ClassLoader;\0"),
            );
            if get_loader.is_null() {
                clear_exc(t, env);
                return None;
            }
            let loader = (t.CallObjectMethod.unwrap())(env, activity, get_loader);
            clear_exc(t, env);
            if loader.is_null() {
                return None;
            }
            let loader_class = (t.FindClass.unwrap())(env, cstr(b"java/lang/ClassLoader\0"));
            clear_exc(t, env);
            let load_class = (t.GetMethodID.unwrap())(
                env,
                loader_class,
                cstr(b"loadClass\0"),
                cstr(b"(Ljava/lang/String;)Ljava/lang/Class;\0"),
            );
            if load_class.is_null() {
                clear_exc(t, env);
                return None;
            }
            let name = (t.NewStringUTF.unwrap())(env, cstr(b"com.mouha.switchpad.rust.UpdateBridge\0"));
            let local = (t.CallObjectMethod.unwrap())(env, loader, load_class, name);
            clear_exc(t, env);
            if local.is_null() {
                log::warn!("update: UpdateBridge class not found");
                return None;
            }
            let class = (t.NewGlobalRef.unwrap())(env, local) as jni_sys::jclass;
            (t.DeleteLocalRef.unwrap())(env, local);
            (t.DeleteLocalRef.unwrap())(env, name);
            if class.is_null() {
                return None;
            }

            let sm = |name: &'static [u8], sig: &'static [u8]| -> jni_sys::jmethodID {
                let id = (t.GetStaticMethodID.unwrap())(env, class, cstr(name), cstr(sig));
                clear_exc(t, env);
                id
            };
            let m_init = sm(b"init\0", b"(Landroid/app/Activity;)V\0");
            let m_start = sm(b"start\0", b"()V\0");
            let m_refresh = sm(b"refresh\0", b"()V\0");
            let m_install = sm(b"install\0", b"()V\0");
            let m_state = sm(b"state\0", b"()I\0");
            let m_progress = sm(b"progress\0", b"()I\0");
            let m_version = sm(b"version\0", b"()Ljava/lang/String;\0");
            let m_asset = sm(b"asset\0", b"()Ljava/lang/String;\0");
            let m_notes = sm(b"notes\0", b"()Ljava/lang/String;\0");
            if m_init.is_null() || m_start.is_null() || m_state.is_null() || m_progress.is_null() {
                log::warn!("update: method lookup failed");
                return None;
            }
            (t.CallStaticVoidMethod.unwrap())(env, class, m_init, activity);
            clear_exc(t, env);
            log::info!("update: Java bridge ready");

            Some(Update {
                vm,
                class,
                m_start,
                m_refresh,
                m_install,
                m_state,
                m_progress,
                m_version,
                m_asset,
                m_notes,
                state: ST_IDLE,
                progress: 0,
                version: String::new(),
                asset: String::new(),
                notes: String::new(),
            })
        }
    }

    fn env(&self) -> Option<(*mut jni_sys::JNIEnv, &'static jni_sys::JNINativeInterface_)> {
        unsafe { env_for(self.vm) }
    }

    fn call_void(&self, id: jni_sys::jmethodID) {
        if id.is_null() {
            return;
        }
        if let Some((env, t)) = self.env() {
            unsafe {
                (t.CallStaticVoidMethod.unwrap())(env, self.class, id);
                clear_exc(t, env);
            }
        }
    }

    /// Quiet check at start (the bridge limits how often it hits GitHub).
    pub fn start(&mut self) {
        self.call_void(self.m_start);
        self.poll();
    }

    /// Called when the app resumes: continue a pending install or overlay
    /// permission, or run a quiet check.
    pub fn refresh(&self) {
        self.call_void(self.m_refresh);
    }

    /// User tapped the update row.
    pub fn install(&self) {
        self.call_void(self.m_install);
    }

    /// Refresh the cached state from the Java bridge. Call about every 200 ms.
    pub fn poll(&mut self) {
        if self.m_state.is_null() || self.m_progress.is_null() {
            return;
        }
        let Some((env, t)) = self.env() else {
            return;
        };
        unsafe {
            self.state = (t.CallStaticIntMethod.unwrap())(env, self.class, self.m_state);
            clear_exc(t, env);
            self.progress = (t.CallStaticIntMethod.unwrap())(env, self.class, self.m_progress);
            clear_exc(t, env);
            if !self.m_version.is_null() {
                let js = (t.CallStaticObjectMethod.unwrap())(env, self.class, self.m_version);
                clear_exc(t, env);
                self.version = jstr(env, t, js);
            }
            if !self.m_asset.is_null() {
                let js = (t.CallStaticObjectMethod.unwrap())(env, self.class, self.m_asset);
                clear_exc(t, env);
                self.asset = jstr(env, t, js);
            }
            if !self.m_notes.is_null() {
                let js = (t.CallStaticObjectMethod.unwrap())(env, self.class, self.m_notes);
                clear_exc(t, env);
                self.notes = jstr(env, t, js);
            }
        }
    }
}
