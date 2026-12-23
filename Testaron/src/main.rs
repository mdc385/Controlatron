//! Testaron - native Windows bench for the Controlatron phone gamepad.
//!
//! Tests both editions: **Controlatron** (Java app, gamepad only) and
//! **R-Controlatron** (Rust app, gamepad + mouse collections in one HID
//! descriptor). The 8 themes use the same colours as the apps.
//!
//! No external crates: Win32 (user32/gdi32) for the window and GDI drawing,
//! hid.dll/setupapi for the raw Bluetooth HID reports (gamepad 7 bytes, mouse
//! 4 bytes), bthprops for a real nearby-Bluetooth inquiry, and SDL3 loaded at
//! run time for the gamepad the game would see.

#![windows_subsystem = "windows"]
#![allow(non_snake_case, non_camel_case_types, dead_code)]

use std::ffi::{c_char, c_int, c_void, CStr, CString, OsStr};
use std::os::windows::ffi::OsStrExt;
use std::os::windows::process::CommandExt;
use std::ptr::{null, null_mut};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

type HWND = *mut c_void;
type HDC = *mut c_void;
type HINSTANCE = *mut c_void;
type HMODULE = *mut c_void;
type HANDLE = *mut c_void;
type HBITMAP = *mut c_void;
type HFONT = *mut c_void;

const CS_HREDRAW: u32 = 0x0002;
const CS_VREDRAW: u32 = 0x0001;
const WS_OVERLAPPEDWINDOW: u32 = 0x00CF0000;
const WS_VISIBLE: u32 = 0x10000000;
const CW_USEDEFAULT: c_int = 0x8000_0000u32 as c_int;
const SW_SHOW: c_int = 5;
const WM_DESTROY: u32 = 0x0002;
const WM_PAINT: u32 = 0x000F;
const WM_TIMER: u32 = 0x0113;
const WM_KEYDOWN: u32 = 0x0100;
const WM_LBUTTONDOWN: u32 = 0x0201;
const WM_ERASEBKGND: u32 = 0x0014;
const WM_GETMINMAXINFO: u32 = 0x0024;
const VK_F1: usize = 0x70;
const VK_F2: usize = 0x71;
const VK_F5: usize = 0x74;
const VK_T: usize = 0x54;
const VK_L: usize = 0x4C;
const VK_1: usize = 0x31;
const VK_2: usize = 0x32;
const VK_3: usize = 0x33;
const DT_LEFT: u32 = 0x0000;
const DT_CENTER: u32 = 0x0001;
const DT_RIGHT: u32 = 0x0002;
const DT_VCENTER: u32 = 0x0004;
const DT_SINGLELINE: u32 = 0x0020;
const DT_END_ELLIPSIS: u32 = 0x8000;
const DT_NOPREFIX: u32 = 0x0800;
const DT_RTLREADING: u32 = 0x00020000;
const FW_NORMAL: c_int = 400;
const FW_SEMIBOLD: c_int = 600;
const FW_BOLD: c_int = 700;
const DEFAULT_CHARSET: u32 = 1;
const CLEARTYPE_QUALITY: u32 = 5;
const TRANSPARENT: c_int = 1;
const PS_SOLID: c_int = 0;
const SRCCOPY: u32 = 0x00CC0020;
const IDC_ARROW: u16 = 32512;
const SDL_INIT_EVENTS: u32 = 0x0000_4000;
const SDL_INIT_GAMEPAD: u32 = 0x0000_2000;
const DIGCF_PRESENT: u32 = 0x02;
const DIGCF_DEVICEINTERFACE: u32 = 0x10;
const GENERIC_READ: u32 = 0x8000_0000;
const FILE_SHARE_READ: u32 = 0x0000_0001;
const FILE_SHARE_WRITE: u32 = 0x0000_0002;
const OPEN_EXISTING: u32 = 3;
const INVALID_HANDLE_VALUE: isize = -1;
const CREATE_NO_WINDOW: u32 = 0x0800_0000;

#[repr(C)]
#[derive(Default, Clone, Copy)]
struct RECT { left: i32, top: i32, right: i32, bottom: i32 }

#[repr(C)]
#[derive(Default, Clone, Copy)]
struct POINT { x: i32, y: i32 }

#[repr(C)]
#[derive(Default)]
struct MINMAXINFO {
    ptReserved: POINT, ptMaxSize: POINT, ptMaxPosition: POINT,
    ptMinTrackSize: POINT, ptMaxTrackSize: POINT,
}

#[repr(C)]
struct WNDCLASSEXW {
    cbSize: u32, style: u32, lpfnWndProc: Option<unsafe extern "system" fn(HWND, u32, usize, isize) -> isize>,
    cbClsExtra: c_int, cbWndExtra: c_int, hInstance: HINSTANCE, hIcon: *mut c_void,
    hCursor: *mut c_void, hbrBackground: *mut c_void, lpszMenuName: *const u16,
    lpszClassName: *const u16, hIconSm: *mut c_void,
}

#[repr(C)]
struct MSG { hwnd: HWND, message: u32, wParam: usize, lParam: isize, time: u32, pt_x: i32, pt_y: i32 }

#[repr(C)]
struct PAINTSTRUCT { hdc: HDC, fErase: i32, rcPaint: RECT, fRestore: i32, fIncUpdate: i32, rgb: [u8; 32] }

#[repr(C)]
struct GUID { data1: u32, data2: u16, data3: u16, data4: [u8; 8] }

#[repr(C)]
struct SP_DEVICE_INTERFACE_DATA { cbSize: u32, InterfaceClassGuid: GUID, Flags: u32, Reserved: usize }

#[repr(C)]
struct SP_DEVICE_INTERFACE_DETAIL_DATA_W { cbSize: u32, DevicePath: [u16; 1] }

#[repr(C)]
#[derive(Default)]
struct HIDP_CAPS {
    Usage: u16, UsagePage: u16, InputReportByteLength: u16, OutputReportByteLength: u16,
    FeatureReportByteLength: u16, Reserved: [u16; 17], NumberLinkCollectionNodes: u32,
    NumberInputButtonCaps: u32, NumberInputValueCaps: u32, NumberInputDataIndices: u32,
    NumberOutputButtonCaps: u32, NumberOutputValueCaps: u32, NumberOutputDataIndices: u32,
    NumberFeatureButtonCaps: u32, NumberFeatureValueCaps: u32, NumberFeatureDataIndices: u32,
}

#[repr(C)]
#[derive(Default, Clone, Copy)]
struct SYSTEMTIME {
    wYear: u16, wMonth: u16, wDayOfWeek: u16, wDay: u16,
    wHour: u16, wMinute: u16, wSecond: u16, wMilliseconds: u16,
}

#[repr(C)]
#[derive(Clone, Copy)]
struct BLUETOOTH_ADDRESS { ullLong: u64 }

#[repr(C)]
struct BLUETOOTH_DEVICE_SEARCH_PARAMS {
    dwSize: u32, fReturnAuthenticated: i32, fReturnRemembered: i32,
    fReturnUnknown: i32, fReturnConnected: i32, fIssueInquiry: i32,
    cTimeoutMultiplier: u8, hRadio: HANDLE,
}

#[repr(C)]
struct BLUETOOTH_DEVICE_INFO {
    dwSize: u32, Address: BLUETOOTH_ADDRESS, ulClassofDevice: u32,
    fConnected: i32, fRemembered: i32, fAuthenticated: i32,
    stLastSeen: SYSTEMTIME, stLastUsed: SYSTEMTIME, szName: [u16; 248],
}

#[link(name = "user32")]
extern "system" {
    fn RegisterClassExW(class: *const WNDCLASSEXW) -> u16;
    fn CreateWindowExW(flags: u32, class: *const u16, title: *const u16, style: u32,
                       x: c_int, y: c_int, w: c_int, h: c_int, parent: HWND, menu: *mut c_void,
                       instance: HINSTANCE, param: *mut c_void) -> HWND;
    fn DefWindowProcW(hwnd: HWND, msg: u32, w: usize, l: isize) -> isize;
    fn ShowWindow(hwnd: HWND, cmd: c_int) -> i32;
    fn UpdateWindow(hwnd: HWND) -> i32;
    fn GetMessageW(msg: *mut MSG, hwnd: HWND, min: u32, max: u32) -> i32;
    fn TranslateMessage(msg: *const MSG) -> i32;
    fn DispatchMessageW(msg: *const MSG) -> isize;
    fn PostQuitMessage(code: c_int);
    fn BeginPaint(hwnd: HWND, ps: *mut PAINTSTRUCT) -> HDC;
    fn EndPaint(hwnd: HWND, ps: *const PAINTSTRUCT) -> i32;
    fn GetClientRect(hwnd: HWND, rc: *mut RECT) -> i32;
    fn InvalidateRect(hwnd: HWND, rc: *const RECT, erase: i32) -> i32;
    fn SetTimer(hwnd: HWND, id: usize, ms: u32, cb: *mut c_void) -> usize;
    fn FillRect(hdc: HDC, rc: *const RECT, brush: *mut c_void) -> i32;
    fn GetDC(hwnd: HWND) -> HDC;
    fn ReleaseDC(hwnd: HWND, hdc: HDC) -> i32;
    fn LoadCursorW(instance: HINSTANCE, name: *const u16) -> *mut c_void;
    fn LoadIconW(instance: HINSTANCE, name: *const u16) -> *mut c_void;
    fn SetFocus(hwnd: HWND) -> HWND;
    fn SetBkMode(hdc: HDC, mode: c_int) -> c_int;
    fn SetTextColor(hdc: HDC, color: u32) -> u32;
    fn GetModuleHandleW(name: *const u16) -> HMODULE;
    fn DrawTextW(hdc: HDC, text: *const u16, len: c_int, rc: *mut RECT, fmt: u32) -> c_int;
    fn LoadLibraryW(path: *const u16) -> HMODULE;
    fn GetProcAddress(module: HMODULE, name: *const c_char) -> *mut c_void;
}

#[repr(C)]
struct BITMAPINFOHEADER {
    biSize: u32, biWidth: i32, biHeight: i32, biPlanes: u16, biBitCount: u16,
    biCompression: u32, biSizeImage: u32, biXPelsPerMeter: i32, biYPelsPerMeter: i32,
    biClrUsed: u32, biClrImportant: u32,
}

#[repr(C)]
struct BITMAPINFO { bmiHeader: BITMAPINFOHEADER, bmiColors: [u32; 3] }

#[link(name = "gdi32")]
extern "system" {
    fn CreateDIBSection(hdc: HDC, bmi: *const BITMAPINFO, usage: u32,
                        bits: *mut *mut c_void, section: HANDLE, offset: u32) -> HBITMAP;
    fn CreateSolidBrush(color: u32) -> *mut c_void;
    fn CreatePen(style: c_int, width: c_int, color: u32) -> *mut c_void;
    fn SelectObject(hdc: HDC, obj: *mut c_void) -> *mut c_void;
    fn DeleteObject(obj: *mut c_void) -> i32;
    fn CreateFontW(h: c_int, w: c_int, esc: c_int, orient: c_int, weight: c_int, italic: u32,
                   underline: u32, strike: u32, charset: u32, out_prec: u32, clip: u32,
                   quality: u32, pitch: u32, face: *const u16) -> HFONT;
    fn RoundRect(hdc: HDC, l: c_int, t: c_int, r: c_int, b: c_int, w: c_int, h: c_int) -> i32;
    fn Ellipse(hdc: HDC, l: c_int, t: c_int, r: c_int, b: c_int) -> i32;
    fn Rectangle(hdc: HDC, l: c_int, t: c_int, r: c_int, b: c_int) -> i32;
    fn CreateCompatibleDC(hdc: HDC) -> HDC;
    fn CreateCompatibleBitmap(hdc: HDC, w: c_int, h: c_int) -> HBITMAP;
    fn BitBlt(dst: HDC, x: c_int, y: c_int, w: c_int, h: c_int, src: HDC, sx: c_int, sy: c_int, rop: u32) -> i32;
    fn DeleteDC(hdc: HDC) -> i32;
    fn MoveToEx(hdc: HDC, x: c_int, y: c_int, old: *mut c_void) -> i32;
    fn LineTo(hdc: HDC, x: c_int, y: c_int) -> i32;
}

