//! Android platform glue: fullscreen immersive mode via JNI, the same calls
//! as Java applyImmersiveMode().
//!
//! The calls run on the native thread, so every JNI call checks and clears
//! pending Java exceptions (for example ViewRootImpl rejecting a window
//! attribute change from a non-UI thread). A pending exception would make
//! the next android-activity JNI call abort the process.

use android_activity::{AndroidApp, WindowManagerFlags};
use std::os::raw::c_void;

/// Keeps the screen awake while the pad is open (window flag, works on every
/// Android version from API 29 up).
pub fn apply_keep_screen_on(app: &AndroidApp, on: bool) {
    if on {
        app.set_window_flags(WindowManagerFlags::KEEP_SCREEN_ON, WindowManagerFlags::empty());
    } else {
        app.set_window_flags(WindowManagerFlags::empty(), WindowManagerFlags::KEEP_SCREEN_ON);
    }
}

unsafe fn clear_exc(t: &jni_sys::JNINativeInterface_, env: *mut jni_sys::JNIEnv, what: &str) -> bool {
    if let Some(check) = t.ExceptionCheck {
        if check(env) != 0 {
            log::warn!("jni exception in {what}; cleared");
            if let Some(clear) = t.ExceptionClear {
                clear(env);
            }
            return true;
        }
    }
    false
}

