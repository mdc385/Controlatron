//! Controlatron Rust app.
//!
//! Modules:
//!   config   settings, themes, palette and persistence
//!   geom     pad layout (Java recompute formulas)
//!   art      embedded artwork and drawing helpers
//!   text     font shaping and rasterizing
//!   input    pad touch rules
//!   pad      pad renderer (exact Java v8.1 port)
//!   platform fullscreen immersive JNI calls
//!   ui       menu drawer and settings pages
//!   update   GitHub update check, download and install

#![allow(clippy::missing_safety_doc)]

mod art;
mod config;
mod geom;
mod hid;
mod i18n;
mod i18n_extra;
mod input;
mod mouse;
mod pad;
mod platform;
mod splash;
mod text;
mod ui;
mod update;

use android_activity::input::{InputEvent, KeyAction, Keycode};
use android_activity::{AndroidApp, InputStatus, MainEvent, PollEvent};
use std::path::PathBuf;
use std::sync::OnceLock;
use std::time::{Duration, Instant};

use config::Config;
use geom::*;
use hid::{Hid, ST_CONNECTED};
use input::{handle_motion, Input};
use mouse::Mouse;
use pad::Renderer;
use platform::{apply_immersive, apply_keep_screen_on};
use splash::Splash;
use ui::Ui;
use update::Update;

const TAG: &str = "ControlatronRust";

/// Where the panic hook writes the crash note (set once at startup).
static CRASH_PATH: OnceLock<PathBuf> = OnceLock::new();

/// Reads and removes old crash notes from the previous run.
fn take_crash_note(data_dir: &std::path::Path) -> Option<String> {
    let mut found: Option<String> = None;
    for name in ["last_crash.txt", "crash_java.txt"] {
        let p = data_dir.join(name);
        if let Ok(text) = std::fs::read_to_string(&p) {
            if found.is_none() && !text.trim().is_empty() {
                found = Some(text);
            }
            let _ = std::fs::remove_file(&p);
        }
    }
    found
}