#[link(name = "setupapi")]
extern "system" {
    fn SetupDiGetClassDevsW(guid: *const GUID, enumerator: *const u16, parent: HWND, flags: u32) -> HANDLE;
    fn SetupDiEnumDeviceInterfaces(devs: HANDLE, info: *mut c_void, guid: *const GUID,
                                   index: u32, data: *mut SP_DEVICE_INTERFACE_DATA) -> i32;
    fn SetupDiGetDeviceInterfaceDetailW(devs: HANDLE, data: *mut SP_DEVICE_INTERFACE_DATA,
                                        detail: *mut SP_DEVICE_INTERFACE_DETAIL_DATA_W,
                                        size: u32, needed: *mut u32, info: *mut c_void) -> i32;
    fn SetupDiDestroyDeviceInfoList(devs: HANDLE) -> i32;
}

#[link(name = "hid")]
extern "system" {
    fn HidD_GetHidGuid(guid: *mut GUID);
    fn HidD_GetPreparsedData(handle: HANDLE, data: *mut *mut c_void) -> i32;
    fn HidD_FreePreparsedData(data: *mut c_void) -> i32;
    fn HidD_GetProductString(handle: HANDLE, buffer: *mut c_void, len: u32) -> i32;
    fn HidP_GetCaps(data: *mut c_void, caps: *mut HIDP_CAPS) -> i32;
}

#[link(name = "kernel32")]
extern "system" {
    fn CreateFileW(path: *const u16, access: u32, share: u32, sa: *mut c_void,
                   disposition: u32, flags: u32, template: HANDLE) -> HANDLE;
    fn CloseHandle(handle: HANDLE) -> i32;
    fn ReadFile(handle: HANDLE, buf: *mut u8, len: u32, read: *mut u32, overlapped: *mut c_void) -> i32;
    fn GetTickCount64() -> u64;
}

fn wide(s: &str) -> Vec<u16> {
    OsStr::new(s).encode_wide().chain(std::iter::once(0)).collect()
}

const fn rgb(r: u8, g: u8, b: u8) -> u32 {
    (r as u32) | ((g as u32) << 8) | ((b as u32) << 16)
}

fn now_ms() -> u64 { unsafe { GetTickCount64() } }

/* -------------------------------- themes -------------------------------- */
#[derive(Clone, Copy)]
struct Theme {
    name_en: &'static str, name_ar: &'static str,
    bg: u32, surface: u32, surface2: u32, border: u32,
    text: u32, muted: u32, accent: u32, on_accent: u32, good: u32, warn: u32,
    light: bool,
}

/* Same colour model as Controlatron / R-Controlatron: every theme gives the
   background and the panel colour; cards, borders, text, muted text and the
   on-accent colour follow from them. */
const fn blend(a: u32, b: u32, pct: i32) -> u32 {
    let ar = ((a >> 16) & 0xFF) as i32;
    let ag = ((a >> 8) & 0xFF) as i32;
    let ab = (a & 0xFF) as i32;
    let br = ((b >> 16) & 0xFF) as i32;
    let bg = ((b >> 8) & 0xFF) as i32;
    let bb = (b & 0xFF) as i32;
    let r = (ar + (br - ar) * pct / 100) as u32;
    let g = (ag + (bg - ag) * pct / 100) as u32;
    let bl = (ab + (bb - ab) * pct / 100) as u32;
    (r << 16) | (g << 8) | bl
}

const fn mk(name_en: &'static str, name_ar: &'static str,
            bg: u32, panel: u32, accent: u32, light: bool) -> Theme {
    let surface = panel;
    let surface2 = if light { blend(panel, 0xFFFFFF, 72) } else { blend(panel, 0xFFFFFF, 9) };
    let border = if light { blend(panel, 0x000000, 22) } else { blend(panel, 0xFFFFFF, 22) };
    let text = if light { 0x11151C } else { 0xF4F7FF };
    let muted = blend(text, bg, 34);
    let ar = (accent >> 16) & 0xFF;
    let ag = (accent >> 8) & 0xFF;
    let ab = accent & 0xFF;
    let on_accent = if 299 * ar + 587 * ag + 114 * ab > 150000 { 0x10141C } else { 0xFFFFFF };
    let good = if light { rgb(22, 150, 90) } else { rgb(82, 209, 136) };
    let warn = if light { rgb(190, 118, 10) } else { rgb(255, 176, 82) };
    Theme { name_en, name_ar, bg, surface, surface2, border, text, muted, accent,
            on_accent, good, warn, light }
}

const THEMES: [Theme; 8] = [
    mk("Midnight", "منتصف الليل", rgb(0x07, 0x0B, 0x16), rgb(0x11, 0x18, 0x27), rgb(0x6E, 0xA8, 0xFF), false),
    mk("Ocean", "المحيط", rgb(0x04, 0x17, 0x1B), rgb(0x0A, 0x2A, 0x2E), rgb(0x38, 0xE8, 0xC8), false),
    mk("Sakura", "ساكورا", rgb(0x1B, 0x0A, 0x14), rgb(0x2A, 0x12, 0x20), rgb(0xFF, 0x7E, 0xB6), false),
    mk("Forest", "الغابة", rgb(0x06, 0x17, 0x0F), rgb(0x0D, 0x24, 0x18), rgb(0x62, 0xE0, 0x8A), false),
    mk("Daylight", "ضوء النهار", rgb(0xF4, 0xF7, 0xFC), rgb(0xFF, 0xFF, 0xFF), rgb(0x25, 0x63, 0xEB), true),
    mk("Sunset", "الغروب", rgb(0x1C, 0x10, 0x08), rgb(0x2A, 0x1A, 0x10), rgb(0xFF, 0x9F, 0x43), false),
    mk("Grape", "العنب", rgb(0x14, 0x0B, 0x24), rgb(0x22, 0x15, 0x36), rgb(0xB3, 0x88, 0xFF), false),
    mk("Carbon", "الكربون", rgb(0x00, 0x00, 0x00), rgb(0x0D, 0x0D, 0x0D), rgb(0xE6, 0xE9, 0xF0), false),
];

const LANG_EN: i32 = 0;
const LANG_AR: i32 = 1;

/* --------------------------------- data --------------------------------- */
struct Pad {
    id: i32,
    name: String,
    axes: [i16; 6],
    buttons: u32,
    packets: u64,
    last: Instant,
    rate: f32,
}

struct Raw {
    product: String,
    latest: Arc<Mutex<Option<[u8; 7]>>>,
    packets: Arc<Mutex<u64>>,
    last_ms: Arc<Mutex<u64>>,
    report_len: usize,
}

/* R-Controlatron's composite HID descriptor also exposes a mouse collection
   (usage page 1 / usage 2): report id 2, bytes [buttons, dx, dy, wheel].
   The Java Controlatron app has no mouse collection. */
struct Mouse {
    product: String,
    latest: Arc<Mutex<Option<[u8; 4]>>>,
    packets: Arc<Mutex<u64>>,
    last_ms: Arc<Mutex<u64>>,
    report_len: usize,
}

#[derive(Clone)]
struct BtDev {
    name: String,
    address: String,
    class: &'static str,
    connected: bool,
    remembered: bool,
    authenticated: bool,
}

struct Log {
    lines: Vec<String>,
}

impl Log {
    fn add(&mut self, s: &str) {
        let stamp = {
            let now = std::time::SystemTime::now()
                .duration_since(std::time::UNIX_EPOCH)
                .unwrap_or_default()
                .as_secs();
            format!("{:02}:{:02}:{:02}", (now / 3600) % 24, (now / 60) % 60, now % 60)
        };
        self.lines.push(format!("{}  {}", stamp, s));
        if self.lines.len() > 200 {
            self.lines.remove(0);
        }
    }
}

struct Sdl {
    pump: unsafe extern "system" fn(),
    get_gamepads: unsafe extern "system" fn(*mut c_int) -> *mut i32,
    open_gamepad: unsafe extern "system" fn(i32) -> *mut c_void,
    close_gamepad: unsafe extern "system" fn(*mut c_void),
    name_for_id: unsafe extern "system" fn(i32) -> *const c_char,
    axis: unsafe extern "system" fn(*mut c_void, c_int) -> i16,
    button: unsafe extern "system" fn(*mut c_void, c_int) -> i32,
}

struct App {
    sdl: Option<Sdl>,
    sdl_error: String,
    pads: Vec<Pad>,
    raws: Vec<Raw>,
    mice: Vec<Mouse>,
    selected: usize,
    log: Log,
    started: Instant,
    theme: usize,
    lang: i32,
    tab: usize,
    bt: Arc<Mutex<Vec<BtDev>>>,
    bt_at: Arc<Mutex<u64>>,
    bt_busy: Arc<AtomicBool>,
}

static mut APP: Option<App> = None;

fn app() -> &'static mut App {
    unsafe { APP.as_mut().expect("app") }
}

fn state() -> &'static App {
    unsafe { APP.as_ref().expect("app") }
}

fn arabic() -> bool { state().lang == LANG_AR }

fn t(en: &'static str, ar: &'static str) -> &'static str {
    if arabic() { ar } else { en }
}
fn load_sdl() -> Result<Sdl, String> {
    let mut dirs: Vec<String> = Vec::new();
    if let Ok(d) = std::env::var("MKW_DIR") {
        dirs.push(d);
    }
    for base in ["D:/Games", "D:/My Games/Games"] {
        if let Ok(rd) = std::fs::read_dir(base) {
            for e in rd.flatten() {
                dirs.push(e.path().to_string_lossy().replace('\\', "/"));
            }
        }
    }
    dirs.push(".".into());
    let mut module: HMODULE = null_mut();
    for d in dirs {
        let p = format!("{}/SDL3.dll", d.trim_end_matches('/'));
        let w = wide(&p);
        module = unsafe { LoadLibraryW(w.as_ptr()) };
        if !module.is_null() {
            break;
        }
    }
    if module.is_null() {
        let w = wide("SDL3.dll");
        module = unsafe { LoadLibraryW(w.as_ptr()) };
    }
    if module.is_null() {
        return Err("SDL3.dll not found".into());
    }
    unsafe fn sym(module: HMODULE, name: &str) -> *mut c_void {
        let c = CString::new(name).unwrap();
        GetProcAddress(module, c.as_ptr())
    }
    unsafe fn init(module: HMODULE) -> Result<(), String> {
        let init: unsafe extern "system" fn(u32) -> i32 =
            std::mem::transmute(sym(module, "SDL_Init"));
        if init(SDL_INIT_EVENTS | SDL_INIT_GAMEPAD) != 0 {
            return Err("SDL_Init failed".into());
        }
        Ok(())
    }
    unsafe { init(module)? };
    Ok(Sdl {
        pump: unsafe { std::mem::transmute(sym(module, "SDL_PumpEvents")) },
        get_gamepads: unsafe { std::mem::transmute(sym(module, "SDL_GetGamepads")) },
        open_gamepad: unsafe { std::mem::transmute(sym(module, "SDL_OpenGamepad")) },
        close_gamepad: unsafe { std::mem::transmute(sym(module, "SDL_CloseGamepad")) },
        name_for_id: unsafe { std::mem::transmute(sym(module, "SDL_GetGamepadNameForID")) },
        axis: unsafe { std::mem::transmute(sym(module, "SDL_GetGamepadAxis")) },
        button: unsafe { std::mem::transmute(sym(module, "SDL_GetGamepadButton")) },
    })
}