pub unsafe fn apply_immersive(app: &AndroidApp) {
    let vm = app.vm_as_ptr() as *mut jni_sys::JavaVM;
    if vm.is_null() {
        return;
    }
    let vm_iface = &**vm;
    let mut env_raw: *mut c_void = std::ptr::null_mut();
    let get_env = vm_iface.GetEnv.unwrap();
    if get_env(vm, &mut env_raw, jni_sys::JNI_VERSION_1_6) != jni_sys::JNI_OK {
        let attach = vm_iface.AttachCurrentThread.unwrap();
        if attach(vm, &mut env_raw, std::ptr::null_mut()) != jni_sys::JNI_OK {
            log::warn!("immersive: attach failed");
            return;
        }
    }
    if env_raw.is_null() {
        return;
    }
    let env_ptr = env_raw as *mut jni_sys::JNIEnv;
    let vtable = *(env_ptr as *const jni_sys::JNIEnv);
    let t = &*vtable;
    let activity = app.activity_as_ptr() as jni_sys::jobject;
    if activity.is_null() {
        return;
    }

    let cstr = |s: &'static [u8]| s.as_ptr() as *const std::os::raw::c_char;

    let act_class = (t.GetObjectClass.unwrap())(env_ptr, activity);
    let get_window = (t.GetMethodID.unwrap())(
        env_ptr,
        act_class,
        cstr(b"getWindow\0"),
        cstr(b"()Landroid/view/Window;\0"),
    );
    if get_window.is_null() {
        clear_exc(t, env_ptr, "getWindow id");
        log::warn!("immersive: getWindow missing");
        return;
    }
    let window = (t.CallObjectMethod.unwrap())(env_ptr, activity, get_window);
    clear_exc(t, env_ptr, "getWindow");
    if window.is_null() {
        log::warn!("immersive: window null");
        return;
    }
    let window_class = (t.FindClass.unwrap())(env_ptr, cstr(b"android/view/Window\0"));
    clear_exc(t, env_ptr, "FindClass Window");

    // window.setDecorFitsSystemWindows(false);
    let set_decor = (t.GetMethodID.unwrap())(
        env_ptr,
        window_class,
        cstr(b"setDecorFitsSystemWindows\0"),
        cstr(b"(Z)V\0"),
    );
    if !set_decor.is_null() {
        (t.CallVoidMethod.unwrap())(env_ptr, window, set_decor, 0i32);
        clear_exc(t, env_ptr, "setDecorFitsSystemWindows");
    } else {
        clear_exc(t, env_ptr, "setDecorFitsSystemWindows id");
    }

    // WindowInsetsController controller = window.getInsetsController();
    let get_ctl = (t.GetMethodID.unwrap())(
        env_ptr,
        window_class,
        cstr(b"getInsetsController\0"),
        cstr(b"()Landroid/view/WindowInsetsController;\0"),
    );
    let mut controller = std::ptr::null_mut();
    if !get_ctl.is_null() {
        controller = (t.CallObjectMethod.unwrap())(env_ptr, window, get_ctl);
        clear_exc(t, env_ptr, "getInsetsController");
    } else {
        clear_exc(t, env_ptr, "getInsetsController id");
    }

    if !controller.is_null() {
        let ctl_class = (t.FindClass.unwrap())(env_ptr, cstr(b"android/view/WindowInsetsController\0"));
        clear_exc(t, env_ptr, "FindClass WindowInsetsController");
        if !ctl_class.is_null() {
            let m_hide = (t.GetMethodID.unwrap())(env_ptr, ctl_class, cstr(b"hide\0"), cstr(b"(I)V\0"));
            if !m_hide.is_null() {
                (t.CallVoidMethod.unwrap())(env_ptr, controller, m_hide, 7i32);
                clear_exc(t, env_ptr, "hide");
            } else {
                clear_exc(t, env_ptr, "hide id");
            }
            let m_beh = (t.GetMethodID.unwrap())(
                env_ptr,
                ctl_class,
                cstr(b"setSystemBarsBehavior\0"),
                cstr(b"(I)V\0"),
            );
            if !m_beh.is_null() {
                (t.CallVoidMethod.unwrap())(env_ptr, controller, m_beh, 2i32);
                clear_exc(t, env_ptr, "setSystemBarsBehavior");
            } else {
                clear_exc(t, env_ptr, "setSystemBarsBehavior id");
            }
        }
    } else {
        // API < 30 fallback: decorView.setSystemUiVisibility(0x1706).
        let get_decor = (t.GetMethodID.unwrap())(
            env_ptr,
            window_class,
            cstr(b"getDecorView\0"),
            cstr(b"()Landroid/view/View;\0"),
        );
        if !get_decor.is_null() {
            let decor = (t.CallObjectMethod.unwrap())(env_ptr, window, get_decor);
            clear_exc(t, env_ptr, "getDecorView");
            let view_class = (t.FindClass.unwrap())(env_ptr, cstr(b"android/view/View\0"));
            clear_exc(t, env_ptr, "FindClass View");
            if !decor.is_null() && !view_class.is_null() {
                let m_vis = (t.GetMethodID.unwrap())(
                    env_ptr,
                    view_class,
                    cstr(b"setSystemUiVisibility\0"),
                    cstr(b"(I)V\0"),
                );
                if !m_vis.is_null() {
                    (t.CallVoidMethod.unwrap())(env_ptr, decor, m_vis, 0x1706i32);
                    clear_exc(t, env_ptr, "setSystemUiVisibility");
                }
            }
        } else {
            clear_exc(t, env_ptr, "getDecorView id");
        }
    }

    // Cutout: layoutInDisplayCutoutMode = SHORT_EDGES (same as Java cutoutOn).
    let lp_class = (t.FindClass.unwrap())(env_ptr, cstr(b"android/view/WindowManager$LayoutParams\0"));
    clear_exc(t, env_ptr, "FindClass LayoutParams");
    if !lp_class.is_null() {
        let m_attrs = (t.GetMethodID.unwrap())(
            env_ptr,
            window_class,
            cstr(b"getAttributes\0"),
            cstr(b"()Landroid/view/WindowManager$LayoutParams;\0"),
        );
        if !m_attrs.is_null() {
            let lp = (t.CallObjectMethod.unwrap())(env_ptr, window, m_attrs);
            clear_exc(t, env_ptr, "getAttributes");
            if !lp.is_null() {
                let fid = (t.GetFieldID.unwrap())(
                    env_ptr,
                    lp_class,
                    cstr(b"layoutInDisplayCutoutMode\0"),
                    cstr(b"I\0"),
                );
                if !fid.is_null() {
                    (t.SetIntField.unwrap())(env_ptr, lp, fid, 1i32);
                    let m_set_attrs = (t.GetMethodID.unwrap())(
                        env_ptr,
                        window_class,
                        cstr(b"setAttributes\0"),
                        cstr(b"(Landroid/view/WindowManager$LayoutParams;)V\0"),
                    );
                    if !m_set_attrs.is_null() {
                        (t.CallVoidMethod.unwrap())(env_ptr, window, m_set_attrs, lp);
                        // This one may be rejected off the UI thread; clear it.
                        clear_exc(t, env_ptr, "setAttributes");
                    }
                }
            }
        }
    }
}