#[no_mangle]
pub extern "C" fn android_main(app: AndroidApp) {
    android_logger::init_once(
        android_logger::Config::default()
            .with_tag(TAG)
            .with_max_level(log::LevelFilter::Info),
    );
    let data_dir: PathBuf = app
        .internal_data_path()
        .unwrap_or_else(|| PathBuf::from("."));
    let _ = CRASH_PATH.set(data_dir.join("last_crash.txt"));

    // Keep panic text in logcat and in a file so the next start can tell
    // the user that the app recovered and where the log is.
    std::panic::set_hook(Box::new(|info| {
        log::error!("panic: {info}");
        let loc = info
            .location()
            .map(|l| format!("{}:{}:{}", l.file(), l.line(), l.column()))
            .unwrap_or_else(|| "?".to_string());
        if let Some(p) = CRASH_PATH.get() {
            let _ = std::fs::write(p, format!("panic at {loc}\n{info}\n"));
        }
    }));

    let cfg_path: PathBuf = data_dir.join("controlatron-rust.cfg");
    let mut cfg = Config::load(&cfg_path);
    log::info!("Controlatron Rust starting (cfg {:?})", cfg_path);

    let mut renderer = Renderer::new(cfg);
    let mut input = Input::new();
    let mut mouse = Mouse::new();
    let mut ui = Ui::new();
    ui.set_devices(&load_devices(&cfg_path), &load_names(&cfg_path));
    if let Some(note) = take_crash_note(&data_dir) {
        log::warn!("previous run crashed: {}", note.trim());
        ui.show_crash();
    }
    let mut splash = Splash::new(cfg.show_splash);
    let mut geometry: Option<Geometry> = None;
    let mut running = true;
    let mut need_draw = true;
    let mut overlay_prev = false;
    let mut want_immersive = true;
    let mut want_keep = true;
    let mut want_refresh = false;
    let mut cfg_dirty = false;
    let mut need_save = false;
    let mut cfg_dirty_at = Instant::now();
    let mut keep_applied = cfg.keep_screen_on;
    let mut last_tick = Instant::now();
    let mut hid_mouse = false;
    let mut hid = Hid::new(&app);
    if let Some(h) = hid.as_mut() {
        h.start(&cfg);
        if cfg.mouse_mode {
            hid_mouse = true;
            h.set_mode(1);
        }
        ui.set_connection(
            h.state,
            &h.host,
            h.sent,
            h.failed,
            h.latency_ms,
            h.connected_secs(),
            h.reconnects,
        );
    }
    // Quiet GitHub update check; never opens a dialog by itself.
    let mut upd = Update::new(&app);
    if let Some(u) = upd.as_mut() {
        u.start();
    }
    // Set when the overlay closes on an event that is not an Up/Cancel: the
    // pad ignores that finger until it lifts, so UI taps never fall through.
    let mut pad_block = false;
    let mut last_poll = Instant::now();
    let mut last_upd_poll = Instant::now();
    let mut last_bt_list = Instant::now();
    let mut last_prompt = Instant::now();
    let mut rename_slot: Option<usize> = None;
    let mut turbo_on = false;
    let mut turbo_t = Instant::now();
    let mut last_report = [0u8; 7];
    let mut have_report = false;
    let mut last_auto_host = String::new();
    let mut last_send = Instant::now();
    let mut last_activity = Instant::now();
    let mut snoozed = false;
    let mut conn_snapshot = (ui_conn_state(&ui), String::new(), 0, 0);

    while running {
        let turbo_any = cfg.turbo_mask != 0
            && !cfg.mouse_mode
            && hid.as_ref().map_or(false, |h| h.state == ST_CONNECTED)
            && turbo_face_pressed(&input, &cfg);
        let timeout = if need_draw || ui.is_animating() || splash.active() {
            // About 60 frames per second while something moves. Input events
            // still wake the loop at once, so touch response is not capped.
            // Half the old rate: less CPU and battery on old phones.
            Duration::from_millis(16)
        } else if turbo_any {
            Duration::from_millis(10)
        } else if need_save {
            Duration::from_millis(80)
        } else if snoozed {
            Duration::from_millis(900)
        } else {
            Duration::from_millis(250)
        };
        app.poll_events(Some(timeout), |event| match event {
            PollEvent::Main(MainEvent::InitWindow { .. }) => {
                renderer.invalidate_window();
                need_draw = true;
                want_immersive = true;
                want_keep = true;
            }
            PollEvent::Main(MainEvent::WindowResized { .. }) => {
                need_draw = true;
            }
            PollEvent::Main(MainEvent::RedrawNeeded { .. }) => {
                need_draw = true;
            }
            PollEvent::Main(MainEvent::Resume { .. }) => {
                need_draw = true;
                want_immersive = true;
                want_keep = true;
                want_refresh = true;
            }
            PollEvent::Main(MainEvent::Pause) | PollEvent::Main(MainEvent::Stop) => {
                if let Some(g) = geometry.as_ref() {
                    input.release_all(g);
                }
                // Flush pending settings now so a kill in background keeps them.
                if cfg_dirty || need_save {
                    cfg_dirty = false;
                    need_save = false;
                    cfg.save(&cfg_path);
                }
                need_draw = true;
            }
            PollEvent::Main(MainEvent::Destroy) => {
                if let Some(h) = hid.as_ref() {
                    h.shutdown();
                }
                running = false;
            }
            PollEvent::Main(MainEvent::InputAvailable) => {
                if let Ok(mut iter) = app.input_events_iter() {
                    loop {
                        let more = iter.next(|ev| {
                            match ev {
                            InputEvent::MotionEvent(m) => {
                                last_activity = Instant::now();
                                if snoozed {
                                    let action = m.action();
                                    if matches!(
                                        action,
                                        android_activity::input::MotionAction::Down
                                            | android_activity::input::MotionAction::PointerDown
                                            | android_activity::input::MotionAction::Move
                                    ) {
                                        snoozed = false;
                                        last_activity = Instant::now();
                                        if let Some(g) = geometry.as_ref() {
                                            input.release_all(g);
                                        }
                                        mouse.reset();
                                        have_report = false;
                                        last_report = [0u8; 7];
                                        want_keep = true;
                                        need_draw = true;
                                        log::info!("snooze off");
                                    }
                                    return InputStatus::Handled;
                                }
                                if ui.is_open() {
                                    // The pad must never receive touches while the
                                    // overlay is visible, and must not keep a
                                    // pressed control from an earlier finger.
                                    if let Some(g) = geometry.as_ref() {
                                        input.release_all(g);
                                    }
                                    mouse.reset();
                                    let action = m.action();
                                    let idx = m.pointer_index();
                                    let ptr = m.pointer_at_index(idx);
                                    let pid = ptr.pointer_id();
                                    let outcome = ui.on_touch(action, pid, ptr.x(), ptr.y(), &mut cfg);
                                    if outcome.changed {
                                        cfg_dirty = true;
                                        need_draw = true;
                                    }
                                    // Light tick when a slider steps to a new value.
                                    if outcome.changed
                                        && outcome.action.is_none()
                                        && cfg.haptics
                                        && last_tick.elapsed() >= Duration::from_millis(70)
                                    {
                                        last_tick = Instant::now();
                                        if let Some(h) = hid.as_ref() {
                                            let amp = ((90 * cfg.haptic_pct + 50) / 100).clamp(10, 255);
                                            h.haptic(6, amp);
                                        }
                                    }
                                    if let Some(act) = outcome.action {
                                        let applied = ui::apply_action(&act, &mut cfg, &mut ui);
                                        if applied.changed {
                                            cfg_dirty = true;
                                            need_draw = true;
                                        }
                                        if applied.pair {
                                            if let Some(h) = hid.as_ref() {
                                                h.pairing();
                                            }
                                        }
                                        if applied.permission {
                                            if let Some(h) = hid.as_ref() {
                                                h.request_perm();
                                            }
                                        }
                                        if applied.update {
                                            if let Some(u) = upd.as_ref() {
                                                u.install();
                                            }
                                            need_draw = true;
                                        }
                                        if applied.reset_stats {
                                            if let Some(h) = hid.as_ref() {
                                                h.reset_stats();
                                            }
                                            need_draw = true;
                                        }
                                        if applied.test_haptic {
                                            if let Some(h) = hid.as_ref() {
                                                let amp = ((255 * cfg.haptic_pct + 50) / 100).clamp(20, 255);
                                                h.haptic(cfg.haptic_ms.clamp(1, 60), amp);
                                            }
                                        }
                                        if let Some(slot) = applied.save_profile {
                                            let p = cfg_path.with_file_name(format!("profile{}.cfg", slot + 1));
                                            cfg.save(&p);
                                            // Remember the connected PC so the slot loads again
                                            // by itself when that PC connects.
                                            let host = hid.as_ref().map(|h| h.host.clone()).unwrap_or_default();
                                            let dp = cfg_path.with_file_name(format!("profile{}.dev", slot + 1));
                                            let _ = std::fs::write(&dp, host.trim());
                                            ui.set_devices(&load_devices(&cfg_path), &load_names(&cfg_path));
                                            ui.show_toast(toast_saved(&cfg, slot + 1));
                                            log::info!("profile {} saved", slot + 1);
                                            need_draw = true;
                                        }
                                        if let Some(slot) = applied.load_profile {
                                            let p = cfg_path.with_file_name(format!("profile{}.cfg", slot + 1));
                                            if p.exists() {
                                                let loaded = Config::load(&p);
                                                cfg.copy_tuning_from(&loaded);
                                                cfg_dirty = true;
                                                ui.show_toast(toast_loaded(&cfg, slot + 1));
                                                log::info!("profile {} loaded", slot + 1);
                                            } else {
                                                ui.show_toast(toast_empty(&cfg));
                                            }
                                            need_draw = true;
                                        }
                                        if applied.share_crash {
                                            if let Some(h) = hid.as_ref() {
                                                h.share_crash();
                                            }
                                            need_draw = true;
                                        }
                                        if applied.share_diag {
                                            if let Some(h) = hid.as_ref() {
                                                let text = diag_report(&cfg, h);
                                                h.share_text("R-Controlatron diagnostics", &text);
                                            }
                                            need_draw = true;
                                        }
                                        if let Some(slot) = applied.rename_profile {
                                            let names = load_names(&cfg_path);
                                            let devs = load_devices(&cfg_path);
                                            let cur = if !names[slot].trim().is_empty() {
                                                names[slot].clone()
                                            } else {
                                                devs[slot].clone()
                                            };
                                            rename_slot = Some(slot);
                                            if let Some(h) = hid.as_ref() {
                                                h.prompt_text(
                                                    i18n::tr(cfg.lang(), "Rename profile", "إعادة تسمية الملف"),
                                                    cur.trim(),
                                                );
                                            }
                                        }
                                        if let Some(slot) = applied.delete_profile {
                                            for ext in ["cfg", "dev", "name"] {
                                                let _ = std::fs::remove_file(
                                                    cfg_path.with_file_name(format!(
                                                        "profile{}.{}",
                                                        slot + 1,
                                                        ext
                                                    )),
                                                );
                                            }
                                            ui.set_devices(&load_devices(&cfg_path), &load_names(&cfg_path));
                                            ui.show_toast(
                                                i18n::tr(cfg.lang(), "Profile deleted", "تم حذف الملف")
                                                    .to_string(),
                                            );
                                            need_draw = true;
                                        }
                                        if let Some(addr) = applied.connect_bt.as_ref() {
                                            if let Some(h) = hid.as_ref() {
                                                h.connect_addr(addr);
                                            }
                                            need_draw = true;
                                        }
                                        // Short tick on every UI button tap.
                                        if cfg.haptics {
                                            if let Some(h) = hid.as_ref() {
                                                let amp = ((120 * cfg.haptic_pct + 50) / 100).clamp(10, 255);
                                                h.haptic(cfg.haptic_ms.clamp(1, 20), amp);
                                            }
                                        }
                                        if applied.close || !ui.is_open() {
                                            if let Some(g) = geometry.as_ref() {
                                                input.release_all(g);
                                            }
                                            let lifted = matches!(
                                                action,
                                                android_activity::input::MotionAction::Up
                                                    | android_activity::input::MotionAction::PointerUp
                                                    | android_activity::input::MotionAction::Cancel
                                            );
                                            pad_block = !lifted;
                                            need_draw = true;
                                        }
                                    }
                                    if outcome.redraw || ui.is_animating() {
                                        need_draw = true;
                                    }
                                } else if let Some(g) = geometry.as_ref() {
                                    if splash.active() {
                                        let action = m.action();
                                        if matches!(
                                            action,
                                            android_activity::input::MotionAction::Down
                                                | android_activity::input::MotionAction::PointerDown
                                        ) {
                                            splash.skip();
                                            splash = Splash::new(false);
                                        }
                                        input.release_all(g);
                                        need_draw = true;
                                    } else if pad_block {
                                        let action = m.action();
                                        if matches!(
                                            action,
                                            android_activity::input::MotionAction::Up
                                                | android_activity::input::MotionAction::PointerUp
                                                | android_activity::input::MotionAction::Cancel
                                        ) {
                                            pad_block = false;
                                        }
                                        input.release_all(g);
                                    } else if cfg.mouse_mode {
                                        let (redraw, menu_tapped) = mouse.touch(m, &cfg, g.w, g.h);
                                        if menu_tapped {
                                            mouse.reset();
                                            ui.open_menu();
                                            need_draw = true;
                                        } else if redraw {
                                            need_draw = true;
                                        }
                                    } else {
                                        let before = input.pressed;
                                        let (redraw, menu_tapped) = handle_motion(&mut input, g, &cfg, m);
                                        if cfg.haptics {
                                            let new_press = (0..before.len())
                                                .any(|i| input.pressed[i] && !before[i]);
                                            if new_press {
                                                if let Some(h) = hid.as_ref() {
                                                    let amp = ((165 * cfg.haptic_pct + 50) / 100).clamp(10, 255);
                                                    h.haptic(cfg.haptic_ms.clamp(1, 60), amp);
                                                }
                                            }
                                        }
                                        if menu_tapped {
                                            ui.open_menu();
                                            need_draw = true;
                                        } else if redraw {
                                            need_draw = true;
                                        }
                                    }
                                }
                            }
                            InputEvent::KeyEvent(k) => {
                                last_activity = Instant::now();
                                if k.action() == KeyAction::Down && k.key_code() == Keycode::Back {
                                    if ui.handle_back(&mut cfg) {
                                        cfg_dirty = true;
                                        if let Some(g) = geometry.as_ref() {
                                            input.release_all(g);
                                        }
                                        need_draw = true;
                                        return InputStatus::Handled;
                                    }
                                    return InputStatus::Unhandled;
                                }
                            }
                            _ => {}
                            }
                            InputStatus::Handled
                        });
                        if !more {
                            break;
                        }
                    }
                }
            }
            _ => {}
        });

        // Idle snooze: no touch and no held control for the chosen time.
        if snoozed && !cfg.idle_snooze {
            snoozed = false;
            have_report = false;
            want_keep = true;
            need_draw = true;
        }
        if cfg.idle_snooze
            && !snoozed
            && !ui.is_open()
            && !splash.active()
            && !input.pressed.iter().any(|&p| p)
            && last_activity.elapsed()
                >= Duration::from_secs((cfg.idle_minutes.clamp(1, 60) as u64) * 60)
        {
            snoozed = true;
            if let Some(g) = geometry.as_ref() {
                input.release_all(g);
            }
            mouse.reset();
            if let Some(h) = hid.as_ref() {
                if h.state == ST_CONNECTED && !cfg.mouse_mode {
                    h.send([0u8; 7], true);
                }
            }
            have_report = false;
            want_keep = true;
            need_draw = true;
            log::info!("snooze on after {} min", cfg.idle_minutes);
        }

        if want_immersive {
            if let Some(window) = app.native_window() {
                let ptr = window.ptr().as_ptr();
                unsafe {
                    let w = ndk_sys::ANativeWindow_getWidth(ptr).max(0) as u32;
                    let h = ndk_sys::ANativeWindow_getHeight(ptr).max(0) as u32;
                    if w > 0 && h > 0 {
                        apply_immersive(&app);
                        want_immersive = false;
                        need_draw = true;
                    }
                }
            }
        }
        if want_keep {
            // In snooze the app releases the keep-screen-on flag, so Android
            // can turn the screen off by its own timeout and save battery.
            let keep = cfg.keep_screen_on && !snoozed;
            apply_keep_screen_on(&app, keep);
            keep_applied = keep;
            want_keep = false;
        }
        if want_refresh {
            want_refresh = false;
            if let Some(h) = hid.as_ref() {
                h.refresh();
            }
            if let Some(u) = upd.as_ref() {
                u.refresh();
            }
        }

        // First run: after the splash, show the 4-page tutorial once.
        if !splash.active() && !cfg.seen_intro && !ui.is_open() {
            if cfg.show_splash {
                splash = Splash::new(false);
            }
            ui.open_tutorial();
            need_draw = true;
        }

        if cfg_dirty {
            cfg_dirty = false;
            renderer.cfg = cfg;
            renderer.invalidate_static();
            geometry = None;
            need_draw = true;
            if let Some(h) = hid.as_mut() {
                h.set_style(cfg.button_style as i32);
                h.set_rate(hid::rate_ms(cfg.report_rate));
                if cfg.mouse_mode != hid_mouse {
                    hid_mouse = cfg.mouse_mode;
                    mouse.reset();
                    have_report = false;
                    last_report = [0u8; 7];
                    // Java disconnects the current HID link, sets the new
                    // mode (report ID 1 gamepad or 2 mouse) and reconnects.
                    h.set_mode(if hid_mouse { 1 } else { 0 });
                }
            }
            let keep = cfg.keep_screen_on && !snoozed;
            if keep != keep_applied {
                keep_applied = keep;
                apply_keep_screen_on(&app, keep);
            }
            cfg_dirty_at = Instant::now();
            need_save = true;
        }
        // Write the config once the changes settle (a slider drag changes the
        // settings every frame; one atomic write is enough).
        if need_save && cfg_dirty_at.elapsed() >= Duration::from_millis(350) {
            need_save = false;
            cfg.save(&cfg_path);
            log::info!("config saved");
        }

        // GitHub update state (quiet check, download progress, install).
        if last_upd_poll.elapsed() >= Duration::from_millis(250) {
            last_upd_poll = Instant::now();
            if let Some(u) = upd.as_mut() {
                u.poll();
                if ui.set_update(u.state, &u.version, u.progress, &u.asset, &u.notes) && ui.is_open() {
                    need_draw = true;
                }
            }
        }

        // Bluetooth HID: poll status and push the pad report when it changes.
        if let Some(h) = hid.as_mut() {
            if last_poll.elapsed() >= Duration::from_millis(200) {
                last_poll = Instant::now();
                h.poll();
                                                let changed_ui = ui.set_connection(
                                    h.state,
                                    &h.host,
                                    h.sent,
                                    h.failed,
                                    h.latency_ms,
                                    h.connected_secs(),
                                    h.reconnects,
                                );
                if changed_ui && ui.is_open() {
                    need_draw = true;
                }
                let snap = (h.state, h.host.clone(), h.sent, h.failed);
                if snap != conn_snapshot {
                    conn_snapshot = snap;
                }
                // Device profiles: a connected PC with a saved slot loads it.
                if h.state == ST_CONNECTED && !h.host.is_empty() && h.host != last_auto_host {
                    last_auto_host = h.host.clone();
                    for slot in 0..5usize {
                        let devp = cfg_path.with_file_name(format!("profile{}.dev", slot + 1));
                        let prof = cfg_path.with_file_name(format!("profile{}.cfg", slot + 1));
                        if let Ok(name) = std::fs::read_to_string(&devp) {
                            if name.trim() == h.host && prof.exists() {
                                let loaded = Config::load(&prof);
                                cfg.copy_tuning_from(&loaded);
                                cfg_dirty = true;
                                ui.show_toast(toast_loaded(&cfg, slot + 1));
                                log::info!("device profile {} loaded for {}", slot + 1, h.host);
                                break;
                            }
                        }
                    }
                }
            }
            if last_bt_list.elapsed() >= Duration::from_millis(1500) {
                last_bt_list = Instant::now();
                let list = parse_bonded(&h.bonded());
                if ui.set_bt_devices(list) && ui.is_open() {
                    need_draw = true;
                }
            }
            if last_prompt.elapsed() >= Duration::from_millis(250) {
                last_prompt = Instant::now();
                if let Some(txt) = h.take_prompt() {
                    if txt == "cancel" {
                        rename_slot = None;
                    } else if let Some(slot) = rename_slot.take() {
                        let nm: String = txt.trim().chars().take(24).collect();
                        let np = cfg_path.with_file_name(format!("profile{}.name", slot + 1));
                        if nm.is_empty() {
                            let _ = std::fs::remove_file(&np);
                        } else {
                            let _ = std::fs::write(&np, &nm);
                        }
                        ui.set_devices(&load_devices(&cfg_path), &load_names(&cfg_path));
                        ui.show_toast(
                            i18n::tr(cfg.lang(), "Name saved", "تم حفظ الاسم").to_string(),
                        );
                        need_draw = true;
                    }
                }
            }
            if h.state == ST_CONNECTED && cfg.mouse_mode && !snoozed {
                for (rep, _urgent) in mouse.drain_reports() {
                    h.send_mouse(rep, true);
                }
                have_report = false;
            } else if h.state == ST_CONNECTED && !snoozed {
                if turbo_any {
                    let half = (500 / cfg.turbo_hz.clamp(2, 20)) as u64;
                    if turbo_t.elapsed() >= Duration::from_millis(half) {
                        turbo_t = Instant::now();
                        turbo_on = !turbo_on;
                    }
                } else {
                    turbo_on = false;
                    turbo_t = Instant::now();
                }
                let report = pad_report(&input, &cfg, turbo_on);
                let changed = !have_report || report != last_report;
                let urgent = changed && (!have_report || report[4..7] != last_report[4..7]);
                if changed || last_send.elapsed() >= Duration::from_millis(1000) {
                    h.send(report, urgent);
                    last_report = report;
                    have_report = true;
                    last_send = Instant::now();
                }
            } else {
                mouse.reset();
                have_report = false;
            }
        }

        if need_draw {
            if let Some(window) = app.native_window() {
                let ptr = window.ptr().as_ptr();
                let w = unsafe { ndk_sys::ANativeWindow_getWidth(ptr) }.max(0) as u32;
                let h = unsafe { ndk_sys::ANativeWindow_getHeight(ptr) }.max(0) as u32;
                renderer.resize(w, h);
                let need_geo = match geometry.as_ref() {
                    Some(g) => g.w != w as f32 || g.h != h as f32,
                    None => true,
                };
                if renderer.w > 0 && renderer.h > 0 && need_geo {
                    let g = Geometry::new(renderer.w as f32, renderer.h as f32, &cfg);
                    input.release_all(&g);
                    geometry = Some(g);
                }
            }
            if let Some(g) = geometry.as_ref() {
                // The settings page is fully opaque, so the pad behind it is
                // not drawn. Menu and tutorial still show the pad.
                let overlay = ui.is_open() || splash.active();
                let overlay_drawn = overlay;
                if !ui.full_cover() {
                    // With a menu or the splash on top the frame gets repainted
                    // each time, because the overlay covers the pad layer.
                    // Also force a full pad repaint on the first frame after an
                    // overlay closes, so no stale overlay pixels stay behind.
                    let pad_force = overlay || overlay_prev;
                    if cfg.mouse_mode {
                        let connected = hid.as_ref().map_or(false, |h| h.state == ST_CONNECTED);
                        let host = hid.as_ref().map(|h| h.host.clone()).unwrap_or_default();
                        let pal = cfg.palette();
                        let Renderer { frame, text, .. } = &mut renderer;
                        if let Some(frame) = frame.as_mut() {
                            mouse.draw(frame, &cfg, &pal, text, g.w, g.h, connected, &host);
                        }
                    } else {
                        renderer.draw_pad(g, &input, pad_force);
                    }
                }
                overlay_prev = overlay;
                if ui.is_open() {
                    let pal = cfg.palette();
                    let Renderer { frame, text, .. } = &mut renderer;
                    if let Some(frame) = frame.as_mut() {
                        ui.draw(frame, &cfg, &pal, text);
                    }
                }
                if splash.active() {
                    let pal = cfg.palette();
                    let Renderer { frame, text, .. } = &mut renderer;
                    if let Some(frame) = frame.as_mut() {
                        splash.draw(frame, &pal, text, cfg.rtl());
                    }
                }
                if snoozed && !ui.is_open() && !splash.active() {
                    let pal = cfg.palette();
                    let Renderer { frame, text, .. } = &mut renderer;
                    if let Some(frame) = frame.as_mut() {
                        ui.draw_snooze(frame, &cfg, &pal, text);
                    }
                }
                renderer.present(&app);
                need_draw = ui.is_animating() || splash.active() || overlay_drawn;
            }
        }
    }
    if need_save {
        cfg.save(&cfg_path);
    }
    log::info!("android_main exit");
}