/* ------------------------------ raw HID --------------------------------- */
/* Reads every HID gamepad (usage page 1 / usage 5) and every HID mouse that
   belongs to the Controlatron / R-Controlatron apps (usage page 1 / usage 2). */
fn start_raw_readers() -> (Vec<Raw>, Vec<Mouse>) {
    let mut out = Vec::new();
    let mut mice = Vec::new();
    unsafe {
        let mut guid = GUID { data1: 0, data2: 0, data3: 0, data4: [0; 8] };
        HidD_GetHidGuid(&mut guid);
        let devs = SetupDiGetClassDevsW(&guid, null(), null_mut(), DIGCF_PRESENT | DIGCF_DEVICEINTERFACE);
        if devs as isize == INVALID_HANDLE_VALUE || devs.is_null() {
            return (out, mice);
        }
        let mut index = 0u32;
        loop {
            let mut data = SP_DEVICE_INTERFACE_DATA {
                cbSize: std::mem::size_of::<SP_DEVICE_INTERFACE_DATA>() as u32,
                InterfaceClassGuid: GUID { data1: 0, data2: 0, data3: 0, data4: [0; 8] },
                Flags: 0,
                Reserved: 0,
            };
            if SetupDiEnumDeviceInterfaces(devs, null_mut(), &guid, index, &mut data) == 0 {
                break;
            }
            index += 1;
            let mut needed = 0u32;
            SetupDiGetDeviceInterfaceDetailW(devs, &mut data, null_mut(), 0, &mut needed, null_mut());
            if needed == 0 || needed > 2048 {
                continue;
            }
            let mut buf = vec![0u8; needed as usize];
            let detail = buf.as_mut_ptr() as *mut SP_DEVICE_INTERFACE_DETAIL_DATA_W;
            (*detail).cbSize = std::mem::size_of::<SP_DEVICE_INTERFACE_DETAIL_DATA_W>() as u32;
            if SetupDiGetDeviceInterfaceDetailW(devs, &mut data, detail, needed, &mut needed, null_mut()) == 0 {
                continue;
            }
            let path_ptr = (*detail).DevicePath.as_ptr();
            let handle = CreateFileW(path_ptr, GENERIC_READ,
                                     FILE_SHARE_READ | FILE_SHARE_WRITE, null_mut(),
                                     OPEN_EXISTING, 0, null_mut());
            if handle as isize == INVALID_HANDLE_VALUE || handle.is_null() {
                continue;
            }
            let mut preparsed: *mut c_void = null_mut();
            if HidD_GetPreparsedData(handle, &mut preparsed) == 0 || preparsed.is_null() {
                CloseHandle(handle);
                continue;
            }
            let mut caps = HIDP_CAPS::default();
            let ok = HidP_GetCaps(preparsed, &mut caps);
            HidD_FreePreparsedData(preparsed);
            if ok == 0 || caps.UsagePage != 1 || caps.InputReportByteLength == 0 {
                CloseHandle(handle);
                continue;
            }
            let is_pad = caps.Usage == 5;
            let is_mouse = caps.Usage == 2;
            if !is_pad && !is_mouse {
                CloseHandle(handle);
                continue;
            }
            let mut name_buf = [0u16; 128];
            let mut product = String::from(if is_pad { "HID gamepad" } else { "HID mouse" });
            if HidD_GetProductString(handle, name_buf.as_mut_ptr() as *mut c_void,
                                     (name_buf.len() * 2) as u32) != 0 {
                let len = name_buf.iter().position(|&c| c == 0).unwrap_or(0);
                if len > 0 {
                    product = String::from_utf16_lossy(&name_buf[..len]).trim().to_string();
                }
            }
            if is_mouse {
                if !is_app_name(&product) {
                    CloseHandle(handle);
                    continue;
                }
                let latest = Arc::new(Mutex::new(None));
                let count = Arc::new(Mutex::new(0u64));
                let seen = Arc::new(Mutex::new(0u64));
                let l2 = latest.clone();
                let c2 = count.clone();
                let s2 = seen.clone();
                let len = caps.InputReportByteLength as usize;
                let handle_addr = handle as usize;
                std::thread::spawn(move || {
                    let handle = handle_addr as HANDLE;
                    let mut buf = vec![0u8; len.max(5)];
                    loop {
                        let mut read = 0u32;
                        let ok = ReadFile(handle, buf.as_mut_ptr(), buf.len() as u32, &mut read, null_mut());
                        if ok == 0 || read == 0 {
                            std::thread::sleep(Duration::from_millis(60));
                            continue;
                        }
                        let mut report = [0u8; 4];
                        // Numbered report: byte 0 is the report id (2).
                        let start = if read >= 5 { 1 } else { 0 };
                        for i in 0..4 {
                            report[i] = *buf.get(start + i).unwrap_or(&0);
                        }
                        if let Ok(mut slot) = l2.lock() {
                            *slot = Some(report);
                        }
                        if let Ok(mut n) = c2.lock() {
                            *n += 1;
                        }
                        if let Ok(mut s) = s2.lock() {
                            *s = now_ms();
                        }
                    }
                });
                mice.push(Mouse { product, latest, packets: count, last_ms: seen, report_len: len });
                continue;
            }
            let latest = Arc::new(Mutex::new(None));
            let count = Arc::new(Mutex::new(0u64));
            let seen = Arc::new(Mutex::new(0u64));
            let l2 = latest.clone();
            let c2 = count.clone();
            let s2 = seen.clone();
            let len = caps.InputReportByteLength as usize;
            /* Raw handles are not Send; carry the address and cast it back. */
            let handle_addr = handle as usize;
            std::thread::spawn(move || {
                let handle = handle_addr as HANDLE;
                let mut buf = vec![0u8; len.max(8)];
                loop {
                    let mut read = 0u32;
                    let ok = ReadFile(handle, buf.as_mut_ptr(), buf.len() as u32, &mut read, null_mut());
                    if ok == 0 || read == 0 {
                        std::thread::sleep(Duration::from_millis(60));
                        continue;
                    }
                    let mut report = [0u8; 7];
                    // Numbered report: byte 0 is the report id.
                    let start = if read >= 8 { 1 } else { 0 };
                    for i in 0..7 {
                        report[i] = *buf.get(start + i).unwrap_or(&0);
                    }
                    if let Ok(mut slot) = l2.lock() {
                        *slot = Some(report);
                    }
                    if let Ok(mut n) = c2.lock() {
                        *n += 1;
                    }
                    if let Ok(mut s) = s2.lock() {
                        *s = now_ms();
                    }
                }
            });
            out.push(Raw { product, latest, packets: count, last_ms: seen, report_len: len });
        }
        SetupDiDestroyDeviceInfoList(devs);
    }
    (out, mice)
}

/* ------------------------------- polling -------------------------------- */
fn poll(app: &mut App) {
    let (pump, get_gamepads, open_gamepad, close_gamepad, name_for_id, axis, button) =
        match app.sdl.as_ref() {
            Some(s) => (s.pump, s.get_gamepads, s.open_gamepad, s.close_gamepad,
                        s.name_for_id, s.axis, s.button),
            None => return,
        };
    unsafe {
        pump();
        let mut count = 0;
        let ids = get_gamepads(&mut count);
        let mut seen: Vec<i32> = Vec::new();
        if !ids.is_null() && count > 0 {
            for i in 0..count {
                seen.push(*ids.add(i as usize));
            }
        }
        app.pads.retain(|p| seen.contains(&p.id));
        for id in seen {
            if app.pads.iter().any(|p| p.id == id) {
                continue;
            }
            let g = open_gamepad(id);
            if g.is_null() {
                continue;
            }
            close_gamepad(g);
            let name_ptr = name_for_id(id);
            let name = if name_ptr.is_null() {
                "Gamepad".to_string()
            } else {
                CStr::from_ptr(name_ptr).to_string_lossy().into_owned()
            };
            app.log.add(&format!("pad {} attached: {}", id, name));
            app.pads.push(Pad {
                id,
                name,
                axes: [0; 6],
                buttons: 0,
                packets: 0,
                last: Instant::now(),
                rate: 0.0,
            });
        }
        let mut pressed = Vec::new();
        for pad in app.pads.iter_mut() {
            let g = open_gamepad(pad.id);
            if g.is_null() {
                continue;
            }
            let mut axes = [0i16; 6];
            for a in 0..6 {
                axes[a] = axis(g, a as c_int);
            }
            let mut bits = 0u32;
            for b in 0..16 {
                if button(g, b as c_int) != 0 {
                    bits |= 1 << b;
                }
            }
            close_gamepad(g);
            pad.axes = axes;
            if bits != pad.buttons {
                pad.buttons = bits;
                pressed.push((pad.id, bits));
            }
            pad.packets += 1;
            let now = Instant::now();
            let dt = now.duration_since(pad.last).as_secs_f32().max(0.0001);
            pad.last = now;
            pad.rate = pad.rate * 0.85 + (1.0 / dt) * 0.15;
        }
        for (id, bits) in pressed {
            app.log.add(&format!("pad {} buttons 0x{:04X}", id, bits));
        }
        if app.selected >= app.pads.len() {
            app.selected = 0;
        }
    }
}

/* ----------------------------- Bluetooth -------------------------------- */
type BtFindFirst = unsafe extern "system" fn(*const BLUETOOTH_DEVICE_SEARCH_PARAMS, *mut BLUETOOTH_DEVICE_INFO) -> HANDLE;
type BtFindNext = unsafe extern "system" fn(HANDLE, *mut BLUETOOTH_DEVICE_INFO) -> i32;
type BtFindClose = unsafe extern "system" fn(HANDLE) -> i32;

fn utf16_name(buf: &[u16]) -> String {
    let len = buf.iter().position(|&c| c == 0).unwrap_or(buf.len());
    String::from_utf16_lossy(&buf[..len]).trim().to_string()
}

fn bt_class(major: u32) -> &'static str {
    match major {
        1 => "computer", 2 => "phone", 3 => "network", 4 => "audio",
        5 => "peripheral", 6 => "imaging", 7 => "wearable", 8 => "toy",
        9 => "health", _ => "device",
    }
}

fn bt_from_info(info: &BLUETOOTH_DEVICE_INFO) -> BtDev {
    let a = info.Address.ullLong.to_le_bytes();
    BtDev {
        name: utf16_name(&info.szName),
        address: format!("{:02X}:{:02X}:{:02X}:{:02X}:{:02X}:{:02X}",
                         a[5], a[4], a[3], a[2], a[1], a[0]),
        class: bt_class((info.ulClassofDevice >> 8) & 0x1F),
        connected: info.fConnected != 0,
        remembered: info.fRemembered != 0,
        authenticated: info.fAuthenticated != 0,
    }
}