/// Asks the window to run at the highest refresh rate the display supports.
/// The work runs on the UI thread inside HidBridge.maxRefresh(Activity).
pub unsafe fn apply_max_refresh(app: &AndroidApp) {
    let vm = app.vm_as_ptr() as *mut jni_sys::JavaVM;
    let activity = app.activity_as_ptr() as jni_sys::jobject;
    if vm.is_null() || activity.is_null() {
        return;
    }
    let vm_iface = &**vm;
    let mut env_raw: *mut c_void = std::ptr::null_mut();
    let get_env = vm_iface.GetEnv.unwrap();
    if get_env(vm, &mut env_raw, jni_sys::JNI_VERSION_1_6) != jni_sys::JNI_OK {
        let attach = vm_iface.AttachCurrentThread.unwrap();
        if attach(vm, &mut env_raw, std::ptr::null_mut()) != jni_sys::JNI_OK {
            return;
        }
    }
    if env_raw.is_null() {
        return;
    }
    let env_ptr = env_raw as *mut jni_sys::JNIEnv;
    let vtable = *(env_ptr as *const jni_sys::JNIEnv);
    let t = &*vtable;
    let cstr = |s: &'static [u8]| s.as_ptr() as *const std::os::raw::c_char;

    // app classes live in the APK class loader, not the system one
    let act_class = (t.GetObjectClass.unwrap())(env_ptr, activity);
    let get_loader = (t.GetMethodID.unwrap())(
        env_ptr,
        act_class,
        cstr(b"getClassLoader\0"),
        cstr(b"()Ljava/lang/ClassLoader;\0"),
    );
    if get_loader.is_null() {
        clear_exc(t, env_ptr, "getClassLoader id");
        return;
    }
    let loader = (t.CallObjectMethod.unwrap())(env_ptr, activity, get_loader);
    if clear_exc(t, env_ptr, "getClassLoader") || loader.is_null() {
        return;
    }
    let loader_class = (t.FindClass.unwrap())(env_ptr, cstr(b"java/lang/ClassLoader\0"));
    clear_exc(t, env_ptr, "FindClass ClassLoader");
    if loader_class.is_null() {
        return;
    }
    let load_class = (t.GetMethodID.unwrap())(
        env_ptr,
        loader_class,
        cstr(b"loadClass\0"),
        cstr(b"(Ljava/lang/String;)Ljava/lang/Class;\0"),
    );
    if load_class.is_null() {
        clear_exc(t, env_ptr, "loadClass id");
        return;
    }
    let name = (t.NewStringUTF.unwrap())(env_ptr, cstr(b"com.mouha.switchpad.rust.HidBridge\0"));
    let local = (t.CallObjectMethod.unwrap())(env_ptr, loader, load_class, name);
    if clear_exc(t, env_ptr, "loadClass HidBridge") || local.is_null() {
        return;
    }
    let m_refresh = (t.GetStaticMethodID.unwrap())(
        env_ptr,
        local,
        cstr(b"maxRefresh\0"),
        cstr(b"(Landroid/app/Activity;)V\0"),
    );
    if !clear_exc(t, env_ptr, "maxRefresh id") && !m_refresh.is_null() {
        (t.CallStaticVoidMethod.unwrap())(env_ptr, local, m_refresh, activity);
        clear_exc(t, env_ptr, "maxRefresh");
    }
    (t.DeleteLocalRef.unwrap())(env_ptr, local);
    (t.DeleteLocalRef.unwrap())(env_ptr, name);
}