/// Reads the device names remembered by the five profile slots.
fn load_devices(cfg_path: &std::path::Path) -> [String; 5] {
    let mut out: [String; 5] = [
        String::new(), String::new(), String::new(), String::new(), String::new(),
    ];
    for (slot, item) in out.iter_mut().enumerate() {
        let p = cfg_path.with_file_name(format!("profile{}.dev", slot + 1));
        if let Ok(s) = std::fs::read_to_string(&p) {
            *item = s.trim().chars().take(28).collect();
        }
    }
    out
}

/// Reads the custom names of the five profile slots.
fn load_names(cfg_path: &std::path::Path) -> [String; 5] {
    let mut out: [String; 5] = [
        String::new(), String::new(), String::new(), String::new(), String::new(),
    ];
    for (slot, item) in out.iter_mut().enumerate() {
        let p = cfg_path.with_file_name(format!("profile{}.name", slot + 1));
        if let Ok(s) = std::fs::read_to_string(&p) {
            *item = s.trim().chars().take(24).collect();
        }
    }
    out
}

/// Parses "address\tname" lines from HidBridge.bondedDevices().
fn parse_bonded(raw: &str) -> Vec<(String, String)> {
    let mut out = Vec::new();
    for line in raw.lines() {
        let mut it = line.splitn(2, '\t');
        let addr = it.next().unwrap_or("").trim();
        if addr.is_empty() {
            continue;
        }
        let name = it.next().unwrap_or("").trim();
        out.push((addr.to_string(), name.to_string()));
    }
    out
}