fn sort_bt(list: &mut Vec<BtDev>) {
    list.sort_by(|a, b| {
        b.connected.cmp(&a.connected)
            .then(b.remembered.cmp(&a.remembered))
            .then(a.name.to_lowercase().cmp(&b.name.to_lowercase()))
    });
    let mut seen: Vec<String> = Vec::new();
    list.retain(|d| {
        let key = if d.address.is_empty() { d.name.clone() } else { d.address.clone() };
        if seen.contains(&key) { false } else { seen.push(key); true }
    });
}

fn scan_bt_pnp() -> Option<Vec<BtDev>> {
    let script = "$OutputEncoding=[Console]::OutputEncoding=[Text.Encoding]::UTF8; \
        Get-PnpDevice -Class Bluetooth -PresentOnly | ForEach-Object { \
        'BT|' + $_.FriendlyName + '|' + $_.Status }";
    let out = std::process::Command::new("powershell.exe")
        .args(["-NoProfile", "-NonInteractive", "-Command", script])
        .creation_flags(CREATE_NO_WINDOW)
        .output()
        .ok()?;
    if !out.status.success() {
        return None;
    }
    let text = String::from_utf8_lossy(&out.stdout);
    let mut list = Vec::new();
    for line in text.lines() {
        let mut it = line.split('|');
        let _tag = it.next().unwrap_or("");
        let name = it.next().unwrap_or("").trim();
        let status = it.next().unwrap_or("").trim();
        if name.is_empty() {
            continue;
        }
        let lname = name.to_lowercase();
        list.push(BtDev {
            name: name.to_string(),
            address: String::new(),
            class: if lname.contains("adapter") || lname.contains("radio") { "adapter" } else { "known" },
            connected: status.eq_ignore_ascii_case("OK"),
            remembered: true,
            authenticated: true,
        });
    }
    sort_bt(&mut list);
    Some(list)
}

fn scan_bt() -> Option<Vec<BtDev>> {
    unsafe {
        let mut lib = LoadLibraryW(wide("bthprops.dll").as_ptr());
        if lib.is_null() {
            lib = LoadLibraryW(wide("bthprops.cpl").as_ptr());
        }
        if lib.is_null() {
            return scan_bt_pnp();
        }
        let n1 = CString::new("BluetoothFindFirstDevice").ok()?;
        let n2 = CString::new("BluetoothFindNextDevice").ok()?;
        let n3 = CString::new("BluetoothFindDeviceClose").ok()?;
        let p1 = GetProcAddress(lib, n1.as_ptr());
        let p2 = GetProcAddress(lib, n2.as_ptr());
        let p3 = GetProcAddress(lib, n3.as_ptr());
        if p1.is_null() || p2.is_null() || p3.is_null() {
            return scan_bt_pnp();
        }
        let first: BtFindFirst = std::mem::transmute(p1);
        let next: BtFindNext = std::mem::transmute(p2);
        let close: BtFindClose = std::mem::transmute(p3);
        let params = BLUETOOTH_DEVICE_SEARCH_PARAMS {
            dwSize: std::mem::size_of::<BLUETOOTH_DEVICE_SEARCH_PARAMS>() as u32,
            fReturnAuthenticated: 1,
            fReturnRemembered: 1,
            fReturnUnknown: 1,
            fReturnConnected: 1,
            fIssueInquiry: 1,
            cTimeoutMultiplier: 1,
            hRadio: null_mut(),
        };
        let mut info: BLUETOOTH_DEVICE_INFO = std::mem::zeroed();
        info.dwSize = std::mem::size_of::<BLUETOOTH_DEVICE_INFO>() as u32;
        let h = first(&params, &mut info);
        if h.is_null() {
            return scan_bt_pnp();
        }
        let mut list = Vec::new();
        loop {
            list.push(bt_from_info(&info));
            if list.len() >= 64 {
                break;
            }
            info.dwSize = std::mem::size_of::<BLUETOOTH_DEVICE_INFO>() as u32;
            if next(h, &mut info) == 0 {
                break;
            }
        }
        close(h);
        if list.is_empty() {
            if let Some(known) = scan_bt_pnp() {
                list = known;
            }
        }
        sort_bt(&mut list);
        Some(list)
    }
}

fn bt_loop(store: Arc<Mutex<Vec<BtDev>>>, at: Arc<Mutex<u64>>, busy: Arc<AtomicBool>) {
    loop {
        busy.store(true, Ordering::Relaxed);
        if let Some(list) = scan_bt() {
            if let Ok(mut s) = store.lock() {
                *s = list;
            }
            if let Ok(mut stamp) = at.lock() {
                *stamp = now_ms();
            }
        }
        busy.store(false, Ordering::Relaxed);
        std::thread::sleep(Duration::from_millis(12000));
    }
}

/* ------------------------------- settings ------------------------------- */
fn prefs_path() -> Option<std::path::PathBuf> {
    std::env::var_os("LOCALAPPDATA")
        .map(|d| std::path::PathBuf::from(d).join("Testaron").join("settings.ini"))
}

fn load_prefs() -> (usize, i32) {
    let mut theme = 0usize;
    let mut lang = LANG_EN;
    if let Some(p) = prefs_path() {
        if let Ok(text) = std::fs::read_to_string(p) {
            for line in text.lines() {
                if let Some(v) = line.strip_prefix("theme=") {
                    theme = v.trim().parse().unwrap_or(0).min(THEMES.len() - 1);
                } else if let Some(v) = line.strip_prefix("lang=") {
                    lang = if v.trim() == "ar" { LANG_AR } else { LANG_EN };
                }
            }
        }
    }
    (theme, lang)
}

fn save_prefs(theme: usize, lang: i32) {
    if let Some(p) = prefs_path() {
        if let Some(dir) = p.parent() {
            let _ = std::fs::create_dir_all(dir);
        }
        let _ = std::fs::write(p, format!("theme={}\nlang={}\n",
                                          theme, if lang == LANG_AR { "ar" } else { "en" }));
    }
}

/* -------------------------------- drawing ------------------------------- */
struct Gfx {
    dc: HDC,
    font: HFONT,
    font_bold: HFONT,
    font_small: HFONT,
    font_mono: HFONT,
    font_title: HFONT,
    font_name: HFONT,
}

impl Gfx {
    fn set_font(&self, f: HFONT) -> HFONT {
        unsafe { SelectObject(self.dc, f as *mut c_void) as HFONT }
    }

    fn text(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32, fmt: u32, bold: bool, small: bool) {
        let f = if small { self.font_small } else if bold { self.font_bold } else { self.font };
        unsafe {
            self.set_font(f);
            let wide: Vec<u16> = s.encode_utf16().collect();
            let mut rc = RECT { left: x, top: y, right: x + w, bottom: y + h };
            SetBkMode(self.dc, TRANSPARENT);
            SetTextColor(self.dc, color);
            DrawTextW(self.dc, wide.as_ptr(), wide.len() as c_int, &mut rc,
                      fmt | DT_SINGLELINE | DT_VCENTER | DT_NOPREFIX | DT_END_ELLIPSIS);
        }
    }

    fn title(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32) {
        self.title_align(s, x, y, w, h, color, DT_LEFT);
    }

    fn title_rtl(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32) {
        let fmt = if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_LEFT };
        self.title_align(s, x, y, w, h, color, fmt);
    }

    fn name_rtl(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32) {
        let fmt = if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_LEFT };
        unsafe {
            self.set_font(self.font_name);
            let wide: Vec<u16> = s.encode_utf16().collect();
            let mut rc = RECT { left: x, top: y, right: x + w, bottom: y + h };
            SetBkMode(self.dc, TRANSPARENT);
            SetTextColor(self.dc, color);
            DrawTextW(self.dc, wide.as_ptr(), wide.len() as c_int, &mut rc,
                      fmt | DT_SINGLELINE | DT_VCENTER | DT_NOPREFIX | DT_END_ELLIPSIS);
        }
    }

    fn title_align(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32, fmt: u32) {
        unsafe {
            self.set_font(self.font_title);
            let wide: Vec<u16> = s.encode_utf16().collect();
            let mut rc = RECT { left: x, top: y, right: x + w, bottom: y + h };
            SetBkMode(self.dc, TRANSPARENT);
            SetTextColor(self.dc, color);
            DrawTextW(self.dc, wide.as_ptr(), wide.len() as c_int, &mut rc,
                      fmt | DT_SINGLELINE | DT_VCENTER | DT_NOPREFIX | DT_END_ELLIPSIS);
        }
    }

    fn label(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32, bold: bool, small: bool) {
        let fmt = if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_LEFT };
        self.text(s, x, y, w, h, color, fmt, bold, small);
    }

    fn value(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32, mono: bool) {
        if mono {
            self.mono_align(s, x, y, w, h, color, if arabic() { DT_LEFT } else { DT_RIGHT });
        } else {
            let fmt = if arabic() { DT_LEFT } else { DT_RIGHT };
            self.text(s, x, y, w, h, color, fmt, false, false);
        }
    }

    fn mono(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32) {
        self.mono_align(s, x, y, w, h, color, DT_LEFT);
    }

    fn mono_align(&self, s: &str, x: i32, y: i32, w: i32, h: i32, color: u32, fmt: u32) {
        unsafe {
            self.set_font(self.font_mono);
            let wide: Vec<u16> = s.encode_utf16().collect();
            let mut rc = RECT { left: x, top: y, right: x + w, bottom: y + h };
            SetBkMode(self.dc, TRANSPARENT);
            SetTextColor(self.dc, color);
            DrawTextW(self.dc, wide.as_ptr(), wide.len() as c_int, &mut rc,
                      fmt | DT_SINGLELINE | DT_VCENTER | DT_NOPREFIX | DT_END_ELLIPSIS);
        }
    }

    fn rect(&self, x: i32, y: i32, w: i32, h: i32, color: u32) {
        unsafe {
            let b = CreateSolidBrush(color);
            let rc = RECT { left: x, top: y, right: x + w, bottom: y + h };
            FillRect(self.dc, &rc, b);
            DeleteObject(b);
        }
    }

    fn round(&self, x: i32, y: i32, w: i32, h: i32, r: i32, fill: u32, stroke: Option<u32>) {
        unsafe {
            let b = CreateSolidBrush(fill);
            let p = CreatePen(PS_SOLID, 1, stroke.unwrap_or(fill));
            let ob = SelectObject(self.dc, b);
            let op = SelectObject(self.dc, p as *mut c_void);
            RoundRect(self.dc, x, y, x + w, y + h, r * 2, r * 2);
            SelectObject(self.dc, ob);
            SelectObject(self.dc, op);
            DeleteObject(b);
            DeleteObject(p as *mut c_void);
        }
    }

    fn circle(&self, cx: i32, cy: i32, r: i32, fill: u32, stroke: Option<u32>) {
        unsafe {
            let b = CreateSolidBrush(fill);
            let p = CreatePen(PS_SOLID, 2, stroke.unwrap_or(fill));
            let ob = SelectObject(self.dc, b);
            let op = SelectObject(self.dc, p as *mut c_void);
            Ellipse(self.dc, cx - r, cy - r, cx + r, cy + r);
            SelectObject(self.dc, ob);
            SelectObject(self.dc, op);
            DeleteObject(b);
            DeleteObject(p as *mut c_void);
        }
    }

    fn line(&self, x0: i32, y0: i32, x1: i32, y1: i32, color: u32) {
        unsafe {
            let p = CreatePen(PS_SOLID, 1, color);
            let op = SelectObject(self.dc, p as *mut c_void);
            MoveToEx(self.dc, x0, y0, null_mut());
            LineTo(self.dc, x1, y1);
            SelectObject(self.dc, op);
            DeleteObject(p as *mut c_void);
        }
    }
}
/* ------------------------------- chrome --------------------------------- */
const HEADER_H: i32 = 64;
const FOOTER_H: i32 = 28;
const TAB_X: i32 = 320;
const TAB_Y: i32 = 15;
const TAB_W: i32 = 132;
const TAB_H: i32 = 34;
const TAB_GAP: i32 = 6;
const LEFT_W: i32 = 372;

fn tab_rect(i: usize) -> RECT {
    let x = TAB_X + i as i32 * (TAB_W + TAB_GAP);
    RECT { left: x, top: TAB_Y, right: x + TAB_W, bottom: TAB_Y + TAB_H }
}

/* Eight theme dots sit between the theme name and the language button:
   centres from w-292 (Midnight) to w-124 (Carbon), 24 px apart. */
fn theme_dot(i: usize, w: i32) -> (i32, i32) {
    (w - 292 + i as i32 * 24, 32)
}

fn lang_rect(w: i32) -> RECT {
    RECT { left: w - 94, top: 16, right: w - 22, bottom: 48 }
}

fn inside(r: RECT, x: i32, y: i32) -> bool {
    x >= r.left && x < r.right && y >= r.top && y < r.bottom
}

fn tab_label(i: usize) -> &'static str {
    match i {
        0 => t("OVERVIEW", "نظرة عامة"),
        1 => t("BLUETOOTH", "بلوتوث"),
        _ => t("LOG", "السجل"),
    }
}

fn card(g: &Gfx, p: &Theme, x: i32, y: i32, w: i32, h: i32) {
    g.round(x, y, w, h, 12, p.surface, Some(p.border));
}

fn section(g: &Gfx, p: &Theme, s: &str, x: i32, y: i32, w: i32) {
    g.label(s, x, y, w, 18, p.muted, true, true);
}

fn pill(g: &Gfx, _p: &Theme, x: i32, y: i32, w: i32, h: i32, s: &str, fill: u32, fg: u32) {
    g.round(x, y, w, h, h / 2, fill, None);
    let fmt = DT_CENTER | if arabic() { DT_RTLREADING } else { 0 };
    g.text(s, x, y, w, h, fg, fmt, true, true);
}

fn kv(g: &Gfx, p: &Theme, x: i32, y: i32, w: i32, k: &str, v: &str, color: u32) {
    if arabic() {
        g.label(k, x + w / 2, y, w / 2, 20, p.muted, false, true);
        g.value(v, x, y, w / 2 - 8, 20, color, false);
    } else {
        g.label(k, x, y, w / 2, 20, p.muted, false, true);
        g.value(v, x + w / 2, y, w / 2, 20, color, false);
    }
}

/* Both apps register one of these HID product names (Settings -> PC identity
   in Controlatron, button style in R-Controlatron) and both use the
   Bluetooth name "Controlatron". */
fn is_app_name(s: &str) -> bool {
    let l = s.to_lowercase();
    l.contains("controlatron") || l.contains("switchpad") || l.contains("switch pad")
        || l.contains("wireless hid gamepad")
        || l.contains("nintendo switch pro") || l.contains("xbox wireless")
        || l.contains("dualsense")
}

fn phone_raw(a: &App) -> Option<&Raw> {
    a.raws.iter().find(|r| r.report_len == 8 || is_app_name(&r.product))
}

/* R-Controlatron (Rust) adds a mouse collection to the same descriptor, so
   Windows lists a mouse interface next to the gamepad interface. The Java
   Controlatron app never has one. */
fn raw_mouse<'a>(a: &'a App, raw: &Raw) -> Option<&'a Mouse> {
    a.mice.iter().find(|m| m.product.eq_ignore_ascii_case(&raw.product))
        .or_else(|| a.mice.first())
}

fn phone_bt(a: &App) -> Option<BtDev> {
    a.bt.lock().ok().and_then(|list| {
        list.iter()
            .find(|d| is_app_name(&d.name) || d.class == "phone")
            .cloned()
    })
}

fn hex_report(b: &[u8; 7]) -> String {
    b.iter().map(|x| format!("{:02X} ", x)).collect::<String>().trim_end().to_string()
}

fn draw_header(g: &Gfx, p: &Theme, w: i32, a: &App) {
    g.rect(0, 0, w, HEADER_H, p.surface);
    g.rect(0, HEADER_H - 1, w, 1, p.border);
    g.rect(20, 18, 4, 28, p.accent);
    g.title("TESTARON", 34, 8, 280, 30, p.text);
    g.text(t("CONTROLATRON + R-CONTROLATRON BENCH", "منصة اختبار التطبيقين"),
           34, 36, 290, 18, p.muted, DT_LEFT, false, true);

    for i in 0..3 {
        let r = tab_rect(i);
        let active = a.tab == i;
        if active {
            g.round(r.left, r.top, TAB_W, TAB_H, 9, p.surface2, Some(p.border));
            g.rect(r.left + TAB_W / 2 - 14, r.bottom - 4, 28, 2, p.accent);
        }
        let fmt = DT_CENTER | if arabic() { DT_RTLREADING } else { 0 };
        g.text(tab_label(i), r.left, r.top, TAB_W, TAB_H,
               if active { p.text } else { p.muted }, fmt, active, false);
    }

    let name = if arabic() { THEMES[a.theme].name_ar } else { THEMES[a.theme].name_en };
    g.text(name, w - 500, 10, 185, 44, p.muted, DT_RIGHT, false, true);
    for i in 0..THEMES.len() {
        let (cx, cy) = theme_dot(i, w);
        if i == a.theme {
            g.circle(cx, cy, 9, p.bg, Some(p.accent));
            g.circle(cx, cy, 4, p.accent, None);
        } else {
            g.circle(cx, cy, 6, p.border, None);
        }
    }
    let lr = lang_rect(w);
    g.round(lr.left, lr.top, lr.right - lr.left, lr.bottom - lr.top, 16, p.surface2, Some(p.border));
    let lang = if a.lang == LANG_AR { "EN" } else { "ع" };
    let fmt = DT_CENTER | if arabic() { DT_RTLREADING } else { 0 };
    g.text(lang, lr.left, lr.top, lr.right - lr.left, lr.bottom - lr.top, p.text, fmt, true, false);
}

fn draw_footer(g: &Gfx, p: &Theme, w: i32, h: i32, a: &App) {
    let y = h - FOOTER_H;
    g.rect(0, y, w, 1, p.border);
    let sdl = if a.sdl.is_some() { "SDL3" } else { "SDL3 off" };
    let bt = a.bt.lock().map(|v| v.len()).unwrap_or(0);
    let uptime = a.started.elapsed().as_secs();
    let left = format!("{}  ·  {} {}  ·  {} HID  ·  {} BT  ·  {}:{:02}",
                       sdl, a.pads.len(), t("pads", "ذراع"), a.raws.len(), bt,
                       uptime / 60, uptime % 60);
    g.text(&left, 18, y, w / 2, FOOTER_H, p.muted, DT_LEFT, false, true);
    let hint = t("1 2 3 tabs   T theme   L language   F2 log",
                 "1 2 3 تبويب   T السمة   L اللغة   F2 السجل");
    g.text(hint, w / 2, y, w / 2 - 18, FOOTER_H, p.muted,
           if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_RIGHT }, false, true);
}

/* ------------------------------- overview -------------------------------- */
const PAD_BTNS: [&str; 16] = ["A", "B", "X", "Y", "BACK", "GUIDE", "START", "L3", "R3",
    "LB", "RB", "UP", "DOWN", "LEFT", "RIGHT", "MISC"];

fn draw_phone(g: &Gfx, p: &Theme, x: i32, y: i32, w: i32, h: i32, a: &App) {
    card(g, p, x, y, w, h);
    section(g, p, t("PHONE", "الهاتف"), x + 18, y + 12, w - 140);

    let pill_x = if arabic() { x + 18 } else { x + w - 110 };
    let raw = phone_raw(a);
    if let Some(raw) = raw {
        let packets = raw.packets.lock().map(|v| *v).unwrap_or(0);
        let last = raw.last_ms.lock().map(|v| *v).unwrap_or(0);
        let age = now_ms().saturating_sub(last);
        let live = age < 1500 && last > 0;
        let bytes = raw.latest.lock().ok().and_then(|v| *v).unwrap_or([0u8; 7]);
        let mouse = raw_mouse(a, raw);
        let m_bytes = mouse.and_then(|m| m.latest.lock().ok().and_then(|v| *v)).unwrap_or([0u8; 4]);
        let m_live = match mouse {
            Some(m) => now_ms().saturating_sub(m.last_ms.lock().map(|v| *v).unwrap_or(0)) < 1500,
            None => false,
        };
        if live {
            pill(g, p, pill_x, y + 10, 92, 24, t("LIVE", "متصل"), p.good, p.on_accent);
        } else if m_live {
            pill(g, p, pill_x, y + 10, 92, 24, t("MOUSE", "ماوس"), p.accent, p.on_accent);
        } else {
            pill(g, p, pill_x, y + 10, 92, 24, t("IDLE", "خامل"), p.surface2, p.muted);
        }
        g.name_rtl(&raw.product, x + 18, y + 38, w - 36, 26, p.text);
        let app_label = if mouse.is_some() {
            "R-Controlatron (Rust)"
        } else {
            "Controlatron (Java)"
        };
        kv(g, p, x + 18, y + 68, w - 36, t("App", "التطبيق"), app_label, p.accent);
        let transport = if mouse.is_some() {
            t("pad 7 B + mouse 4 B", "يد 7 بايت + ماوس 4 بايت")
        } else {
            t("Bluetooth HID · 7 B", "بلوتوث HID · 7 بايت")
        };
        kv(g, p, x + 18, y + 92, w - 36, t("Transport", "النقل"), transport, p.text);
        let rate = packets as f32 / a.started.elapsed().as_secs_f32().max(1.0);
        kv(g, p, x + 18, y + 116, w - 36, t("Reports", "التقارير"),
           &format!("{}   {:.0} /s", packets, rate), p.text);
        kv(g, p, x + 18, y + 140, w - 36, t("Last report", "آخر تقرير"),
           &(if age < 1000 { format!("{} ms", age) }
             else { format!("{:.1} s", age as f32 / 1000.0) }), p.text);
        if mouse.is_some() {
            g.round(x + 18, y + 164, w - 36, 52, 8, p.bg, Some(p.border));
            g.mono(&hex_report(&bytes), x + 30, y + 166, w - 60, 22, p.accent);
            let mhex: String = m_bytes.iter().map(|b| format!("{:02X} ", b)).collect();
            g.mono(&format!("MOUSE {}", mhex.trim_end()),
                   x + 30, y + 188, w - 60, 22, p.good);
        } else {
            g.round(x + 18, y + 164, w - 36, 34, 8, p.bg, Some(p.border));
            g.mono(&hex_report(&bytes), x + 30, y + 164, w - 60, 34, p.accent);
        }
        g.label(t("Start the app and keep the pad awake.",
                  "شغّل التطبيق وأبقِ لوحة التحكم مستيقظة."),
                x + 18, y + h - 24, w - 36, 18, p.muted, false, true);
    } else if let Some(phone) = phone_bt(a) {
        pill(g, p, pill_x, y + 10, 92, 24, t("PAIRED", "مقترن"), p.surface2, p.accent);
        g.name_rtl(if phone.name.is_empty() { t("Bluetooth phone", "هاتف بلوتوث") } else { &phone.name },
                x + 18, y + 40, w - 36, 28, p.text);
        kv(g, p, x + 18, y + 80, w - 36, t("Address", "العنوان"),
           if phone.address.is_empty() { "--" } else { &phone.address }, p.text);
        kv(g, p, x + 18, y + 106, w - 36, t("Class", "الفئة"),
           t(phone.class, "هاتف"), p.text);
        kv(g, p, x + 18, y + 132, w - 36, t("HID stream", "بث HID"),
           t("waiting", "بالانتظار"), p.warn);
        g.label(t("Phone is paired; open Controlatron or R-Controlatron so its HID",
                  "الهاتف مقترن؛ افتح Controlatron أو R-Controlatron ليبدأ بث HID"),
                x + 18, y + 178, w - 36, 18, p.muted, false, true);
        g.label(t("stream appears here. Keep the screen awake.",
                  "بسبع بايتات ويظهر هنا. أبقِ الشاشة مضيئة."),
                x + 18, y + 198, w - 36, 18, p.muted, false, true);
    } else {
        pill(g, p, pill_x, y + 10, 92, 24, t("NONE", "لا يوجد"), p.surface2, p.muted);
        g.name_rtl(t("No phone yet", "لا يوجد هاتف بعد"), x + 18, y + 40, w - 36, 28, p.text);
        g.label(t("Pair the phone, start Controlatron or R-Controlatron and keep it awake.",
                  "اقرن الهاتف، شغّل Controlatron أو R-Controlatron وأبقِه مستيقظاً."),
                x + 18, y + 86, w - 36, 20, p.muted, false, true);
        g.label(t("Both apps register a 7-byte HID gamepad; it shows up here",
                  "كلا التطبيقين يسجّل يد لعب HID بسبعة بايتات وتظهر هنا"),
                x + 18, y + 112, w - 36, 20, p.muted, false, true);
        g.label(t("as soon as Windows delivers the first report.",
                  "بمجرد وصول أول تقرير من ويندوز."),
                x + 18, y + 132, w - 36, 20, p.muted, false, true);
    }
}