/// True when a face button with Turbo is held down.
fn turbo_face_pressed(input: &Input, cfg: &Config) -> bool {
    for (bit, ctl) in [(0i32, C_A), (1, C_B), (2, C_X), (3, C_Y)] {
        if cfg.turbo_mask & (1 << bit) != 0 && input.pressed[ctl as usize] {
            return true;
        }
    }
    false
}

/// Plain-text diagnostic report shared from the settings screen.
fn diag_report(cfg: &Config, h: &Hid) -> String {
    let link = match h.state {
        ST_CONNECTED => "Connected",
        3 => "Ready",
        5 => "Reconnecting",
        6 => "Bluetooth off",
        7 => "Permission needed",
        0 | 1 | 2 => "Starting",
        _ => "Bluetooth error",
    };
    let secs = h.connected_secs().max(0);
    let link_time = if secs >= 3600 {
        format!("{}:{:02}:{:02}", secs / 3600, (secs % 3600) / 60, secs % 60)
    } else {
        format!("{:02}:{:02}", secs / 60, secs % 60)
    };
    let rate = match cfg.report_rate {
        0 => 125,
        1 => 250,
        _ => 500,
    };
    format!(
        "R-Controlatron 9.14-Rust diagnostics\nLink: {link}\nPC: {}\nLink time: {link_time}\nLatency: {} ms\nMode: {}\nReport rate: {rate} Hz\nReports sent: {}\nSend failures: {}\nReconnects: {}\nTheme: {}\nLanguage: {}\n",
        if h.host.is_empty() { "-" } else { h.host.as_str() },
        h.latency_ms.max(0),
        if cfg.mouse_mode { "Mouse" } else { "Gamepad" },
        h.sent,
        h.failed,
        h.reconnects,
        config::THEME_NAMES[cfg.theme.min(config::THEME_COUNT - 1)],
        i18n::LANG_NAMES[cfg.lang()],
    )
}