fn draw_controllers(g: &Gfx, p: &Theme, x: i32, y: i32, w: i32, h: i32, a: &App) {
    card(g, p, x, y, w, h);
    section(g, p, t("CONTROLLERS", "أذرع التحكم"), x + 18, y + 12, w - 100);
    if !a.pads.is_empty() {
        pill(g, p, x + w - 54, y + 10, 36, 24, &format!("{}", a.pads.len()), p.surface2, p.accent);
    }
    let mut ry = y + 38;
    if a.pads.is_empty() {
        g.label(t("None detected by SDL3.", "لم يكتشف SDL3 أي ذراع."),
                x + 18, ry + 8, w - 36, 20, p.muted, false, true);
        g.label(t("The raw HID card still shows the phone stream.",
                  "بطاقة HID الخام تعرض بث الهاتف على أي حال."),
                x + 18, ry + 30, w - 36, 20, p.muted, false, true);
        return;
    }
    for (i, pad) in a.pads.iter().enumerate() {
        if ry + 62 > y + h - 10 { break; }
        let sel = i == a.selected;
        g.round(x + 12, ry, w - 24, 58, 9, if sel { p.surface2 } else { p.bg },
                Some(if sel { p.accent } else { p.border }));
        g.circle(x + 26, ry + 20, 4, if pad.packets > 0 { p.good } else { p.muted }, None);
        g.text(&pad.name, x + 38, ry + 6, w - 56, 22, p.text, DT_LEFT, sel, false);
        g.text(&format!("{} pkts   {:.0} Hz", pad.packets, pad.rate),
               x + 38, ry + 28, w - 56, 18, p.muted, DT_LEFT, false, true);
        g.mono(&format!("x{:+.4}", pad.axes[0] as f32 / 32767.0),
               x + w - 190, ry + 28, 72, 18, p.warn);
        g.mono(&format!("y{:+.4}", pad.axes[1] as f32 / 32767.0),
               x + w - 100, ry + 28, 72, 18, p.warn);
        ry += 64;
    }
}

fn draw_live(g: &Gfx, p: &Theme, x: i32, y: i32, w: i32, h: i32, a: &App) {
    card(g, p, x, y, w, h);
    section(g, p, t("LIVE INPUT", "الإدخال المباشر"), x + 18, y + 12, w - 300);
    let (nx, nfmt) = if arabic() {
        (x + 18, DT_LEFT | DT_RTLREADING)
    } else {
        (x + w - 18 - 240, DT_RIGHT)
    };
    if let Some(pad) = a.pads.get(a.selected) {
        g.text(&pad.name, nx, y + 12, 240, 18, p.muted, nfmt, false, true);
    } else {
        g.text(t("no pad selected", "لا يوجد ذراع"), nx, y + 12, 240, 18,
               p.muted, nfmt, false, true);
    }

    let cx1 = x + (w as f32 * 0.29) as i32;
    let cx2 = x + (w as f32 * 0.71) as i32;
    let cy = y + 156;
    let r = 68;
    let (lx, ly, rx, ry) = if let Some(pad) = a.pads.get(a.selected) {
        (pad.axes[0] as i32, pad.axes[1] as i32, pad.axes[2] as i32, pad.axes[3] as i32)
    } else { (0, 0, 0, 0) };
    for (cx, ax, ay, label) in [(cx1, lx, ly, t("LEFT", "يسار")), (cx2, rx, ry, t("RIGHT", "يمين"))] {
        g.circle(cx, cy, r + 8, p.bg, Some(p.border));
        g.circle(cx, cy, r, p.surface2, Some(p.border));
        g.circle(cx, cy, r / 3, p.surface, Some(p.border));
        g.line(cx - r, cy, cx + r, cy, p.border);
        g.line(cx, cy - r, cx, cy + r, p.border);
        let kx = cx + ax * (r - 16) / 32767;
        let ky = cy + ay * (r - 16) / 32767;
        if a.pads.is_empty() {
            g.circle(kx, ky, 18, p.surface, Some(p.muted));
        } else {
            g.circle(kx, ky, 22, p.accent, None);
        }
        let fmt = DT_CENTER | if arabic() { DT_RTLREADING } else { 0 };
        g.text(label, cx - r, cy + r + 10, r * 2, 18, p.muted, fmt, true, true);
        g.mono(&format!("{:+.2}  {:+.2}", ax as f32 / 32767.0, ay as f32 / 32767.0),
               cx - r, cy + r + 30, r * 2, 18, p.warn);
    }

    let bit = a.pads.get(a.selected).map(|p| p.buttons).unwrap_or(0);
    let gap = 6;
    let bw = (w - 36 - 7 * gap) / 8;
    let by = y + h - 76;
    for row in 0..2 {
        for col in 0..8 {
            let idx = row * 8 + col;
            let on = bit & (1u32 << idx) != 0;
            let bx = x + 18 + col * (bw + gap);
            let yy = by + row * 36;
            g.round(bx, yy, bw, 30, 8,
                    if on { p.accent } else { p.bg },
                    Some(if on { p.accent } else { p.border }));
            let fmt = DT_CENTER | DT_NOPREFIX;
            g.text(PAD_BTNS[idx as usize], bx, yy, bw, 30,
                   if on { p.on_accent } else { p.muted }, fmt, on, true);
        }
    }
}

fn draw_raw(g: &Gfx, p: &Theme, x: i32, y: i32, w: i32, h: i32, a: &App) {
    card(g, p, x, y, w, h);
    section(g, p, t("RAW HID REPORTS", "تقارير HID الخام"), x + 18, y + 12, w - 320);
    let count = format!("{} {}", a.raws.len(), t("device(s)", "جهاز"));
    if arabic() {
        g.text(&count, x + 18, y + 12, 240, 18, p.muted, DT_LEFT, false, true);
    } else {
        g.text(&count, x + w - 18 - 200, y + 12, 200, 18, p.muted, DT_RIGHT, false, true);
    }
    if a.raws.is_empty() {
        g.label(t("No HID gamepad found. Pair the phone and wake the app.",
                  "لا توجد يد HID. اقرن الهاتف وشغّل التطبيق."),
                x + 18, y + 50, w - 36, 20, p.muted, false, true);
        g.label(t("This bench reads every HID usage page 1 / usage 5 device.",
                  "يقرأ هذا الاختبار كل جهاز HID بالصفحة 1 والاستخدام 5."),
                x + 18, y + 74, w - 36, 20, p.muted, false, true);
        return;
    }
    let mut ry = y + 38;
    for raw in a.raws.iter().take(3) {
        if ry + 44 > y + h - 8 { break; }
        let count = raw.packets.lock().map(|v| *v).unwrap_or(0);
        let bytes = raw.latest.lock().ok().and_then(|v| *v).unwrap_or([0u8; 7]);
        let phone = raw.report_len == 8 || is_app_name(&raw.product);
        let (bar_x, name_x, name_w, size_x, size_w, size_fmt) = if arabic() {
            (x + w - 15, x + 40, w - 80, x + 18, 60, DT_LEFT)
        } else {
            (x + 12, x + 26, w - 180, x + w - 118, 100, DT_RIGHT)
        };
        if phone {
            g.rect(bar_x, ry + 8, 3, 24, p.accent);
        }
        g.text(&format!("{}   {} pkts", raw.product, count),
               name_x, ry, name_w, 20, p.text,
               if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_LEFT }, phone, true);
        g.text(&format!("{} B", raw.report_len), size_x, ry, size_w, 20, p.muted,
               size_fmt, false, true);
        g.mono(&hex_report(&bytes), x + 26, ry + 20, w - 60, 18, p.accent);
        ry += 48;
    }
}

fn draw_overview(g: &Gfx, p: &Theme, w: i32, h: i32, a: &App) {
    let top = HEADER_H + 16;
    let bottom = h - FOOTER_H - 12;
    let x = 16;
    let phone_h = 248;
    draw_phone(g, p, x, top, LEFT_W, phone_h, a);
    let cy = top + phone_h + 12;
    draw_controllers(g, p, x, cy, LEFT_W, bottom - cy, a);

    let rx = x + LEFT_W + 14;
    let rw = w - rx - 16;
    let live_h = 360;
    draw_live(g, p, rx, top, rw, live_h, a);
    let rawy = top + live_h + 12;
    draw_raw(g, p, rx, rawy, rw, bottom - rawy, a);
}
/* ------------------------------ bluetooth -------------------------------- */
fn dev_status(d: &BtDev) -> (&'static str, &'static str) {
    if d.connected {
        (t("CONNECTED", "متصل"), t("online", "مباشر"))
    } else if d.remembered || d.authenticated {
        (t("PAIRED", "مقترن"), t("known", "معروف"))
    } else {
        (t("NEARBY", "قريب"), t("discovered", "مكتشف"))
    }
}

fn draw_bluetooth(g: &Gfx, p: &Theme, w: i32, h: i32, a: &App) {
    let x = 16;
    let cw = w - 32;
    let top = HEADER_H + 16;
    let bottom = h - FOOTER_H - 12;
    let rtl = arabic();
    card(g, p, x, top, cw, bottom - top);
    let sec_x = if rtl { x + cw - 18 - 380 } else { x + 18 };
    section(g, p, t("NEARBY BLUETOOTH DEVICES", "أجهزة بلوتوث قريبة"),
            sec_x, top + 12, 380);

    let list = a.bt.lock().map(|v| v.clone()).unwrap_or_default();
    let busy = a.bt_busy.load(Ordering::Relaxed);
    let at = a.bt_at.lock().map(|v| *v).unwrap_or(0);
    let age = if at == 0 { 0 } else { now_ms().saturating_sub(at) / 1000 };
    let noun = if arabic() { "جهاز" } else if list.len() == 1 { "device" } else { "devices" };
    let status = if busy {
        t("INQUIRY RUNNING…", "جارٍ البحث…").to_string()
    } else if at == 0 {
        t("STARTING…", "يبدأ…").to_string()
    } else if age <= 1 {
        format!("{} {}  ·  {}", list.len(), noun, t("just now", "الآن"))
    } else {
        format!("{} {}  ·  {}s {}", list.len(), noun, age, t("ago", "مضت"))
    };
    let stat_x = if rtl { x + 18 } else { x + cw - 380 };
    let stat_fmt = if rtl { DT_LEFT | DT_RTLREADING } else { DT_RIGHT };
    g.text(&status, stat_x, top + 12, 362, 18, p.muted, stat_fmt, false, true);

    g.label(t("Real Bluetooth inquiry through the Windows stack. Phones appear with their class;",
              "بحث بلوتوث حقيقي عبر ويندوز. تظهر الهواتف بفئتها؛"),
            x + 18, top + 40, cw - 36, 18, p.muted, false, true);
    g.label(t("pair in Controlatron or R-Controlatron first, then the HID stream shows on Overview.",
              "اقترن من Controlatron أو R-Controlatron أولاً، ثم يظهر بث HID في نظرة عامة."),
            x + 18, top + 60, cw - 36, 18, p.muted, false, true);

    let row_y = top + 92;
    let row_h = 50;
    let max_rows = ((bottom - row_y - 34) / row_h).max(1) as usize;
    if list.is_empty() {
        g.label(if busy { t("Scanning for nearby devices…", "جارٍ البحث عن أجهزة قريبة…") }
                     else { t("No Bluetooth devices found.", "لم يُعثر على أجهزة بلوتوث.") },
                x + 18, row_y + 20, cw - 36, 22, p.muted, false, false);
        g.label(t("Check that the Bluetooth radio is on, then wait one scan.",
                  "تأكد من تشغيل البلوتوث ثم انتظر دورة بحث."),
                x + 36, row_y + 48, cw - 54, 20, p.muted, false, true);
    } else {
        for (i, d) in list.iter().take(max_rows).enumerate() {
            let ry = row_y + i as i32 * row_h;
            if i > 0 {
                g.rect(x + 18, ry, cw - 36, 1, p.border);
            }
            let dot = if d.connected { p.good }
                else if d.remembered || d.authenticated { p.accent } else { p.muted };
            let phone = is_app_name(&d.name);
            let name = if d.name.is_empty() { t("Unknown device", "جهاز غير معروف") } else { &d.name };
            let class = if phone { t("Controlatron / R-Controlatron phone", "هاتف Controlatron / R-Controlatron") }
                        else { t(d.class, bt_class_ar(d.class)) };
            let (label, _sub) = dev_status(d);
            let fill = if d.connected { p.good } else { p.surface2 };
            let fg = if d.connected { p.on_accent } else if d.remembered { p.accent } else { p.muted };
            if rtl {
                g.circle(x + cw - 32, ry + 25, 4, dot, None);
                g.text(name, x + 18, ry + 6, cw - 74, 20, if phone { p.accent } else { p.text },
                       DT_RIGHT | DT_RTLREADING, phone, false);
                g.label(class, x + 18, ry + 25, cw - 74, 16, p.muted, false, true);
                if !d.address.is_empty() {
                    g.mono(&d.address, x + 150, ry + 16, 190, 18, p.muted);
                }
                pill(g, p, x + 18, ry + 12, 122, 26, label, fill, fg);
            } else {
                g.circle(x + 32, ry + 25, 4, dot, None);
                g.text(name, x + 46, ry + 6, cw - 420, 20, if phone { p.accent } else { p.text },
                       DT_LEFT, phone, false);
                g.label(class, x + 46, ry + 25, cw - 420, 16, p.muted, false, true);
                if !d.address.is_empty() {
                    g.mono(&d.address, x + cw - 342, ry + 6, 190, 20, p.muted);
                }
                pill(g, p, x + cw - 140, ry + 12, 122, 26, label, fill, fg);
            }
        }
        if list.len() > max_rows {
            g.label(&format!("+{} {}", list.len() - max_rows, t("more devices", "جهاز إضافي")),
                    x + 18, bottom - 28, cw - 36, 18, p.muted, false, true);
        }
    }

    let note = t("Tip: start Pairing Mode in Controlatron or R-Controlatron so Windows lists the phone by name.",
                 "نصيحة: ابدأ وضع الاقتران في Controlatron أو R-Controlatron ليظهر الهاتف باسمه في ويندوز.");
    g.text(note, x + 18, bottom - 26, cw - 36, 18, p.muted,
           if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_LEFT }, false, true);
}