fn toast_saved(cfg: &Config, slot: usize) -> String {
    i18n::toast_saved(cfg.lang(), slot)
}

fn toast_loaded(cfg: &Config, slot: usize) -> String {
    i18n::toast_loaded(cfg.lang(), slot)
}

fn toast_empty(cfg: &Config) -> String {
    i18n::toast_empty(cfg.lang()).to_string()
}

fn pad_report(input: &Input, cfg: &Config, turbo_on: bool) -> [u8; 7] {
    let p = &input.pressed;
    let active = |ctl: i32| -> bool {
        if !p[ctl as usize] {
            return false;
        }
        if turbo_on {
            return true;
        }
        let bit = match ctl {
            C_A => 1u8,
            C_B => 2,
            C_X => 4,
            C_Y => 8,
            _ => 0,
        };
        (cfg.turbo_mask as u8 & bit) == 0
    };
    let mut buttons = 0u16;
    let (face_x, face_y, face_a, face_b) = if cfg.swap_face {
        (C_Y, C_X, C_B, C_A)
    } else {
        (C_X, C_Y, C_A, C_B)
    };
    for (ctl, bit) in [
        (face_a, 0u16),
        (face_b, 1),
        (face_x, 2),
        (face_y, 3),
        (if cfg.swap_triggers { C_R } else { C_L }, 4),
        (if cfg.swap_triggers { C_L } else { C_R }, 5),
        (if cfg.swap_triggers { C_ZR } else { C_ZL }, 6),
        (if cfg.swap_triggers { C_ZL } else { C_ZR }, 7),
        (C_PLUS, 8),
        (C_MINUS, 9),
        (C_HOME, 10),
        (C_CAPTURE, 11),
        (C_L3, 12),
        (C_R3, 13),
    ] {
        if active(ctl) {
            buttons |= 1 << bit;
        }
    }
    let hat = hid::hat_from_dpad(
        p[C_UP as usize],
        p[C_RIGHT as usize],
        p[C_DOWN as usize],
        p[C_LEFT as usize],
    );
    let power = hid::power_for(cfg.curve, cfg.floating_stick);
    let (lx, ly, rx, ry) = if cfg.swap_sticks {
        (input.rx, input.ry, input.lx, input.ly)
    } else {
        (input.lx, input.ly, input.rx, input.ry)
    };
    hid::encode_report(
        lx,
        ly,
        rx,
        ry,
        hat,
        buttons,
        cfg.deadzone_pct,
        power,
        cfg.invert_x,
        cfg.invert_y,
    )
}

fn ui_conn_state(ui: &Ui) -> i32 {
    ui.conn_state()
}