fn bt_class_ar(class: &'static str) -> &'static str {
    match class {
        "phone" => "هاتف", "computer" => "حاسوب", "audio" => "صوت",
        "peripheral" => "طرفية", "wearable" => "قابل للارتداء", "toy" => "لعبة",
        "imaging" => "تصوير", "network" => "شبكة", "health" => "صحة",
        "known" => "معروف", "adapter" => "محوّل", _ => "جهاز",
    }
}

/* ---------------------------------- log ---------------------------------- */
fn draw_log(g: &Gfx, p: &Theme, w: i32, h: i32, a: &App) {
    let x = 16;
    let cw = w - 32;
    let top = HEADER_H + 16;
    let bottom = h - FOOTER_H - 12;
    card(g, p, x, top, cw, bottom - top);
    let sec_x = if arabic() { x + cw - 18 - 380 } else { x + 18 };
    section(g, p, t("EVENT LOG", "سجل الأحداث"), sec_x, top + 12, 380);
    let hint = t("F2 saves this log to a text file", "F2 يحفظ هذا السجل في ملف نصي");
    g.text(hint, x + 18, bottom - 26, cw - 36, 18, p.muted,
           if arabic() { DT_RIGHT | DT_RTLREADING } else { DT_RIGHT }, false, true);
    let line_h = 18;
    let capacity = ((bottom - top - 54) / line_h).max(1) as usize;
    let start = a.log.lines.len().saturating_sub(capacity);
    let mut y = top + 44;
    if a.log.lines.is_empty() {
        g.label(t("Nothing logged yet.", "لا توجد أحداث بعد."),
                x + 18, y, cw - 36, 20, p.muted, false, false);
        return;
    }
    for l in &a.log.lines[start..] {
        g.mono(l, x + 18, y, cw - 36, 18, p.muted);
        y += line_h;
    }
}

/* -------------------------------- window --------------------------------- */
fn build(g: &Gfx, w: i32, h: i32) {
    let a = state();
    let p = THEMES[a.theme.min(THEMES.len() - 1)];
    g.rect(0, 0, w, h, p.bg);
    draw_header(g, &p, w, a);
    match a.tab {
        0 => draw_overview(g, &p, w, h, a),
        1 => draw_bluetooth(g, &p, w, h, a),
        _ => draw_log(g, &p, w, h, a),
    }
    draw_footer(g, &p, w, h, a);
}

fn save_log(a: &App) -> String {
    let name = format!("Testaron-log-{}.txt", now_ms());
    let _ = std::fs::write(&name, a.log.lines.join("\r\n"));
    name
}

fn select_controller(x: i32, y: i32, a: &mut App) {
    let top = HEADER_H + 16;
    let cy = top + 248 + 12 + 38;
    if x < 16 || x > 16 + LEFT_W {
        return;
    }
    for i in 0..a.pads.len().min(6) {
        let ry = cy + i as i32 * 64;
        if y >= ry && y < ry + 58 {
            a.selected = i;
            let name = a.pads[i].name.clone();
            a.log.add(&format!("selected pad: {}", name));
            return;
        }
    }
}

unsafe extern "system" fn wndproc(hwnd: HWND, msg: u32, w: usize, l: isize) -> isize {
    match msg {
        WM_PAINT => {
            let mut ps: PAINTSTRUCT = std::mem::zeroed();
            let hdc = BeginPaint(hwnd, &mut ps);
            let mut rc = RECT::default();
            GetClientRect(hwnd, &mut rc);
            draw_offset(hdc, rc.right, rc.bottom);
            EndPaint(hwnd, &ps);
            0
        }
        WM_ERASEBKGND => 1,
        WM_TIMER => {
            let app = app();
            poll(app);
            InvalidateRect(hwnd, null(), 0);
            0
        }
        WM_GETMINMAXINFO => {
            let mmi = l as *mut MINMAXINFO;
            if !mmi.is_null() {
                (*mmi).ptMinTrackSize = POINT { x: 1120, y: 700 };
            }
            0
        }
        WM_KEYDOWN => {
            let app = app();
            if w == VK_F1 {
                app.log.add("statistics reset");
                for p in app.pads.iter_mut() {
                    p.packets = 0;
                    p.rate = 0.0;
                }
            } else if w == VK_F5 {
                app.log.add("rescanning raw HID...");
                let (raws, mice) = start_raw_readers();
                app.raws = raws;
                app.mice = mice;
                app.log.add(&format!("{} raw HID gamepad(s), {} app mouse stream(s)",
                                     app.raws.len(), app.mice.len()));
            } else if w == VK_F2 {
                let name = save_log(app);
                app.log.add(&format!("log saved to {}", name));
            } else if w == VK_T {
                app.theme = (app.theme + 1) % THEMES.len();
                app.log.add(&format!("theme: {}", THEMES[app.theme].name_en));
                save_prefs(app.theme, app.lang);
            } else if w == VK_L {
                app.lang = if app.lang == LANG_AR { LANG_EN } else { LANG_AR };
                app.log.add(if app.lang == LANG_AR { "language: Arabic" } else { "language: English" });
                save_prefs(app.theme, app.lang);
            } else if w == VK_1 {
                app.tab = 0;
            } else if w == VK_2 {
                app.tab = 1;
            } else if w == VK_3 {
                app.tab = 2;
            }
            0
        }
        WM_LBUTTONDOWN => {
            let x = (l & 0xFFFF) as i32;
            let y = ((l >> 16) & 0xFFFF) as i32;
            let mut rc = RECT::default();
            GetClientRect(hwnd, &mut rc);
            let cw = rc.right;
            let app = app();
            let mut changed = false;
            if y < HEADER_H {
                for i in 0..3 {
                    if inside(tab_rect(i), x, y) {
                        app.tab = i;
                        changed = true;
                    }
                }
                for i in 0..THEMES.len() {
                    let (cx, cy) = theme_dot(i, cw);
                    let dx = x - cx;
                    let dy = y - cy;
                    if dx * dx + dy * dy <= 11 * 11 {
                        app.theme = i;
                        app.log.add(&format!("theme: {}", THEMES[i].name_en));
                        save_prefs(app.theme, app.lang);
                        changed = true;
                    }
                }
                if inside(lang_rect(cw), x, y) {
                    app.lang = if app.lang == LANG_AR { LANG_EN } else { LANG_AR };
                    app.log.add(if app.lang == LANG_AR { "language: Arabic" } else { "language: English" });
                    save_prefs(app.theme, app.lang);
                    changed = true;
                }
            } else if app.tab == 0 {
                select_controller(x, y, app);
            }
            if changed {
                InvalidateRect(hwnd, null(), 0);
            }
            0
        }
        WM_DESTROY => {
            PostQuitMessage(0);
            0
        }
        _ => DefWindowProcW(hwnd, msg, w, l),
    }
}

fn draw_offset(hdc: HDC, w: i32, h: i32) {
    // Draw into the window DC directly: the double buffer then blits to it.
    let screen = hdc;
    let mem = unsafe { CreateCompatibleDC(screen) };
    let bmp = unsafe { CreateCompatibleBitmap(screen, w, h) };
    let old = unsafe { SelectObject(mem, bmp as *mut c_void) };
    let g = Gfx {
        dc: mem,
        font: unsafe { CreateFontW(-15, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                   CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()) },
        font_bold: unsafe { CreateFontW(-15, 0, 0, 0, FW_BOLD, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                        CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()) },
        font_small: unsafe { CreateFontW(-12, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                         CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()) },
        font_mono: unsafe { CreateFontW(-13, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                        CLEARTYPE_QUALITY, 0, wide("Consolas").as_ptr()) },
        font_title: unsafe { CreateFontW(-26, 0, 0, 0, FW_BOLD, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                         CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()) },
        font_name: unsafe { CreateFontW(-20, 0, 0, 0, FW_SEMIBOLD, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                        CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()) },
    };
    build(&g, w, h);
    unsafe {
        BitBlt(screen, 0, 0, w, h, mem, 0, 0, SRCCOPY);
        SelectObject(mem, old);
        DeleteObject(bmp as *mut c_void);
        DeleteDC(mem);
        DeleteObject(g.font as *mut c_void);
        DeleteObject(g.font_bold as *mut c_void);
        DeleteObject(g.font_small as *mut c_void);
        DeleteObject(g.font_mono as *mut c_void);
        DeleteObject(g.font_title as *mut c_void);
        DeleteObject(g.font_name as *mut c_void);
    }
}

/* Render one frame into a BMP so the layout can be checked without a window. */
fn shot(path: &str, w: i32, h: i32) {
    unsafe {
        let screen = GetDC(null_mut());
        let mut bmi = BITMAPINFO {
            bmiHeader: BITMAPINFOHEADER {
                biSize: std::mem::size_of::<BITMAPINFOHEADER>() as u32,
                biWidth: w, biHeight: h, biPlanes: 1, biBitCount: 32,
                biCompression: 0, biSizeImage: (w * h * 4) as u32,
                biXPelsPerMeter: 2835, biYPelsPerMeter: 2835, biClrUsed: 0, biClrImportant: 0,
            },
            bmiColors: [0; 3],
        };
        let mut bits: *mut c_void = null_mut();
        let bmp = CreateDIBSection(screen, &bmi, 0, &mut bits, null_mut(), 0);
        if bmp.is_null() || bits.is_null() {
            return;
        }
        let mem = CreateCompatibleDC(screen);
        let old = SelectObject(mem, bmp as *mut c_void);
        let g = Gfx {
            dc: mem,
            font: CreateFontW(-15, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                              CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()),
            font_bold: CreateFontW(-15, 0, 0, 0, FW_BOLD, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                   CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()),
            font_small: CreateFontW(-12, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                    CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()),
            font_mono: CreateFontW(-13, 0, 0, 0, FW_NORMAL, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                   CLEARTYPE_QUALITY, 0, wide("Consolas").as_ptr()),
            font_title: CreateFontW(-26, 0, 0, 0, FW_BOLD, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                    CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()),
            font_name: CreateFontW(-20, 0, 0, 0, FW_SEMIBOLD, 0, 0, 0, DEFAULT_CHARSET, 0, 0,
                                   CLEARTYPE_QUALITY, 0, wide("Segoe UI").as_ptr()),
        };
        build(&g, w, h);
        SelectObject(mem, old);
        DeleteDC(mem);
        ReleaseDC(null_mut(), screen);
        let pixels = std::slice::from_raw_parts(bits as *const u8, (w * h * 4) as usize);
        let mut out = Vec::with_capacity(pixels.len() + 60);
        let size = pixels.len() as u32;
        out.extend_from_slice(b"BM");
        out.extend_from_slice(&(size + 54).to_le_bytes());
        out.extend_from_slice(&0u32.to_le_bytes());
        out.extend_from_slice(&54u32.to_le_bytes());
        out.extend_from_slice(&40u32.to_le_bytes());
        out.extend_from_slice(&w.to_le_bytes());
        out.extend_from_slice(&h.to_le_bytes());
        out.extend_from_slice(&1u16.to_le_bytes());
        out.extend_from_slice(&32u16.to_le_bytes());
        out.extend_from_slice(&0u32.to_le_bytes());
        out.extend_from_slice(&size.to_le_bytes());
        out.extend_from_slice(&2835i32.to_le_bytes());
        out.extend_from_slice(&2835i32.to_le_bytes());
        out.extend_from_slice(&0u32.to_le_bytes());
        out.extend_from_slice(&0u32.to_le_bytes());
        out.extend_from_slice(pixels);
        let _ = std::fs::write(path, out);
    }
}

fn main() {
    unsafe {
        let hinst = GetModuleHandleW(null());
        let class = wide("Testaron");
        let wc = WNDCLASSEXW {
            cbSize: std::mem::size_of::<WNDCLASSEXW>() as u32,
            style: CS_HREDRAW | CS_VREDRAW,
            lpfnWndProc: Some(wndproc),
            cbClsExtra: 0,
            cbWndExtra: 0,
            hInstance: hinst,
            hIcon: LoadIconW(hinst, 1 as *const u16),
            hCursor: LoadCursorW(null_mut(), IDC_ARROW as *const u16),
            hbrBackground: null_mut(),
            lpszMenuName: null(),
            lpszClassName: class.as_ptr(),
            hIconSm: LoadIconW(hinst, 1 as *const u16),
        };
        RegisterClassExW(&wc);
        let title = wide("Testaron");
        let hwnd = CreateWindowExW(0, class.as_ptr(), title.as_ptr(),
                                   WS_OVERLAPPEDWINDOW | WS_VISIBLE, CW_USEDEFAULT, CW_USEDEFAULT,
                                   1280, 800, null_mut(), null_mut(), hinst, null_mut());
        if hwnd.is_null() {
            return;
        }
        let (sdl, sdl_error) = match load_sdl() {
            Ok(s) => (Some(s), String::new()),
            Err(e) => (None, e),
        };
        let mut log = Log { lines: Vec::new() };
        log.add("Testaron 2.1 (Rust) - Controlatron + R-Controlatron");
        log.add(if sdl.is_some() { "SDL3 linked" } else { "SDL3 not found - raw HID only" });
        let (raws, mice) = start_raw_readers();
        log.add(&format!("{} raw HID gamepad(s), {} app mouse stream(s)", raws.len(), mice.len()));

        let bt = Arc::new(Mutex::new(Vec::<BtDev>::new()));
        let bt_at = Arc::new(Mutex::new(0u64));
        let bt_busy = Arc::new(AtomicBool::new(false));
        {
            let store = bt.clone();
            let at = bt_at.clone();
            let busy = bt_busy.clone();
            std::thread::spawn(move || bt_loop(store, at, busy));
        }

        let (theme, lang) = load_prefs();
        APP = Some(App {
            sdl,
            sdl_error,
            pads: Vec::new(),
            raws,
            mice,
            selected: 0,
            log,
            started: Instant::now(),
            theme,
            lang,
            tab: 0,
            bt,
            bt_at,
            bt_busy,
        });

        if std::env::var("LAB_FAKE").is_ok() {
            let latest = Arc::new(Mutex::new(Some([0x01, 0x7A, 0x84, 0x2E, 0xD0, 0x0B, 0x00])));
            let packets = Arc::new(Mutex::new(118u64));
            let seen = Arc::new(Mutex::new(now_ms()));
            app().raws.push(Raw {
                product: "Nintendo Switch Pro Controller".to_string(),
                latest, packets, last_ms: seen, report_len: 8,
            });
            app().pads.push(Pad {
                id: 1,
                name: "Nintendo Switch Pro Controller".to_string(),
                axes: [12000, -8000, -3000, 15000, 0, 0],
                buttons: 0x0A05,
                packets: 9234,
                last: Instant::now(),
                rate: 118.0,
            });
            /* Fake R-Controlatron mouse collection unless LAB_JAVA is set
               (then the bench shows the gamepad-only Java app). */
            if std::env::var("LAB_JAVA").is_err() {
                let mlatest = Arc::new(Mutex::new(Some([0x01, 0x05, 0xFE, 0x00])));
                let mpackets = Arc::new(Mutex::new(42u64));
                let mseen = Arc::new(Mutex::new(now_ms()));
                app().mice.push(Mouse {
                    product: "Nintendo Switch Pro Controller".to_string(),
                    latest: mlatest, packets: mpackets, last_ms: mseen, report_len: 5,
                });
            }
            if let Ok(mut list) = app().bt.lock() {
                list.insert(0, BtDev {
                    name: "Controlatron".to_string(),
                    address: "A4:50:46:12:34:56".to_string(),
                    class: "phone", connected: true, remembered: true, authenticated: true,
                });
            }
        }
        if let Ok(path) = std::env::var("LAB_SHOT") {
            if let Ok(v) = std::env::var("LAB_THEME") {
                app().theme = v.parse().unwrap_or(0).min(THEMES.len() - 1);
            }
            if let Ok(v) = std::env::var("LAB_LANG") {
                app().lang = if v.eq_ignore_ascii_case("ar") { LANG_AR } else { LANG_EN };
            }
            if let Ok(v) = std::env::var("LAB_TAB") {
                app().tab = v.parse().unwrap_or(0).min(2);
            }
            if app().tab == 1 {
                for _ in 0..50 {
                    if app().bt_at.lock().map(|v| *v).unwrap_or(0) > 0 {
                        break;
                    }
                    std::thread::sleep(Duration::from_millis(100));
                }
                if std::env::var("LAB_FAKE").is_ok() {
                    if let Ok(mut list) = app().bt.lock() {
                        list.insert(0, BtDev {
                            name: "Controlatron".to_string(),
                            address: "A4:50:46:12:34:56".to_string(),
                            class: "phone", connected: true, remembered: true, authenticated: true,
                        });
                    }
                }
            }
            shot(&path, 1280, 800);
            return;
        }
        ShowWindow(hwnd, SW_SHOW);
        UpdateWindow(hwnd);
        SetFocus(hwnd);
        SetTimer(hwnd, 1, 40, null_mut());
        let mut msg: MSG = std::mem::zeroed();
        while GetMessageW(&mut msg, null_mut(), 0, 0) > 0 {
            TranslateMessage(&msg);
            DispatchMessageW(&msg);
        }
    }
}