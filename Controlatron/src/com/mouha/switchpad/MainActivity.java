package com.mouha.switchpad;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.content.pm.ActivityInfo;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.animation.ValueAnimator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executor;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Controlatron v5.0 - locked performance, minimal menu, Rust core.
 *
 * HID descriptor and 7-byte report layout are IDENTICAL to v1.2 - v3.2.
 * USB cable is charging only.
 *
 * What is new in v4.1 over v4.0:
 *  - Rust native core: sound synthesis, curve LUT, protocol self-test
 *  - touch-to-HID path: unbuffered dispatch, cached palette, no per-frame allocs
 *  - PC rumble through HID output report 2 + shim Rumble callback
 *  - pairing mode, forget host, BLUETOOTH_ADVERTISE permission
 *  - HID watchdog, reconnect backoff, virtual-cable-unplug handling
 *  - local crash log + profile corruption recovery
 *  - proper back hierarchy and fullscreen edge-to-edge layout
 *
 * What was new in v4.0:
 *  - contrast-aware typography and theme-derived accents on every surface
 *  - connection pill distinguishes linked / ready / idle instead of glowing
 *    green before a host exists
 *  - rebuilt colour picker: starts from the current colour, keeps its rounded
 *    preview while dragging, and shows live HSV + hex readout
 *  - legacy profile backgrounds migrate correctly to Custom
 *  - renaming the pad now updates the HID name immediately
 *  - smoother glyph filtering, dithered pad cache and a visible MENU affordance
 *  - sliders snap to their step; reset restores the documented 500 Hz rate
 *  - no INTERNET permission; package identity and signing key are unchanged
 *
 * Never changed: DESCRIPTOR, 7-byte report, registerApp(), autoConnect(),
 * pairing, sender FIFO / heartbeat, PadView touch ownership, profile keys,
 * app identity, and the switchpad keystore.
 */
public class MainActivity extends Activity {

    /* Output report 2: two 8-bit rumble strengths (left, right).
       Feature report 3: identification + capability magic read by the shim. */
    private static final int OUTPUT_REPORT_ID = 2;
    private static final int FEATURE_REPORT_ID = 3;
    private static final String FEATURE_MAGIC = "CTRLTRONv1RUMBLE";

    /* Report ID 1 and its 7-byte layout are frozen. Report IDs 2 (rumble
       output) and 3 (identity feature) are additive and optional. */
    private static final byte[] DESCRIPTOR = new byte[] {
        0x05, 0x01, 0x09, 0x05, (byte) 0xA1, 0x01, (byte) 0x85, 0x01,
        0x09, 0x01, (byte) 0xA1, 0x00,
        0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35,
        0x15, (byte) 0x81, 0x25, 0x7F, 0x75, 0x08, (byte) 0x95, 0x04, (byte) 0x81, 0x02,
        (byte) 0xC0,
        0x09, 0x39, 0x15, 0x00, 0x25, 0x07, 0x35, 0x00,
        0x46, 0x3B, 0x01, 0x65, 0x14, 0x75, 0x04, (byte) 0x95, 0x01, (byte) 0x81, 0x42,
        0x75, 0x04, (byte) 0x95, 0x01, (byte) 0x81, 0x03,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x10, 0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, (byte) 0x95, 0x10, (byte) 0x81, 0x02,
        /* ---- Output report 2: rumble (left, right), inside the same
                application collection. Separate application collections can
                make Windows hidbth reject the descriptor. ---- */
        0x06, 0x00, (byte) 0xFF,
        0x09, 0x01,
        (byte) 0x85, OUTPUT_REPORT_ID,
        0x15, 0x00,
        0x26, (byte) 0xFF, 0x00,
        0x75, 0x08,
        (byte) 0x95, 0x02,
        (byte) 0x91, 0x02,
        /* ---- Feature report 3: 16-byte identity / capability ---- */
        0x09, 0x02,
        (byte) 0x85, FEATURE_REPORT_ID,
        0x15, 0x00,
        0x26, (byte) 0xFF, 0x00,
        0x75, 0x08,
        (byte) 0x95, 0x10,
        (byte) 0xB1, 0x02,
        (byte) 0xC0
    };

    private static final String[] CURVE_NAMES = { "Linear", "Precision", "Responsive", "Turbo" };
    private static final String[] STYLE_NAMES = { "Nintendo", "Xbox", "PlayStation" };

    private static final int C_LSTICK = 1, C_RSTICK = 2, C_L3 = 3, C_R3 = 4;
    private static final int C_UP = 5, C_RIGHT = 6, C_DOWN = 7, C_LEFT = 8;
    private static final int C_A = 9, C_B = 10, C_X = 11, C_Y = 12;
    private static final int C_L = 13, C_R = 14, C_ZL = 15, C_ZR = 16;
    private static final int C_PLUS = 17, C_MINUS = 18, C_HOME = 19, C_CAPTURE = 20;


    private static final int B_A = 0, B_B = 1, B_X = 2, B_Y = 3;
    private static final int B_L = 4, B_R = 5, B_ZL = 6, B_ZR = 7;
    private static final int B_PLUS = 8, B_MINUS = 9, B_HOME = 10, B_CAPTURE = 11;
    private static final int B_L3 = 12, B_R3 = 13;

    private static final int SCREEN_PAD = 0, SCREEN_MENU = 1, SCREEN_SETTINGS = 2,
            SCREEN_COLOR = 3, SCREEN_PROFILES = 4, SCREEN_LINK = 5, SCREEN_ABOUT = 6,
            SCREEN_DEVICES = 7;

    /* Eight themes, identical to R-Controlatron. Every one is a vertical
       gradient: THEME_BG at the top, THEME_BG2 at the bottom, THEME_PANEL for
       cards and THEME_ACCENT for the one strong colour. Text and icons flip
       with the light themes. Carbon is AMOLED black. */
    private static final int[] THEME_BG = {
        0xFF070B16, 0xFF04171B, 0xFF1B0A14, 0xFF06170F, 0xFFF4F7FC,
        0xFF1C1008, 0xFF140B24, 0xFF000000
    };
    private static final int[] THEME_BG2 = {
        0xFF02040A, 0xFF01090E, 0xFF0B0409, 0xFF020A06, 0xFFE4EAF5,
        0xFF0C0603, 0xFF090412, 0xFF000000
    };
    private static final int[] THEME_PANEL = {
        0xFF111827, 0xFF0A2A2E, 0xFF2A1220, 0xFF0D2418, 0xFFFFFFFF,
        0xFF2A1A10, 0xFF221536, 0xFF0D0D0D
    };
    private static final int[] THEME_ACCENT = {
        0xFF6EA8FF, 0xFF38E8C8, 0xFFFF7EB6, 0xFF62E08A, 0xFF2563EB,
        0xFFFF9F43, 0xFFB388FF, 0xFFE6E9F0
    };
    private static final String[] THEME_NAMES = {
        "Midnight", "Ocean", "Sakura", "Forest", "Daylight", "Sunset", "Grape", "Carbon"
    };
    private static final int THEME_RGB = -1, THEME_RGM = -1;

    private static final String[] REPORT_RATE_NAMES = { "125 Hz", "250 Hz", "500 Hz" };
    private static final int[] REPORT_RATE_MS = { 8, 4, 2 };
    private static final String[] REPORT_RATE_LABELS = { "125 Hz", "250 Hz", "500 Hz" };


    private SharedPreferences prefs;
    private String padName = "Controlatron";
    private int uiScalePct = 100, stickScalePct = 100, buttonPct = 100, deadzonePct = 8;
    private int themeIndex = 0, curve = 2, customBg = 0xFF12141A;
    /* Visual button language only. HID bits / report bytes never change. */
    private int buttonStyle = 0;
    private boolean showLabels = true, invertX = false, invertY = false, hapticsOn = true;
    private boolean showLatency = true;
    private boolean rumbleOn = true, autoConnectEnabled = true;
    private boolean keepScreenOn = true;
    private boolean btEventsOn = false;
    private String lastHostName = "";
    /* false = real-controller stick, true = normal mobile-game stick. */
    private boolean floatingStick = true;
    private int stickRangePct = 100;
    /* v8.0 feel options. 3D buttons are experimental and off by default. */
    private boolean buttons3d = false, stickFree = true;
    private boolean hapticButtons = true, hapticStick = true;
    private boolean uiSounds = true, connSounds = true;
    private boolean cutoutOn = true, focusMode = false;
    private int stickFreePct = 22;
    /* v8.0 finish: tactile menu press, secure window, preset identity and a
       pannable/zoomable photo background. */
    private boolean tactileUi = true, secureWindow = false;
    private boolean identityFollowsPreset = true;
    private int bgZoomPct = 100;
    private float bgFx = 0.5f, bgFy = 0.5f;
    /* Accent override, menu button scale and the pad title toggle. */
    private int accentColor = 0, menuScalePct = 100;
    private boolean padTitle = true, edgeGlowOn = true;
    /* -1 = the stick art follows the button style. 0/1/2 picks one art set
       on its own, so a PlayStation pad can have Xbox sticks. */
    private int stickStyleOverride = 2;
    private boolean configTampered = false;
    private Bitmap[] stickBaseBmps = new Bitmap[3], stickKnobBmps = new Bitmap[3];
    private final long[] lastStickHapticMs = new long[2];
    private int settingsZoomPct = 130;
    private volatile int reportRateIndex = 0;
    private volatile float[] curveLut;
    private int themeCacheIndex = Integer.MIN_VALUE;
    private int themeCacheBg, themeCacheBg2, themeCachePanel, themeCacheAccent, themeCacheText;
    /* Optional photo behind the pad. It is copied into app storage once, so the
       pad keeps its background even after the gallery permission is gone. */
    private static final int REQUEST_BG_IMAGE = 4711;
    private Bitmap bgBitmap;
    private String bgImagePath = "";
    private int bgDimPct = 55;
    private boolean scrollToTopOnce = false;
    private int reconnectBackoffMs = 450, registerBackoffMs = 450;
    private final java.util.List<View> entranceViews = new java.util.ArrayList<>();
    private boolean animationsEnabled = true;
    private int profilesParent = SCREEN_SETTINGS;
    private String lastCrashText = "";
    /* v9.16 parity with R-Controlatron: swaps, turbo, menu side, haptic
       sliders and idle snooze. */
    private boolean swapFace = false, swapSticks = false, swapTriggers = false, menuLeft = false;
    private boolean idleSnooze = true;
    private int idleMinutes = 5;
    private int hapticPct = 100, hapticMs = 14;
    private int turboMask = 0, turboHz = 8;
    private volatile boolean turboOn = false;
    private volatile long lastActivityMs = 0;
    private boolean snoozed = false;
    private View snoozeView = null;
    private TextView updateLabel = null;
    private final Runnable updatePoll = new Runnable() {
        @Override public void run() {
            if (updateLabel != null) updateLabel.setText(updateSummary());
            if (screen == SCREEN_SETTINGS && settingsPage == 3 && overlay != null
                    && overlay.getVisibility() == View.VISIBLE) {
                handler.postDelayed(this, 700);
            } else {
                updateLabel = null;
            }
        }
    };
    private final Runnable snoozeTick = new Runnable() {
        @Override public void run() {
            long now = SystemClock.uptimeMillis();
            if (!idleSnooze || snoozed || screen != SCREEN_PAD || layoutEdit || view == null
                    || !view.hasNoPointers()) {
                lastActivityMs = now;
            } else if (host != null && now - lastActivityMs >= idleMinutes * 60000L) {
                enterSnooze();
            }
            handler.postDelayed(this, 5000);
        }
    };
    private final Runnable turboTick = new Runnable() {
        @Override public void run() {
            boolean want = turboMask != 0 && host != null && !snoozed
                    && (buttonBits & turboMask & 0x0F) != 0;
            if (want) {
                turboOn = !turboOn;
                synchronized (reportLock) { buildAndQueue(true); }
            } else if (turboOn) {
                turboOn = false;
                if (host != null) {
                    synchronized (reportLock) { buildAndQueue(true); }
                }
            }
            handler.postDelayed(this, Math.max(25, 500 / clampInt(turboHz, 2, 20)));
        }
    };
    private volatile long lastRumbleMs = 0;
    private Runnable registerWatchdog;
    private Runnable connectWatchdog;
    private int connectFails = 0;
    /* Set when the remembered PC does not answer: the app then tries every
       bonded computer/phone instead of retrying the dead one forever. */
    private boolean skipSavedHost = false;
    private boolean layoutEdit = false;
    /* Per-control size multipliers used by the size/placement editor. */
    private final float[] customScale = new float[C_CAPTURE + 1];
    private boolean initStarted = false, enableAsked = false;
    private boolean permissionRequestInFlight = false;
    /* Android shows the "make visible" dialog with a system window, and a
       repeated ask on every reconnect is noise. One ask per app run. */
    private boolean discoverableAsked = false;
    private boolean permissionsDenied = false;
    private int hapticLevel = 1;
    private int screen = SCREEN_PAD, settingsPage = 0;
    private String status = "Starting...";
    private volatile int reportsSent = 0, reportsFailed = 0, reportsRetried = 0, reconnects = 0;
    private volatile int lastX, lastY, lastRx, lastRy, lastHat, lastButtons;
    private long connectedAt = 0;

    private final float[][] customPos = new float[21][2];

    private volatile BluetoothHidDevice hid;
    private volatile BluetoothDevice host;
    private volatile boolean registered;
    private boolean reconnectPending = false, reRegisterPending = false;

    /* ---- report path: all report writes guarded by reportLock ---------- */
    private final Object reportLock = new Object();
    private final Object sendLock = new Object();
    private final byte[] scratch = new byte[7];
    private final byte[] pending = new byte[7];
    private final byte[] sending = new byte[7];
    private final byte[] lastSent = new byte[7];
    private boolean hasSent = false;
    /* The 700 ms heartbeat must still go out even when nothing changed. */
    private volatile boolean forceSend = false;
    private boolean pendingReady = false;
    /* Button/hat transitions bypass the rate limiter: a quick tap must never
       be swallowed by stick traffic or wait for the next 8 ms slot. */
    private boolean pendingUrgent = false;
    /* Button/D-pad transitions go through a small FIFO so several quick taps
       can never be merged into one report or lost behind stick traffic. */
    private static final int QCAP = 24;
    private final byte[][] eventQ = new byte[QCAP][7];
    private final long[] eventQns = new long[QCAP];
    private final long[] eventQev = new long[QCAP];
    private int qHead = 0, qCount = 0;
    private volatile long pendingNs = 0;
    /* Honest latency: time from the Android touch event to sendReport() done. */
    private volatile long pendingEventMs = 0;
    private volatile long lastEventMs = 0;
    private volatile long latencyNs = 0;
    private volatile long peakNs = 0;
    private volatile boolean senderRunning = false;
    /* Timestamp of the last HID write, shared by the sender and the touch
       thread so a stick report can go out without a thread wake-up. */
    private volatile long lastSendNs = 0;
    private final Object hidSendLock = new Object();
    private final byte[] directBuf = new byte[7];
    private Thread senderThread;
    private volatile BluetoothHidDevice sendHid;
    private volatile BluetoothDevice sendHost;

    private volatile boolean destroyed = false;
    /* Single volatile bitmask: no array race between touch thread and renderer. */
    private volatile int buttonBits = 0;
    private volatile float lx, ly, rx, ry;
    private volatile int hat = 8;
    private volatile boolean dpadUp, dpadRight, dpadDown, dpadLeft;
    private PadView view;
    /* Native Android UI for the menu / settings / colour picker. No canvas
       coordinates, no clipping, no overlap with the controls behind it. */
    private FrameLayout root;
    private FrameLayout overlay;
    private LinearLayout panelHost;
    private LinearLayout editBar;
    private TextView editHint;
    private TextView statusPill;
    private TextView menuStatusText, menuStatsText;
    private boolean backArmed;
    private boolean panelClosing;
    private int drawerW;
    private String activeProfile = "Default";
    private int selectedProfile = 0;
    /* Native colour picker state (the old canvas picker used PadView fields). */
    private float nativeH = 0.6f, nativeS = 0.85f, nativeV = 0.85f;
    private Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());
    /* Sound and vibration never run on the touch thread. A slow vibrator or
       audio mixer can otherwise delay the next MotionEvent (queued taps). */
    private Handler feedbackHandler;
    /* v8.0: three small generated clips. Only the app UI uses them; the pad
       buttons never make a sound, so play stays silent. */
    private android.media.SoundPool soundPool;
    private int sndClick = 0, sndConn = 0, sndDisc = 0;
    private static final int SND_CLICK = 0, SND_CONN = 1, SND_DISC = 2;
    private View edgeGlow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception ignored) { }
        applyMaxRefreshRate();
        Strings.load(this);
        prefs = getSharedPreferences("switchpad", MODE_PRIVATE);
        for (int i = 0; i < customPos.length; i++) {
            customPos[i][0] = Float.NaN;
            customPos[i][1] = Float.NaN;
        }
        for (int i = 0; i < customScale.length; i++) customScale[i] = 1f;
        animationsEnabled = Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled();
        loadConfig();
        refreshThemeCache();
        loadBackgroundImage();
        refreshCurveLut();
        android.util.Log.i("Controlatron", "native=" + NativeCore.AVAILABLE
                + " v=" + NativeCore.VERSION + " abi=" + Build.SUPPORTED_ABIS[0]);
        installCrashHandler();
        loadLastCrash();
        UpdateBridge.init(this);
        UpdateBridge.start();
        checkCopyIntegrity();
        initVibrator();
        applyKeepScreenOn();
        registerBtEvents();
        HandlerThread ft = new HandlerThread("switchpad-feedback",
                android.os.Process.THREAD_PRIORITY_BACKGROUND);
        ft.start();
        feedbackHandler = new Handler(ft.getLooper());
        view = new PadView(this);
        buildUi();
        setContentView(root);
        /* The app language decides the direction, never the phone locale: an
           English pad on an Arabic phone must stay left-to-right. */
        int dir = Strings.arabic ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;
        root.setLayoutDirection(dir);
        getWindow().getDecorView().setLayoutDirection(dir);
        root.requestApplyInsets();
        applyCutoutMode();
        applyFocusMode();
        applySecureWindow();
        showCrashRecovery();
        showFirstRun();
        /* The permission dialog would cover the intro, so it waits until the
           tutorial is done (or comes at once for a returning user). */
        if (prefs.getBoolean("seen_intro", false)) requestPermissionsIfNeeded();
        startSender();
        initBluetooth();
        neutral();
        startThemeAnim();
        handler.postDelayed(safetyTick, 1200);
        lastActivityMs = SystemClock.uptimeMillis();
        handler.postDelayed(snoozeTick, 5000);
        handler.postDelayed(turboTick, 60);
    }

    /* ---- native UI (menu / settings / colour) ---------------------------- */
    private int statusBarPx() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (id <= 0) return 0;
        try { return getResources().getDimensionPixelSize(id); } catch (Throwable t) { return 0; }
    }

    private float uiMm() {
        if (view != null && view.getWidth() > 0 && view.getHeight() > 0) {
            return Math.min(view.getWidth(), view.getHeight());
        }
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        return Math.min(dm.widthPixels, dm.heightPixels);
    }

    /* ---- native UI (menu / settings / colour) ---------------------------- */
    private int onAccent() {
        int c = accent();
        double lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c);
        return lum > 150d ? 0xFF10141C : 0xFFFFFFFF;
    }

    private int accentBright() { return blend(accent(), 0xFFFFFFFF, 0.16f); }
    private int accentDim() { return blend(accent(), bg(), 0.70f); }
    /* iOS-style green switch in the default theme, theme accent elsewhere. */
    private int switchOn() { return accent(); }

    private RippleDrawable ripple(Drawable content, int color) {
        return new RippleDrawable(ColorStateList.valueOf(color), content, null);
    }

    /* Panel headings keep one phone-friendly size, whatever the old call site
       passed in, so every page reads the same. */
    private Typeface uiFace(String family, boolean bold) {
        Typeface arabicFace = Strings.face(this, bold);
        return arabicFace != null ? arabicFace
                : Typeface.create(family, bold ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** Every visible label goes through here, so Arabic is complete. */
    private String tr(String en) { return Strings.t(en); }

    private TextView uiTitle(String s, float px) {
        TextView t = uiText(s, dp(20f));
        t.setTextColor(accentBright());
        t.setTypeface(uiFace("sans-serif-medium", false));
        t.setLetterSpacing(Strings.arabic ? 0f : 0.02f);
        return t;
    }

    private TextView uiSub(String s, float px) {
        TextView t = uiText(s, dp(13f));
        t.setTextColor(blend(textColor(), bg(), 0.26f));
        t.setLineSpacing(dp(3f), 1f);
        if (Strings.arabic) t.setTextDirection(View.TEXT_DIRECTION_RTL);
        return t;
    }

    /** Small uppercase section label: gives the settings a grouped look. */
    private void section(LinearLayout parent, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        int d = Math.max(3, (int) dp(6f));
        LinearLayout.LayoutParams dpl = new LinearLayout.LayoutParams(d, d);
        dpl.rightMargin = (int) dp(7f);
        dot.setLayoutParams(dpl);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setColor(accent());
        dotBg.setShape(GradientDrawable.OVAL);
        dot.setBackground(dotBg);
        row.addView(dot);
        String label = tr(title);
        if (!Strings.arabic) label = label.toUpperCase(Locale.US);
        TextView t = uiText(label, dp(12f));
        t.setTextColor(blend(textColor(), bg(), 0.20f));
        t.setTypeface(uiFace("sans-serif-medium", false));
        t.setLetterSpacing(Strings.arabic ? 0f : 0.14f);
        row.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) dp(20f);
        lp.bottomMargin = (int) dp(8f);
        row.setLayoutParams(lp);
        parent.addView(row);
    }

    /* ---- phone-first UI scale and shared building blocks ----------------- */

    /** Density-independent size. Panels are read at arm's length on a phone,
        so their type and spacing use dp, not the pad's mm scale. */
    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    /** Card surface that stays visible on both dark and light themes. */
    private int surfaceColor() {
        return lightSurface(panel()) ? blend(panel(), 0xFFFFFFFF, 0.72f)
                : blend(panel(), 0xFFFFFFFF, 0.085f);
    }

    private int hairline() {
        return lightSurface(panel()) ? 0x33000000 : 0x38FFFFFF;
    }

    private int quietText() {
        return blend(textColor(), bg(), 0.17f);
    }

    private TextView uiLabel(String s) {
        TextView t = uiText(s, dp(15f));
        t.setTextColor(blend(textColor(), bg(), 0.08f));
        return t;
    }

    private TextView uiValue(String s) {
        TextView t = uiText(s, dp(13.5f));
        t.setTextColor(quietText());
        t.setTypeface(uiFace("sans-serif-medium", false));
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return t;
    }

    private TextView uiHint(String s) {
        TextView t = uiText(s, dp(12.5f));
        t.setTextColor(quietText());
        t.setLineSpacing(dp(3f), 1f);
        if (Strings.arabic) t.setTextDirection(View.TEXT_DIRECTION_RTL);
        return t;
    }

    private void addRow(LinearLayout parent, View row) {
        addRow(parent, row, 0f);
    }

    private void addRow(LinearLayout parent, View row, float bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = (int) dp(bottomDp == 0f ? 7f : bottomDp);
        parent.addView(row, lp);
    }

    private void addGap(LinearLayout parent, float heightDp) {
        View v = new View(this);
        parent.addView(v, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(heightDp)));
    }

    /** Quiet grouped container: rounded surface, no heavy borders. */
    private LinearLayout group() {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(surfaceColor());
        gd.setCornerRadius(dp(18f));
        gd.setStroke(1, hairline());
        g.setBackground(gd);
        g.setPadding((int) dp(14f), (int) dp(7f), (int) dp(14f), (int) dp(7f));
        return g;
    }

    /** Big page title, quiet version line, optional back pill. */
    private LinearLayout pageHead(String title, String subtitle, boolean back) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        if (back) {
            /* In English the arrow follows the word. In Arabic the same
               arrow lands at the end of the reading order, on the left. */
            Button b = uiOutlineAction(tr("BACK") + "  \u203A", new View.OnClickListener() {
                @Override public void onClick(View v) { showPanel(SCREEN_MENU); }
            });
            b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dp(13f));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, (int) dp(38f));
            b.setLayoutParams(bp);
            b.setMinimumHeight((int) dp(38f));
            b.setPadding((int) dp(16f), 0, (int) dp(16f), 0);
            wrap.addView(b);
        }
        TextView t = uiText(title, dp(27f));
        t.setTextColor(textColor());
        t.setTypeface(uiFace("sans-serif-black", false));
        t.setLetterSpacing(Strings.arabic ? 0f : -0.01f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = (int) dp(back ? 14f : 0f);
        t.setLayoutParams(tp);
        wrap.addView(t);
        TextView s = uiText(subtitle, dp(12.5f));
        s.setTextColor(quietText());
        s.setLetterSpacing(Strings.arabic ? 0f : 0.02f);
        wrap.addView(s);
        return wrap;
    }

    /** Tappable navigation row: label left, detail and chevron right. */
    private LinearLayout navRow(String label, String detail, final Runnable click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight((int) dp(56f));
        r.setPadding((int) dp(6f), (int) dp(5f), (int) dp(2f), (int) dp(5f));
        TextView t = uiLabel(label);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(t);
        if (detail != null && detail.length() > 0) {
            TextView d = uiValue(detail);
            d.setMaxWidth((int) dp(150f));
            d.setSingleLine(true);
            d.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams dpl = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dpl.setMarginStart((int) dp(10f));
            d.setLayoutParams(dpl);
            r.addView(d);
        }
        /* One glyph: bidi mirrors it in Arabic, so it always points the way
           the row opens. */
        TextView chev = uiText("\u203A", dp(20f));
        chev.setTextColor(blend(accent(), textColor(), 0.45f));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.leftMargin = (int) dp(6f);
        chev.setLayoutParams(cp);
        r.addView(chev);
        r.setClickable(true);
        r.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.TRANSPARENT);
        gd.setCornerRadius(dp(14f));
        r.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.16f)));
        return r;
    }

    private void divider(LinearLayout parent) {
        View v = new View(this);
        v.setBackgroundColor(hairline());
        parent.addView(v, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, (int) dp(0.7f))));
    }

    /** Segmented control for the three settings pages. */
    private LinearLayout tabBar() {
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(lightSurface(panel()) ? blend(panel(), 0xFF000000, 0.06f)
                : blend(panel(), 0xFF000000, 0.30f));
        gd.setCornerRadius(dp(15f));
        gd.setStroke(1, hairline());
        seg.setBackground(gd);
        seg.setPadding((int) dp(4f), (int) dp(4f), (int) dp(4f), (int) dp(4f));
        String[] tabs = { tr("Pad"), tr("Look"), tr("Feel"), tr("System") };
        for (int i = 0; i < tabs.length; i++) {
            final int page = i;
            boolean on = settingsPage == i;
            TextView t = uiText(tabs[i], dp(13.5f));
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setTextColor(on ? onAccent() : quietText());
            t.setTypeface(uiFace("sans-serif-medium", false));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(12f));
            bg.setColor(on ? accent() : Color.TRANSPARENT);
            t.setBackground(bg);
            t.setPadding(0, (int) dp(9f), 0, (int) dp(9f));
            t.setClickable(true);
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (settingsPage == page) return;
                    settingsPage = page;
                    scrollToTopOnce = true;
                    showPanel(SCREEN_SETTINGS);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) lp.leftMargin = (int) dp(4f);
            t.setLayoutParams(lp);
            seg.addView(t);
        }
        return seg;
    }

    /** Small round icon button: one tap, no label, no wide surface. */
    private View iconButton(int iconRes, String desc, final Runnable click) {
        ImageView iv = new ImageView(this);
        int size = (int) dp(40f);
        iv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        iv.setImageResource(iconRes);
        iv.setColorFilter(textColor(), PorterDuff.Mode.SRC_IN);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(lightSurface(panel()) ? blend(panel(), 0xFF000000, 0.06f)
                : blend(panel(), 0xFFFFFFFF, 0.07f));
        gd.setStroke(1, hairline());
        iv.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.18f)));
        int ip = (int) dp(10f);
        iv.setPadding(ip, ip, ip, ip);
        iv.setContentDescription(desc);
        iv.setClickable(true);
        iv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        return iv;
    }

    /** Round icon with a small caption, used for the two quick actions. */
    private View iconAction(int iconRes, String label, boolean primary, final Runnable click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding((int) dp(10f), (int) dp(6f), (int) dp(10f), (int) dp(6f));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                (int) dp(104f), ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.leftMargin = (int) dp(4f);
        clp.rightMargin = (int) dp(4f);
        col.setLayoutParams(clp);

        ImageView iv = new ImageView(this);
        int size = (int) dp(50f);
        iv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        iv.setImageResource(iconRes);
        iv.setColorFilter(primary ? onAccent() : accentBright(), PorterDuff.Mode.SRC_IN);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(primary ? accent() : blend(accent(), panel(), 0.26f));
        gd.setStroke(1, primary ? blend(accent(), 0xFFFFFFFF, 0.22f) : hairline());
        iv.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.22f)));
        int ip = (int) dp(13f);
        iv.setPadding(ip, ip, ip, ip);
        col.addView(iv);

        TextView t = uiText(label, dp(11.5f));
        t.setTextColor(primary ? accentBright() : quietText());
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTypeface(uiFace("sans-serif-medium", true));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = (int) dp(6f);
        t.setLayoutParams(tp);
        col.addView(t);

        col.setClickable(true);
        col.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        return col;
    }

    /** Small round action for the four top buttons in the side menu. */
    private View roundAction(int iconRes, String label, boolean primary, final Runnable click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding((int) dp(3f), (int) dp(4f), (int) dp(3f), (int) dp(4f));
        col.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView iv = new ImageView(this);
        int size = (int) dp(46f);
        iv.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        iv.setImageResource(iconRes);
        iv.setColorFilter(primary ? onAccent() : accentBright(), PorterDuff.Mode.SRC_IN);
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(primary ? accent() : blend(accent(), panel(), 0.26f));
        gd.setStroke(1, primary ? blend(accent(), 0xFFFFFFFF, 0.22f) : hairline());
        iv.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.22f)));
        int ip = (int) dp(12f);
        iv.setPadding(ip, ip, ip, ip);
        col.addView(iv);

        TextView t = uiText(label, dp(10.5f));
        t.setTextColor(primary ? accentBright() : quietText());
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setTypeface(uiFace("sans-serif-medium", true));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = (int) dp(6f);
        t.setLayoutParams(tp);
        col.addView(t);

        col.setClickable(true);
        col.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        return col;
    }

    private GradientDrawable rounded(int color, float radius) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(color);
        gd.setCornerRadius(radius);
        return gd;
    }

    /** Menu and drawer taps only: the controller keys stay silent.

        v8.0 adds the optional tactile press: a fast 0.96 scale + shadow bump
        on every menu surface, never on the gamepad itself. */
    private void attachClickSounds(View v) {
        final boolean clicky = v instanceof Button || v instanceof android.widget.ImageButton;
        /* v8.0: navigation rows and cards are menu buttons too, so they get the
           same soft tick. Sliders and text fields stay silent. */
        final boolean silent = v instanceof SeekBar || v instanceof android.widget.EditText;
        if (!silent && (clicky || v.isClickable())) {
            v.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View view, android.view.MotionEvent e) {
                    int a = e.getActionMasked();
                    if (a == android.view.MotionEvent.ACTION_DOWN) {
                        if (view.isEnabled()) {
                            feedbackHandler.post(new Runnable() {
                                @Override public void run() { playUi(SND_CLICK); }
                            });
                        }
                        if (tactileUi && view.isEnabled()) {
                            view.animate().cancel();
                            view.animate().scaleX(0.962f).scaleY(0.962f)
                                    .alpha(0.92f).setDuration(70).start();
                        }
                    } else if (a == android.view.MotionEvent.ACTION_UP
                            || a == android.view.MotionEvent.ACTION_CANCEL) {
                        if (tactileUi) {
                            view.animate().cancel();
                            view.animate().scaleX(1f).scaleY(1f).alpha(1f)
                                    .setDuration(150)
                                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f))
                                    .start();
                        }
                    }
                    return false;
                }
            });
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) attachClickSounds(g.getChildAt(i));
        }
    }

    /** Green or red pulse around the whole screen on connect / disconnect. */
    private void flashEdge(int color) {
        if (root == null || !edgeGlowOn) return;
        if (edgeGlow != null) {
            try { root.removeView(edgeGlow); } catch (Throwable ignored) { }
            edgeGlow = null;
        }
        final View edge = new View(this);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(0x00000000);
        gd.setCornerRadius(dp(24f));
        gd.setStroke((int) dp(5f), color);
        edge.setBackground(gd);
        edge.setAlpha(0f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        int m = (int) dp(5f);
        lp.setMargins(m, m, m, m);
        edgeGlow = edge;
        root.addView(edge, lp);
        edge.animate().alpha(1f).setDuration(140).withEndAction(new Runnable() {
            @Override public void run() {
                edge.animate().alpha(0.10f).setDuration(340).withEndAction(new Runnable() {
                    @Override public void run() {
                        edge.animate().alpha(0.85f).setDuration(220).withEndAction(new Runnable() {
                            @Override public void run() {
                                edge.animate().alpha(0f).setDuration(560).withEndAction(new Runnable() {
                                    @Override public void run() {
                                        try { root.removeView(edge); } catch (Throwable ignored) { }
                                        if (edgeGlow == edge) edgeGlow = null;
                                    }
                                }).start();
                            }
                        }).start();
                    }
                }).start();
            }
        }).start();
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) dp(16f);
        c.setPadding(pad, pad, pad, pad);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(surfaceColor());
        gd.setCornerRadius(dp(22f));
        gd.setStroke(1, hairline());
        c.setBackground(gd);
        c.setElevation(dp(2f));
        c.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    private TextView uiText(String s, float px) {
        TextView t = new TextView(this);
        t.setText(tr(s));
        t.setTextColor(textColor());
        t.setTypeface(uiFace("sans-serif", false));
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, px / dm.density);
        t.setIncludeFontPadding(false);
        return t;
    }

    private Button uiButton(String s, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(tr(s));
        b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dp(14.5f));
        b.setTextColor(onAccent());
        b.setAllCaps(false);
        b.setTypeface(uiFace("sans-serif-medium", false));
        b.setMinHeight((int) dp(46f));
        b.setMinimumHeight((int) dp(46f));
        b.setPadding((int) dp(22f), 0, (int) dp(22f), 0);
        b.setLetterSpacing(Strings.arabic ? 0f : 0.01f);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { accentBright(), accent() });
        gd.setCornerRadius(dp(23f));
        gd.setStroke(1, blend(accent(), 0xFFFFFFFF, 0.18f));
        b.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.42f)));
        b.setElevation(dp(2f));
        b.setOnClickListener(click);
        return b;
    }

    /** Quieter outlined action for destructive / secondary operations. */
    private Button uiOutlineAction(String s, View.OnClickListener click) {
        Button b = uiButton(s, click);
        b.setTextColor(textColor());
        b.setTypeface(uiFace("sans-serif-medium", false));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(lightSurface(panel()) ? blend(panel(), 0xFFFFFFFF, 0.55f)
                : blend(panel(), 0xFFFFFFFF, 0.06f));
        gd.setCornerRadius(dp(23f));
        gd.setStroke(1, blend(accent(), panel(), 0.55f));
        b.setBackground(ripple(gd, blend(textColor(), 0xFFFFFFFF, 0.14f)));
        return b;
    }

    private Button uiDangerAction(String s, View.OnClickListener click) {
        Button b = uiOutlineAction(s, click);
        b.setTextColor(0xFFFF8A80);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(lightSurface(panel()) ? 0x1AFF7B72 : 0x14FF7B72);
        gd.setCornerRadius(dp(23f));
        gd.setStroke(1, 0x80FF7B72);
        b.setBackground(ripple(gd, 0x30FF7B72));
        return b;
    }

    private View uiDangerFull(String s, View.OnClickListener click) {
        return actionWrap(uiDangerAction(s, click));
    }

    /** Full-width action button with consistent spacing inside a card. */
    /** A pill that keeps a comfortable width on a wide landscape screen.
        Spacer views take the spare room, so the label is never stretched. */
    private View actionWrap(Button b) {
        b.setMinWidth((int) dp(206f));
        b.setMinimumWidth((int) dp(206f));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(b, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = (int) dp(9f);
        wrap.setLayoutParams(wlp);
        wrap.addView(row);
        return wrap;
    }

    private View uiAction(String s, View.OnClickListener click) {
        return actionWrap(uiButton(s, click));
    }

    private View uiOutlineFull(String s, View.OnClickListener click) {
        return actionWrap(uiOutlineAction(s, click));
    }

    private LinearLayout uiRow(String label, View control) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight((int) dp(58f));
        r.setPadding((int) dp(4f), (int) dp(4f), (int) dp(2f), (int) dp(4f));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r.setLayoutParams(rp);

        TextView t = uiLabel(label);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd((int) dp(12f));
        t.setLayoutParams(lp);
        r.addView(t);

        if (control instanceof Button) {
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    (int) dp(112f), ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.setMarginStart((int) dp(6f));
            control.setLayoutParams(cp);
            if (control instanceof TextView) {
                ((TextView) control).setSingleLine(true);
                ((TextView) control).setEllipsize(android.text.TextUtils.TruncateAt.END);
                ((TextView) control).setPadding((int) dp(10f), 0, (int) dp(10f), 0);
            }
        } else if (control instanceof SeekBar) {
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.35f);
            control.setLayoutParams(cp);
        } else {
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            control.setLayoutParams(cp);
        }
        r.addView(control);
        return r;
    }

    private void addCycle(LinearLayout parent, String label, String value, final Runnable next) {
        Button b = uiButton(value, new View.OnClickListener() {
            @Override public void onClick(View v) {
                next.run();
                saveConfig();
                showPanel(SCREEN_SETTINGS);
            }
        });
        parent.addView(uiRow(label, b));
    }

    private interface ChoiceState {
        int get();
        void set(int value);
    }

    /** Choice row as a real radio list: a ring, a dot, and a tap target. */
    private void addChoice(LinearLayout parent, String label, final String[] names,
                           final ChoiceState state, final Runnable after) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, (int) dp(5f), 0, (int) dp(3f));
        TextView lab = uiLabel(label);
        wrap.addView(lab);

        final View[] rings = new View[names.length];
        final View[] dots = new View[names.length];
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight((int) dp(44f));
            row.setPadding((int) dp(2f), (int) dp(4f), (int) dp(2f), (int) dp(4f));

            FrameLayout radio = new FrameLayout(this);
            int rs = (int) dp(22f);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(rs, rs);
            rp.setMarginEnd((int) dp(12f));
            radio.setLayoutParams(rp);
            View ring = new View(this);
            ring.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            GradientDrawable rg = new GradientDrawable();
            rg.setShape(GradientDrawable.OVAL);
            rg.setColor(0x00000000);
            rg.setStroke((int) dp(1.6f), blend(textColor(), bg(), 0.45f));
            ring.setBackground(rg);
            radio.addView(ring);
            View dot = new View(this);
            int ds = (int) dp(10f);
            FrameLayout.LayoutParams dp2 = new FrameLayout.LayoutParams(ds, ds, Gravity.CENTER);
            dot.setLayoutParams(dp2);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(accent());
            dot.setBackground(dg);
            radio.addView(dot);
            rings[i] = ring;
            dots[i] = dot;
            row.addView(radio);

            TextView t = uiText(names[i], dp(14.5f));
            t.setTextColor(blend(textColor(), bg(), 0.10f));
            row.addView(t);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (state.get() == idx) return;
                    state.set(idx);
                    paintChoice(rings, dots, state.get());
                    if (after != null) after.run();
                    saveConfig();
                }
            });
            wrap.addView(row);
        }
        paintChoice(rings, dots, state.get());
        parent.addView(wrap);
    }

    private void paintChoice(View[] rings, View[] dots, int selected) {
        for (int i = 0; i < rings.length; i++) {
            boolean on = i == selected;
            Drawable bg = rings[i].getBackground();
            if (bg instanceof GradientDrawable) {
                GradientDrawable g = (GradientDrawable) bg;
                g.setStroke((int) dp(on ? 2.2f : 1.6f),
                        on ? accent() : blend(textColor(), bg(), 0.45f));
                g.setColor(on ? blend(accent(), panel(), 0.18f) : 0x00000000);
            }
            dots[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
    }

    private interface RangeCallback { void onValue(int value); }

    /** iOS-style slider row: label + live value on top, range bar underneath.
        Unlike addCycle this never rebuilds the panel, so the scroll position
        stays exactly where the finger left it. */
    private void addRange(LinearLayout parent, String label, int value, int min, int max,
                          int step, String suffix, final RangeCallback cb) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding((int) dp(2f), (int) dp(6f), (int) dp(2f), (int) dp(2f));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrap.setLayoutParams(wp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView lab = uiLabel(label);
        lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labp.setMarginEnd((int) dp(12f));
        lab.setLayoutParams(labp);
        top.addView(lab);
        final TextView val = uiText(value + suffix, dp(13.5f));
        val.setTextColor(switchOn());
        val.setTypeface(uiFace("sans-serif-medium", false));
        top.addView(val);
        wrap.addView(top);

        final SeekBar sb = new SeekBar(this);
        sb.setContentDescription(label);
        sb.setMax((max - min) / step);
        sb.setProgress((snapStep(value, min, step) - min) / step);
        styleSeek(sb);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.topMargin = (int) dp(2f);
        sb.setLayoutParams(sp);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                int v = min + progress * step;
                val.setText(v + suffix);
                cb.onValue(v);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { saveConfig(); }
        });
        wrap.addView(sb);
        parent.addView(wrap);
    }

    private void attachPanel(LinearLayout c) {
        attachClickSounds(c);
        /* Side drawer: no sheet grabber, just the scrollable card. The rounded
            right edge and shadow live on panelHost itself. */
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setHorizontalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        sv.setPadding(0, 0, 0, (int) dp(8f));
        if (isFullPanel(screen)) {
            /* A landscape phone is ~800dp wide. A settings column that wide
                looks stretched, so the content keeps a readable width and is
                centred instead of touching both edges. */
            FrameLayout centre = new FrameLayout(this);
            /* Full-screen page: keep the column phone-width and centred, so a
               landscape screen does not stretch every row from edge to edge. */
            int maxW = Math.min(getResources().getDisplayMetrics().widthPixels,
                    (int) dp(620f));
            centre.addView(c, new FrameLayout.LayoutParams(maxW,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            sv.addView(centre, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            sv.addView(c);
        }
        panelHost.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private View findPanelScroll() {
        return findScrollIn(panelHost);
    }

    /** Settings keep a fixed header, so the scroll view sits one level down. */
    private View findScrollIn(View v) {
        if (v instanceof ScrollView) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = findScrollIn(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    /* Hand-drawn switch. The platform Switch is tinted differently on every
       Android version and painted as an empty gap on some ROMs, so this one
       draws its own track and thumb and always shows up. */
    private class UiSwitch extends android.widget.CompoundButton {
        private float anim;
        private android.animation.ValueAnimator va;

        UiSwitch(boolean on) {
            super(MainActivity.this);
            setClickable(true);
            setFocusable(true);
            super.setChecked(on);
            anim = on ? 1f : 0f;
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = (int) dp(56f);
            int h = (int) dp(36f);
            setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
        }

        @Override public void setChecked(boolean checked) {
            boolean was = isChecked();
            super.setChecked(checked);
            if (was != checked) slideTo(checked ? 1f : 0f);
        }

        private void slideTo(float target) {
            if (va != null) va.cancel();
            va = android.animation.ValueAnimator.ofFloat(anim, target);
            va.setDuration(animationsEnabled ? 150 : 0);
            va.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(android.animation.ValueAnimator a) {
                    anim = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            va.start();
        }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            float w = getWidth();
            float h = getHeight();
            float th = Math.min(h - dp(4f), dp(30f));
            float tw = Math.min(w - dp(2f), dp(52f));
            float left = (w - tw) / 2f;
            float top = (h - th) / 2f;
            float r = th / 2f;
            boolean on = isChecked();
            android.graphics.Paint p = new android.graphics.Paint(
                    android.graphics.Paint.ANTI_ALIAS_FLAG);
            p.setColor(on ? accent() : blend(panel(), 0xFFFFFFFF, 0.20f));
            cv.drawRoundRect(left, top, left + tw, top + th, r, r, p);
            p.setColor(on ? onAccent() : 0xFFFFFFFF);
            float cx = left + r + (tw - th) * anim;
            cv.drawCircle(cx, h / 2f, r - dp(2.5f), p);
        }
    }

    private void addToggle(LinearLayout parent, String label, boolean on,
                           final android.widget.CompoundButton.OnCheckedChangeListener change) {
        UiSwitch s = new UiSwitch(on);
        s.setContentDescription(label);
        s.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                change.onCheckedChanged(b, v);
                saveConfig();
            }
        });
        parent.addView(uiRow(label, s));
    }

    private void styleSeek(SeekBar s) {
        s.setProgressTintList(ColorStateList.valueOf(switchOn()));
        s.setProgressBackgroundTintList(ColorStateList.valueOf(blend(panel(), 0xFFFFFFFF, 0x18)));
        s.setThumbTintList(ColorStateList.valueOf(
                lightSurface(panel()) ? 0xFF2C3038 : 0xFFFFFFFF));
    }

    /** Settings / colour / profiles are full-screen pages; only the main menu
        is the left side drawer. */
    private boolean isFullPanel(int which) { return which != SCREEN_MENU; }

    private void stylePanelHost(boolean full) {
        if (panelHost == null) return;
        float r = full ? 0f : uiMm() * 0.030f;
        GradientDrawable pd = new GradientDrawable(GradientDrawable.Orientation.TR_BL,
                new int[] { blend(panel(), 0xFFFFFFFF, 0.06f), blend(panel(), 0xFF000000, 0.28f) });
        if (full) pd.setCornerRadius(0f);
        else if (isRtl()) pd.setCornerRadii(new float[] { r, r, 0f, 0f, 0f, 0f, r, r });
        else pd.setCornerRadii(new float[] { 0f, 0f, r, r, r, r, 0f, 0f });
        pd.setStroke(1, blend(accent(), 0xFFFFFFFF, full ? 0.08f : 0.14f));
        panelHost.setBackground(pd);
    }

    /** Restyle the floating edit toolbar after a theme change. */
    private void styleEditBar() {
        if (editBar == null) return;
        float mm = uiMm();
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] { blend(panel(), 0xFFFFFFFF, 0.07f), blend(panel(), 0xFF000000, 0.22f) });
        gd.setCornerRadius(mm * 0.020f);
        gd.setStroke(2, accent());
        editBar.setBackground(gd);
        editBar.setElevation(mm * 0.012f);
        if (editHint != null) editHint.setTextColor(accentBright());
    }

    private void buildUi() {
        initSounds();
        root = new FrameLayout(this);
        root.setBackgroundColor(bg());
        root.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = new FrameLayout(this);
        panelView = new PanelView(this);
        overlay.addView(panelView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(overlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        panelView.setClickable(true);
        overlay.setVisibility(View.GONE);

        /* Native edit toolbar: it sits above the pad, consumes its own touches
           and never lets a button behind it react. */
        editBar = new LinearLayout(this);
        editBar.setOrientation(LinearLayout.HORIZONTAL);
        editBar.setGravity(Gravity.CENTER_VERTICAL);
        editBar.setClickable(true);
        float mm = uiMm();
        int ePad = (int) (mm * 0.010f);
        editBar.setPadding(ePad, ePad / 2, ePad, ePad / 2);
        styleEditBar();

        editHint = uiText("TAP A CONTROL", dp(13f));
        editHint.setTextColor(accent());
        editHint.setSingleLine(true);
        editHint.setMinWidth((int) (mm * 0.175f));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.rightMargin = ePad;
        editHint.setLayoutParams(hp);
        editBar.addView(editHint);

        /* SIZE - / SIZE + are the per-control resize; they act on the control
           selected by tapping it, and every tap is stored as ps<N> in prefs. */
        String[] labels = { "SIZE -", "SIZE +", "RESET", "DONE" };
        View.OnClickListener[] actions = {
            new View.OnClickListener() {
                @Override public void onClick(View v) { adjustSelectedSize(-0.05f); }
            },
            new View.OnClickListener() {
                @Override public void onClick(View v) { adjustSelectedSize(0.05f); }
            },
            new View.OnClickListener() {
                @Override public void onClick(View v) { resetSelectedControl(); }
            },
            new View.OnClickListener() {
                @Override public void onClick(View v) { exitLayoutEdit(false); }
            }
        };
        /* SIZE buttons stay narrow; RESET / DONE carry the width. */
        float[] weights = { 0.85f, 0.85f, 1.15f, 1.15f };
        for (int i = 0; i < labels.length; i++) {
            Button b = i == labels.length - 1 ? uiButton(labels[i], actions[i])
                    : uiOutlineAction(labels[i], actions[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, weights[i]);
            if (i > 0) lp.setMarginStart(ePad / 2);
            b.setLayoutParams(lp);
            editBar.addView(b);
        }
        FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        ep.topMargin = (int) (mm * 0.008f);
        ep.leftMargin = (int) (mm * 0.030f);
        ep.rightMargin = (int) (mm * 0.030f);
        root.addView(editBar, ep);
        editBar.setVisibility(View.GONE);

        /* System bars only. The camera cutout handling was intentionally
           removed in v2.9 - the pad uses the full display width again. */
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                if (Build.VERSION.SDK_INT >= 30) {
                    /* Cutout on: the deck owns the whole screen, behind the
                       camera. Cutout off: keep the safe area clear. */
                    android.graphics.Insets cut = insets.getInsets(cutoutOn
                            ? WindowInsets.Type.systemBars()
                            : (WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()));
                    root.setPadding(cut.left, cut.top, cut.right, cut.bottom);
                } else {
                    int left = insets.getSystemWindowInsetLeft();
                    int top = insets.getSystemWindowInsetTop();
                    int right = insets.getSystemWindowInsetRight();
                    int bottom = insets.getSystemWindowInsetBottom();
                    android.view.DisplayCutout cut = insets.getDisplayCutout();
                    if (cut != null) {
                        left = Math.max(left, cut.getSafeInsetLeft());
                        top = Math.max(top, cut.getSafeInsetTop());
                        right = Math.max(right, cut.getSafeInsetRight());
                        bottom = Math.max(bottom, cut.getSafeInsetBottom());
                    }
                    root.setPadding(left, top, right, bottom);
                }
                return insets;
            }
        });
    }

    /** Back never exits by accident while a finger is on the pad:
        editor -> close editor, panel -> game, game -> menu, menu again -> exit. */
    @Override public void onBackPressed() {
        if (focusMode) {
            Toast.makeText(this, tr("Focus mode: hold MENU for 3 seconds to leave"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (view != null && view.isEditing()) {
            exitLayoutEdit(false);
            return;
        }
        if (overlay != null && overlay.getVisibility() == View.VISIBLE) {
            if (screen == SCREEN_MENU && backArmed) {
                super.onBackPressed();
                return;
            }
            backArmed = false;
            if (panelView != null && panelView.handleBack()) {
                return;
            }
            hidePanels();
            return;
        }
        if (backArmed) {
            super.onBackPressed();
            return;
        }
        showPanel(SCREEN_MENU);
        backArmed = true;
        handler.postDelayed(new Runnable() {
            @Override public void run() { backArmed = false; }
        }, 2500);
    }

    private boolean isRtl() {
        /* The language is the source of truth: a panel can be built before the
           overlay has resolved its layout direction on the first frame. */
        if (Strings.arabic) return true;
        return overlay != null
                && overlay.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    private float drawerOffscreenX() {
        float w = drawerW > 0 ? drawerW : uiMm() * 0.72f;
        boolean rtl = overlay != null
                && overlay.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        return rtl ? w : -w;
    }

    private float fullOffscreenY() {
        float h = panelHost != null && panelHost.getHeight() > 0 ? panelHost.getHeight() : 0f;
        if (h <= 0f) h = root != null && root.getHeight() > 0 ? root.getHeight() : uiMm() * 1.4f;
        return h;
    }

    private void showPanel(int which) {
        releaseAll();
        if (panelView == null) return;
        panelClosing = false;
        if (which == SCREEN_PAD) {
            panelView.closeAll();
            return;
        }
        overlay.setVisibility(View.VISIBLE);
        overlay.setAlpha(1f);
        if (which == SCREEN_MENU) {
            panelView.openMenu();
        } else if (which == SCREEN_SETTINGS) {
            panelView.openSettings(settingsPage);
        } else if (which == SCREEN_COLOR) {
            panelView.openSettings(1);
        } else if (which == SCREEN_PROFILES) {
            panelView.openSettings(3);
        } else {
            panelView.openSettings(3);
        }
        if (view != null) view.invalidate();
    }

    private void hidePanels() { hidePanels(true); }

    private void finishHidePanels() {
        panelClosing = false;
        if (panelView != null) panelView.closeAll();
        overlay.setVisibility(View.GONE);
        overlay.setAlpha(1f);
        screen = SCREEN_PAD;
        if (view != null) view.invalidate();
    }

    private void hidePanels(boolean animated) {
        releaseAll();
        saveConfig();
        if (overlay.getVisibility() != View.VISIBLE) {
            if (panelView != null) panelView.closeAll();
            screen = SCREEN_PAD;
            if (view != null) view.invalidate();
            return;
        }
        finishHidePanels();
    }

    /** Leave the menu immediately and open the size/placement editor. */
    private void enterLayoutEdit() {
        hidePanels(false);
        if (editBar != null) editBar.setVisibility(View.VISIBLE);
        view.beginLayoutEdit();
        refreshEditHint();
    }

    /** Short name shown in the edit toolbar for the selected control. */
    private String controlLabel(int control) {
        switch (control) {
            case C_LSTICK: return "LEFT STICK";
            case C_RSTICK: return "RIGHT STICK";
            case C_L3: return "L3";
            case C_R3: return "R3";
            case C_UP: return "D-PAD UP";
            case C_RIGHT: return "D-PAD RIGHT";
            case C_DOWN: return "D-PAD DOWN";
            case C_LEFT: return "D-PAD LEFT";
            case C_A: return "A";
            case C_B: return "B";
            case C_X: return "X";
            case C_Y: return "Y";
            case C_L: return "L";
            case C_R: return "R";
            case C_ZL: return "ZL";
            case C_ZR: return "ZR";
            case C_PLUS: return "+";
            case C_MINUS: return "-";
            case C_HOME: return "HOME";
            case C_CAPTURE: return "CAPTURE";
            default: return "CONTROL";
        }
    }

    /** Toolbar readout: what is selected and how big it currently is. */
    private void refreshEditHint() {
        if (editHint == null) return;
        int sel = view == null ? -1 : view.getSelected();
        if (sel < 1 || sel > C_CAPTURE) {
            editHint.setText(tr("TAP A CONTROL"));
            return;
        }
        editHint.setText(tr(controlLabel(sel)) + "  "
                + Math.round(view.getScale(sel) * 100f) + "%");
    }

    /** toMenu = true keeps the editor available from the menu; false jumps
        straight back to the pad ("all done"). */
    private void exitLayoutEdit(boolean toMenu) {
        saveConfig();
        if (view != null) view.endLayoutEdit();
        if (editBar != null) editBar.setVisibility(View.GONE);
        if (toMenu) {
            showPanel(SCREEN_MENU);
        } else {
            releaseAll();
            screen = SCREEN_PAD;
            if (view != null) view.invalidate();
        }
    }

    private void adjustSelectedSize(float delta) {
        int sel = view == null ? -1 : view.getSelected();
        if (sel < 1 || sel > C_CAPTURE) {
            if (editHint != null) editHint.setText(tr("TAP A CONTROL FIRST"));
            return;
        }
        /* Step in 5% and stop at 60%/160%: below that a button is unhittable,
           above it the clusters overlap. */
        customScale[sel] = Math.max(0.6f, Math.min(1.6f,
                Math.round((customScale[sel] + delta) * 100f) / 100f));
        view.recompute();
        view.markStaticDirty();
        view.invalidate();
        saveConfig();
        refreshEditHint();
    }

    private void resetSelectedControl() {
        int sel = view == null ? -1 : view.getSelected();
        if (sel < 1 || sel > C_CAPTURE) {
            if (editHint != null) editHint.setText(tr("TAP A CONTROL FIRST"));
            return;
        }
        customPos[sel][0] = Float.NaN;
        customPos[sel][1] = Float.NaN;
        customScale[sel] = 1f;
        view.recompute();
        view.markStaticDirty();
        view.invalidate();
        saveConfig();
        refreshEditHint();
    }

    private LinearLayout uiCard(String title, String subtitle, boolean primary, Runnable click) {
        return uiCard(0, title, subtitle, primary, click);
    }

    private LinearLayout uiCard(int iconRes, String title, String subtitle,
                               boolean primary, final Runnable click) {
        float mm = uiMm();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        int pad = (int) dp(14f);
        card.setPadding(pad, pad, pad, pad);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                primary ? new int[] { blend(accent(), 0xFFFFFFFF, 0.16f), accent() }
                        : new int[] { surfaceColor(), blend(panel(), 0xFFFFFFFF, 0.03f) });
        gd.setCornerRadius(dp(20f));
        gd.setStroke(1, primary ? blend(accent(), 0xFF000000, 0.18f) : hairline());
        card.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.30f)));
        card.setElevation(dp(2f));
        card.setClickable(true);
        card.setMinimumHeight((int) dp(84f));

        if (iconRes != 0) {
            ImageView icon = new ImageView(this);
            int size = (int) dp(42f);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(size, size);
            ip.rightMargin = (int) dp(12f);
            icon.setLayoutParams(ip);
            icon.setImageResource(iconRes);
            icon.setColorFilter(primary ? onAccent() : accent(), PorterDuff.Mode.SRC_IN);
            GradientDrawable ib = new GradientDrawable();
            ib.setColor(primary ? blend(accent(), 0xFFFFFFFF, 0.18f)
                    : blend(accent(), panel(), 0.22f));
            ib.setCornerRadius(size * 0.30f);
            icon.setBackground(ib);
            int ipad = (int) (size * 0.22f);
            icon.setPadding(ipad, ipad, ipad, ipad);
            card.addView(icon);
        }

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView t = uiText(title, dp(15f));
        t.setTypeface(uiFace("sans-serif-medium", false));
        t.setTextColor(primary ? onAccent() : textColor());
        t.setMaxLines(1);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(t);
        if (subtitle != null && subtitle.length() > 0) {
            TextView s = uiText(subtitle, dp(11.5f));
            s.setTextColor(primary ? blend(onAccent(), accent(), 0.22f) : quietText());
            s.setMaxLines(2);
            s.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.topMargin = (int) dp(3f);
            s.setLayoutParams(sp);
            texts.addView(s);
        }
        card.addView(texts);

        if (animationsEnabled) {
            card.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, MotionEvent event) {
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        v.animate().scaleX(0.975f).scaleY(0.975f)
                                .setDuration(90).start();
                    } else if (action == MotionEvent.ACTION_UP
                            || action == MotionEvent.ACTION_CANCEL) {
                        v.animate().scaleX(1f).scaleY(1f)
                                .setDuration(140).start();
                    }
                    return false;
                }
            });
        }
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        entranceViews.add(card);
        return card;
    }

    private void animateEntrance() {
        if (!animationsEnabled) {
            for (View v : entranceViews) {
                v.setAlpha(1f);
                v.setTranslationY(0f);
            }
            entranceViews.clear();
            return;
        }
        int i = 0;
        for (View v : entranceViews) {
            v.setAlpha(0f);
            v.setTranslationY(uiMm() * 0.030f);
            v.setScaleX(0.97f);
            v.setScaleY(0.97f);
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setDuration(300)
                    .setStartDelay(i * 55L)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator())
                    .start();
            i++;
        }
        entranceViews.clear();
    }

    private LinearLayout uiCardRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private void addCard(LinearLayout row, View card, int index) {
        addCard(row, card, index, 1f);
    }

    private void addCard(LinearLayout row, View card, int index, float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        if (index > 0) lp.leftMargin = (int) (uiMm() * 0.010f);
        card.setLayoutParams(lp);
        row.addView(card);
    }

    private void buildMenuPanel() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) dp(16f);
        c.setPadding(pad, (int) dp(12f), pad, (int) dp(18f));

        /* Top bar: a short accent mark, the word MENU, and a close button.
           The old logo square and the PLAY button are gone: a tap on the game
           area already closes this drawer. */
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView menuLabel = uiText("MENU", dp(20f));
        menuLabel.setTextColor(textColor());
        menuLabel.setTypeface(uiFace("sans-serif-black", true));
        menuLabel.setLetterSpacing(Strings.arabic ? 0f : 0.01f);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = (int) dp(9f);
        menuLabel.setLayoutParams(mlp);
        top.addView(menuLabel);
        top.addView(iconButton(R.drawable.ic_close, "Close menu", new Runnable() {
            @Override public void run() { hidePanels(); }
        }));
        c.addView(top);

        /* Status card: state first, then the honest counters. */
        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sc = new GradientDrawable();
        sc.setColor(lightSurface(panel()) ? blend(panel(), 0xFFFFFFFF, 0.70f)
                : blend(panel(), 0xFFFFFFFF, 0.05f));
        sc.setCornerRadius(dp(16f));
        sc.setStroke(1, hairline());
        statusCard.setBackground(sc);
        statusCard.setPadding((int) dp(12f), (int) dp(10f), (int) dp(12f), (int) dp(10f));
        LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scp.topMargin = (int) dp(12f);
        statusCard.setLayoutParams(scp);

        statusPill = uiText("\u25CB  " + Strings.tStatus(status), dp(13.5f));
        statusPill.setTextColor(statusReadyColor());
        statusPill.setSingleLine(true);
        statusPill.setEllipsize(android.text.TextUtils.TruncateAt.END);
        statusPill.setTypeface(uiFace("sans-serif-medium", false));
        statusCard.addView(statusPill);

        menuStatsText = uiText("", dp(11.5f));
        menuStatsText.setTextColor(quietText());
        menuStatsText.setTypeface(uiFace("monospace", false));
        menuStatsText.setLineSpacing(dp(3f), 1f);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stp.topMargin = (int) dp(6f);
        menuStatsText.setLayoutParams(stp);
        statusCard.addView(menuStatsText);
        c.addView(statusCard);

        /* One filled action. Pairing is the reason for this menu, so it is the
           only button that looks like a button here. */
        c.addView(uiAction(host != null ? "CONNECTED" : "PAIR A PC",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (host != null) showPanel(SCREEN_LINK);
                else startPairingMode();
            }
        }));

        section(c, "Pad");
        LinearLayout quick = group();
        quick.addView(navRow("Theme", THEME_NAMES[themeIndex], new Runnable() {
            @Override public void run() {
                settingsPage = 1;
                scrollToTopOnce = true;
                showPanel(SCREEN_SETTINGS);
            }
        }));
        divider(quick);
        quick.addView(navRow("Layout profiles", activeProfile, new Runnable() {
            @Override public void run() { showPanel(SCREEN_PROFILES); }
        }));
        divider(quick);
        quick.addView(navRow("Move controls", "Drag to place", new Runnable() {
            @Override public void run() { enterLayoutEdit(); }
        }));
        divider(quick);
        quick.addView(navRow("3D buttons (experimental)", tr(buttons3d ? "On" : "Off"),
                new Runnable() {
            @Override public void run() {
                buttons3d = !buttons3d;
                saveConfig();
                if (view != null) {
                    view.markStaticDirty();
                    view.invalidate();
                }
                buzz();
                showPanel(SCREEN_MENU);
            }
        }));
        addRow(c, quick, 8f);

        section(c, "Connection");
        LinearLayout conn = group();
        conn.addView(navRow("Link to phone",
                host != null ? safeName(host) : tr("Not linked"), new Runnable() {
            @Override public void run() { showPanel(SCREEN_LINK); }
        }));
        divider(conn);
        conn.addView(navRow("Saved devices", deviceSummary(), new Runnable() {
            @Override public void run() { showPanel(SCREEN_DEVICES); }
        }));
        divider(conn);
        conn.addView(navRow("Rename controller", padName, new Runnable() {
            @Override public void run() { renameDialog(); }
        }));
        addRow(c, conn, 8f);

        section(c, "App");
        LinearLayout app = group();
        app.addView(navRow("Settings", tr("All settings"), new Runnable() {
            @Override public void run() {
                settingsPage = 0;
                showPanel(SCREEN_SETTINGS);
            }
        }));
        divider(app);
        app.addView(navRow("About Controlatron", "v9.23", new Runnable() {
            @Override public void run() { showPanel(SCREEN_ABOUT); }
        }));
        addRow(c, app, 10f);

        c.addView(uiOutlineFull("RELEASE ALL INPUTS", new View.OnClickListener() {
            @Override public void onClick(View v) { releaseAll(); }
        }));
        if (!focusMode) c.addView(uiOutlineFull("EXIT APP", new View.OnClickListener() {
            @Override public void onClick(View v) {
                saveConfig();
                finishAffinity();
            }
        }));
        addGap(c, 10f);
        TextView foot = uiText("500 Hz  \u2022  "
                + tr(NativeCore.AVAILABLE ? "Rust core active" : "Java fallback")
                + "  \u2022  " + tr(hapticsOn ? "haptics on" : "haptics off"), dp(11.5f));
        foot.setTextColor(blend(textColor(), bg(), 0.48f));
        foot.setGravity(Gravity.CENTER);
        c.addView(foot);
        attachPanel(c);
        refreshMenuText();
    }

    private void refreshMenuText() {
        String shownStatus = Strings.tStatus(status);
        if (menuStatusText != null && !shownStatus.contentEquals(menuStatusText.getText()))
            menuStatusText.setText(shownStatus);
        if (statusPill != null) {
            String low = status.toLowerCase(Locale.US);
            boolean linked = host != null;
            boolean ready = !linked && (low.contains("connect") || low.contains("ready")
                    || low.contains("pair") || low.contains("discover"));
            int tone = linked ? statusConnectedColor() : statusReadyColor();
            String dot = linked ? "●" : ready ? "◐" : "○";
            String pill = dot + "  " + shownStatus;
            if (!pill.contentEquals(statusPill.getText())) statusPill.setText(pill);
            statusPill.setTextColor(tone);
            Drawable bgDrawable = statusPill.getBackground();
            if (bgDrawable instanceof GradientDrawable) {
                ((GradientDrawable) bgDrawable).setStroke(1, blend(tone, 0xFF000000, 0x40));
            }
        }
        if (menuStatsText != null) {
            long secs = host != null && connectedAt > 0
                    ? (System.currentTimeMillis() - connectedAt) / 1000 : 0;
            String stats = tr("sent") + " " + reportsSent + "  " + tr("fail") + " "
                    + reportsFailed + "  " + tr("retry") + " " + reportsRetried
                    + "\n" + tr("duration") + " " + (secs / 60) + tr("min") + " "
                    + (secs % 60) + tr("sec") + "   " + tr("peak") + " "
                    + (peakNs / 1_000_000L) + " ms";
            if (!stats.contentEquals(menuStatsText.getText())) menuStatsText.setText(stats);
        }
    }

    /* ---- optional photo behind the pad ---------------------------------- */

    private boolean hasBgImage() {
        return bgImagePath.length() > 0 && new File(bgImagePath).isFile();
    }

    /** Decode the saved photo at screen size. Never keep a full gallery image
        in memory: 24 MP pictures would cost tens of megabytes. */
    private void loadBackgroundImage() {
        if (bgBitmap != null) {
            try { bgBitmap.recycle(); } catch (Throwable ignored) { }
            bgBitmap = null;
        }
        if (!hasBgImage()) return;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(bgImagePath, bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 1920 || bounds.outHeight / sample > 1920) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            bgBitmap = BitmapFactory.decodeFile(bgImagePath, opts);
        } catch (Throwable ignored) {
            bgBitmap = null;
        }
    }

    private void pickBackgroundImage() {
        Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
        /* Ask the picker for every still format Android can decode, not just
           JPEG: PNG, WebP, HEIC/HEIF, BMP and GIF all work. */
        pick.setType("*/*");
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[] {
                "image/jpeg", "image/png", "image/webp", "image/heic", "image/heif",
                "image/bmp", "image/gif", "image/*" });
        try {
            startActivityForResult(Intent.createChooser(pick, tr("Choose a background")),
                    REQUEST_BG_IMAGE);
        } catch (Throwable t) {
            Toast.makeText(this, tr("This phone has no picture picker"), Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQUEST_BG_IMAGE || res != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        try {
            android.content.ContentResolver cr = getContentResolver();
            android.graphics.BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            java.io.InputStream probe = cr.openInputStream(data.getData());
            BitmapFactory.decodeStream(probe, null, bounds);
            if (probe != null) probe.close();
            int sample = 1;
            while (bounds.outWidth / sample > 1920 || bounds.outHeight / sample > 1920) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, sample);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            java.io.InputStream in = cr.openInputStream(data.getData());
            Bitmap bmp = BitmapFactory.decodeStream(in, null, opts);
            if (in != null) in.close();
            if (bmp == null) {
                Toast.makeText(this, tr("Could not read that picture"), Toast.LENGTH_SHORT).show();
                return;
            }
            File pending = new File(getFilesDir(), "pad-background-pending.jpg");
            FileOutputStream fos = new FileOutputStream(pending);
            bmp.compress(Bitmap.CompressFormat.JPEG, 92, fos);
            fos.close();
            bmp.recycle();
            showBackgroundPreview(pending, false);
        } catch (Throwable t) {
            Toast.makeText(this, tr("Could not use that picture"), Toast.LENGTH_SHORT).show();
        }
    }

    /** Live preview with zoom and pan before the picture is committed.
        existing=true adjusts the saved picture; false commits a new one. */
    private void showBackgroundPreview(final File file, final boolean existing) {
        final Bitmap bmp;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
            int sample = 1;
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = Math.max(1, sample);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            bmp = BitmapFactory.decodeFile(file.getAbsolutePath(), opts);
        } catch (Throwable t) {
            Toast.makeText(this, tr("Could not read that picture"), Toast.LENGTH_SHORT).show();
            if (!existing) file.delete();
            return;
        }
        if (bmp == null) {
            Toast.makeText(this, tr("Could not read that picture"), Toast.LENGTH_SHORT).show();
            if (!existing) file.delete();
            return;
        }

        final float[] st = { bgZoomPct / 100f, bgFx, bgFy };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) dp(16f);
        box.setPadding(pad, pad, pad, pad);

        final View pv = new View(this) {
            @Override protected void onDraw(Canvas c) {
                super.onDraw(c);
                float w = getWidth(), h = getHeight();
                if (w <= 0f || h <= 0f) return;
                float bw = bmp.getWidth(), bh = bmp.getHeight();
                float cover = Math.max(w / bw, h / bh) * st[0];
                float sw = Math.min(bw, w / cover), sh = Math.min(bh, h / cover);
                float sx = Math.max(0f, (bw - sw) * st[1]);
                float sy = Math.max(0f, (bh - sh) * st[2]);
                android.graphics.Rect src = new android.graphics.Rect((int) sx, (int) sy,
                        (int) Math.min(bw, sx + sw), (int) Math.min(bh, sy + sh));
                android.graphics.RectF dst = new android.graphics.RectF(0f, 0f, w, h);
                Paint pp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
                c.drawBitmap(bmp, src, dst, pp);
                pp.setColor(Color.argb(110, 0, 0, 0));
                c.drawRect(0f, 0f, w, h, pp);
                pp.setStyle(Paint.Style.STROKE);
                pp.setStrokeWidth(Math.max(1f, dp(1f)));
                pp.setColor(0x40FFFFFF);
                c.drawRect(0.5f, 0.5f, w - 0.5f, h - 0.5f, pp);
            }
        };
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF05070B);
        pbg.setCornerRadius(dp(14f));
        pv.setBackground(pbg);
        pv.setClipToOutline(true);
        box.addView(pv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(190f)));

        final SeekBar[] bars = new SeekBar[3];
        bars[0] = previewBar(box, tr("Zoom"), 100, 250, Math.round(st[0] * 100f), "%",
                new Runnable() {
            @Override public void run() {
                st[0] = (100 + bars[0].getProgress()) / 100f;
                pv.invalidate();
            }
        });
        bars[1] = previewBar(box, tr("Horizontal position"), 0, 100,
                Math.round(st[1] * 100f), "%", new Runnable() {
            @Override public void run() {
                st[1] = bars[1].getProgress() / 100f;
                pv.invalidate();
            }
        });
        bars[2] = previewBar(box, tr("Vertical position"), 0, 100,
                Math.round(st[2] * 100f), "%", new Runnable() {
            @Override public void run() {
                st[2] = bars[2].getProgress() / 100f;
                pv.invalidate();
            }
        });

        new AlertDialog.Builder(this)
            .setTitle(existing ? tr("Adjust background") : tr("Preview background"))
            .setView(box)
            .setPositiveButton(tr("Apply"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    bgZoomPct = Math.round(st[0] * 100f);
                    bgFx = st[1];
                    bgFy = st[2];
                    if (!existing) {
                        File out = new File(getFilesDir(), "pad-background.jpg");
                        try {
                            if (out.exists()) out.delete();
                            file.renameTo(out);
                        } catch (Throwable ignored) { }
                        bgImagePath = out.getAbsolutePath();
                    }
                    loadBackgroundImage();
                    saveConfig();
                    if (view != null) {
                        view.markStaticDirty();
                        view.invalidate();
                    }
                    scrollToTopOnce = false;
                    showPanel(SCREEN_SETTINGS);
                    setStatus("Background picture saved");
                }
            })
            .setNegativeButton(tr("Cancel"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    if (!existing) file.delete();
                }
            })
            .show();
    }

    /** One labelled slider for the background preview dialog. */
    private SeekBar previewBar(LinearLayout box, String label, int min, int max, int value,
                               String suffix, final Runnable changed) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = uiLabel(label);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(l);
        final TextView v = uiText(value + suffix, dp(12.5f));
        v.setTextColor(accent());
        row.addView(v);
        box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, value - min)));
        bar.setContentDescription(label);
        styleSeek(bar);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                v.setText((min + p) + suffix);
                changed.run();
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { }
        });
        box.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return bar;
    }

    private void removeBackgroundImage() {
        try { new File(bgImagePath).delete(); } catch (Throwable ignored) { }
        bgImagePath = "";
        if (bgBitmap != null) {
            try { bgBitmap.recycle(); } catch (Throwable ignored) { }
            bgBitmap = null;
        }
        saveConfig();
        if (view != null) {
            view.markStaticDirty();
            view.invalidate();
        }
        showPanel(SCREEN_SETTINGS);
    }

    private void renameDialog() {
        final EditText e = new EditText(this);
        e.setText(padName);
        new AlertDialog.Builder(this)
                .setTitle(tr("Controller name"))
                .setView(e)
                .setPositiveButton(tr("OK"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        padName = e.getText().toString();
                        if (padName.length() == 0) padName = "Controlatron";
                        saveConfig();
                        trySetAdapterName();
                        reRegister();
                        showPanel(SCREEN_MENU);
                    }
                })
                .setNegativeButton(tr("Cancel"), null)
                .show();
    }

    /** Explicit pairing flow. The old auto-discovery was invisible and often
        blocked by the missing BLUETOOTH_ADVERTISE permission on Android 12+. */
    private void startPairingMode() {
        permissionsDenied = false;
        skipSavedHost = false;
        connectFails = 0;
        autoConnectEnabled = true;
        prefs.edit().putBoolean("autoconnect", true).apply();
        trySetAdapterName();
        discoverableAsked = false;
        makeDiscoverableSilently();
        setStatus("Discoverable as '" + padName + "' for 5 minutes");
        new AlertDialog.Builder(this)
            .setTitle(tr("Pair with Windows"))
            .setMessage("1.  " + tr("Open Settings > Bluetooth on the PC.") + "\n"
                    + "2.  " + tr("Choose Add device / Add Bluetooth device.") + "\n"
                    + "3.  " + tr("Select") + " '" + padName + "'.\n\n"
                    + tr("Keep Controlatron open while pairing. After the first pair, it reconnects automatically."))
            .setPositiveButton(tr("OK"), null)
            .show();
    }

    private void forgetHost() {
        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
        autoConnectEnabled = false;
        prefs.edit().remove("host").putBoolean("autoconnect", false).apply();
        BluetoothDevice old = host;
        host = null;
        sendHost = null;
        sendHid = null;
        stopHeartbeat();
        releaseAll();
        try {
            if (hid != null && old != null) hid.disconnect(old);
        } catch (Throwable ignored) { }
        setStatus("PC forgotten - use PAIRING MODE to link again");
    }

    /** One tap on a preset: its button art, its stick art and the standard
        button placement with 100% sizes. */
    private void applyPreset(int style) {
        buttonStyle = style;
        stickStyleOverride = style;
        for (int i = 0; i < customPos.length; i++) {
            customPos[i][0] = Float.NaN;
            customPos[i][1] = Float.NaN;
            customScale[i] = 1f;
        }
        stickScalePct = 100;
        buttonPct = 100;
        saveConfig();
        if (view != null) {
            view.clearPointers();
            view.recompute();
            view.markStaticDirty();
            view.invalidate();
        }
        if (identityFollowsPreset) republishIdentity();
        Toast.makeText(this, tr(STYLE_NAMES[style]) + " " + tr("Preset applied"),
                Toast.LENGTH_SHORT).show();
        showPanel(SCREEN_PROFILES);
    }

    private void buildProfilesPanel() {
        LinearLayout c = card();
        float mm = uiMm();
        c.addView(uiTitle("LAYOUT PROFILES", mm * 0.030f));
        c.addView(uiSub(tr("Named setups") + "   /   " + tr("active") + ": " + activeProfile,
                mm * 0.0165f));

        section(c, "Controller presets");
        LinearLayout presets = group();
        for (int s = 0; s < STYLE_NAMES.length; s++) {
            final int st = s;
            presets.addView(navRow(STYLE_NAMES[s] + " " + tr("layout"),
                    tr("APPLY"), new Runnable() {
                @Override public void run() { applyPreset(st); }
            }));
            if (s < STYLE_NAMES.length - 1) divider(presets);
        }
        addRow(c, presets, 8f);

        final JSONArray profiles = readProfiles();
        if (profiles.length() == 0) profiles.put(snapshotProfile("Default"));
        if (selectedProfile < 0) selectedProfile = 0;
        if (selectedProfile >= profiles.length()) selectedProfile = profiles.length() - 1;
        writeProfiles(profiles);

        section(c, "Saved layouts");
        for (int i = 0; i < profiles.length(); i++) {
            final int idx = i;
            JSONObject o = profiles.optJSONObject(i);
            String name = o == null ? tr("Profile") + " " + (i + 1)
                    : o.optString("name", tr("Profile") + " " + (i + 1));
            final String pname = name;
            String suffix = name.equals(activeProfile) ? "   " + tr("(ACTIVE)") : "";
            View.OnClickListener pick = new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectedProfile = idx;
                    showPanel(SCREEN_PROFILES);
                }
            };
            /* The number is the slot: up to nine saved setups, 1 to 9. */
            String label = (idx + 1) + ".  " + pname + suffix;
            c.addView(idx == selectedProfile ? uiAction(label, pick)
                    : uiOutlineFull(label, pick));
        }

        section(c, "Selected profile");
        c.addView(uiAction("LOAD SELECTED", new View.OnClickListener() {
            @Override public void onClick(View v) {
                loadProfileAt(selectedProfile);
                showPanel(SCREEN_PROFILES);
            }
        }));
        c.addView(uiOutlineFull("SAVE TO SELECTED", new View.OnClickListener() {
            @Override public void onClick(View v) {
                saveProfileAt(selectedProfile);
                showPanel(SCREEN_PROFILES);
            }
        }));
        c.addView(uiAction("CREATE NEW FROM CURRENT", new View.OnClickListener() {
            @Override public void onClick(View v) { createProfileDialog(); }
        }));
        c.addView(uiOutlineFull("RENAME SELECTED", new View.OnClickListener() {
            @Override public void onClick(View v) { renameProfileDialog(); }
        }));
        c.addView(uiDangerFull("DELETE SELECTED", new View.OnClickListener() {
            @Override public void onClick(View v) {
                deleteSelectedProfile();
                showPanel(SCREEN_PROFILES);
            }
        }));

        section(c, "Share");
        addRow(c, uiHint("A layout code carries your placement, sizes, theme and button style. "
                + "Send the code to a friend and the pad looks the same."), 8f);
        c.addView(uiAction("COPY LAYOUT CODE", new View.OnClickListener() {
            @Override public void onClick(View v) { copyLayoutCode(); }
        }));
        c.addView(uiOutlineFull("IMPORT LAYOUT CODE", new View.OnClickListener() {
            @Override public void onClick(View v) { importLayoutDialog(); }
        }));

        section(c, "Exit");
        c.addView(uiOutlineFull("BACK", new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(profilesParent); }
        }));
        attachPanel(c);
    }

    private String layoutCode() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 1);
            o.put("n", padName);
            o.put("st", buttonStyle);
            o.put("sk", stickStyleOverride);
            o.put("th", themeIndex);
            o.put("ss", stickScalePct);
            o.put("bs", buttonPct);
            o.put("dz", deadzonePct);
            o.put("fl", floatingStick);
            JSONArray pos = new JSONArray();
            for (int i = 1; i <= C_CAPTURE; i++) {
                JSONObject p = new JSONObject();
                if (!Float.isNaN(customPos[i][0])) {
                    p.put("x", Math.round(customPos[i][0] * 10000) / 10000.0);
                }
                if (!Float.isNaN(customPos[i][1])) {
                    p.put("y", Math.round(customPos[i][1] * 10000) / 10000.0);
                }
                if (customScale[i] != 1f) {
                    p.put("s", Math.round(customScale[i] * 1000) / 1000.0);
                }
                pos.put(p);
            }
            o.put("p", pos);
            String raw = o.toString();
            return "CTRL1-" + android.util.Base64.encodeToString(raw.getBytes("UTF-8"),
                    android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
        } catch (Throwable t) {
            return "";
        }
    }

    private void copyLayoutCode() {
        String code = layoutCode();
        if (code.length() == 0) {
            Toast.makeText(this, tr("Could not build the code"), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("Controlatron layout", code));
            Toast.makeText(this, tr("Layout code copied"), Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) { }
    }

    private void importLayoutDialog() {
        final EditText e = new EditText(this);
        e.setSingleLine(false);
        e.setHint("CTRL1-...");
        e.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        new AlertDialog.Builder(this)
            .setTitle(tr("Import layout code"))
            .setMessage(tr("Paste the code from another Controlatron phone."))
            .setView(e)
            .setPositiveButton(tr("Apply"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    if (applyLayoutCode(e.getText().toString())) {
                        Toast.makeText(MainActivity.this, tr("Layout applied"),
                                Toast.LENGTH_SHORT).show();
                        showPanel(SCREEN_PROFILES);
                    } else {
                        Toast.makeText(MainActivity.this, tr("Invalid code"),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            })
            .setNegativeButton(tr("Cancel"), null)
            .show();
    }

    private boolean applyLayoutCode(String text) {
        try {
            String body = text == null ? "" : text.trim();
            int at = body.indexOf("CTRL1-");
            if (at >= 0) body = body.substring(at + 6);
            if (body.length() < 8) return false;
            byte[] raw = android.util.Base64.decode(body,
                    android.util.Base64.NO_WRAP | android.util.Base64.URL_SAFE);
            JSONObject o = new JSONObject(new String(raw, "UTF-8"));
            if (o.optInt("v", 0) != 1) return false;
            padName = o.optString("n", padName);
            buttonStyle = clampInt(o.optInt("st", buttonStyle), 0, STYLE_NAMES.length - 1);
            stickStyleOverride = clampInt(o.optInt("sk", stickStyleOverride), -1, 2);
            themeIndex = clampInt(o.optInt("th", themeIndex), 0, THEME_NAMES.length - 1);
            stickScalePct = clampInt(o.optInt("ss", stickScalePct), 70, 140);
            buttonPct = clampInt(o.optInt("bs", buttonPct), 80, 170);
            deadzonePct = clampInt(o.optInt("dz", deadzonePct), 0, 15);
            floatingStick = o.optBoolean("fl", floatingStick);
            JSONArray pos = o.optJSONArray("p");
            for (int i = 1; i <= C_CAPTURE; i++) {
                customPos[i][0] = Float.NaN;
                customPos[i][1] = Float.NaN;
                customScale[i] = 1f;
                if (pos == null || i - 1 >= pos.length()) continue;
                JSONObject p = pos.optJSONObject(i - 1);
                if (p == null) continue;
                if (p.has("x")) customPos[i][0] = (float) p.optDouble("x");
                if (p.has("y")) customPos[i][1] = (float) p.optDouble("y");
                if (p.has("s")) {
                    float v = (float) p.optDouble("s", 1.0);
                    customScale[i] = v < 0.6f ? 0.6f : Math.min(1.6f, v);
                }
            }
            saveConfig();
            refreshThemeCache();
            applySizes();
            trySetAdapterName();
            if (view != null) {
                view.clearPointers();
                view.recompute();
                view.markStaticDirty();
                view.invalidate();
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void createProfileDialog() {
        final JSONArray a = readProfiles();
        if (a.length() >= 9) {
            Toast.makeText(this, tr("Maximum 9 profiles"), Toast.LENGTH_SHORT).show();
            return;
        }
        final EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(tr("e.g. Mario Kart"));
        new AlertDialog.Builder(this)
            .setTitle(tr("New layout profile"))
            .setMessage(tr("Copies the current layout and settings into a named profile."))
            .setView(e)
            .setPositiveButton(tr("Create"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    String n = uniqueProfileName(a, e.getText().toString(), -1);
                    a.put(snapshotProfile(n));
                    writeProfiles(a);
                    activeProfile = n;
                    selectedProfile = a.length() - 1;
                    saveConfig();
                    showPanel(SCREEN_PROFILES);
                }
            })
            .setNegativeButton(tr("Cancel"), null)
            .show();
    }

    private void renameProfileDialog() {
        final JSONArray a = readProfiles();
        if (selectedProfile < 0 || selectedProfile >= a.length()) return;
        final JSONObject o = a.optJSONObject(selectedProfile);
        if (o == null) return;
        final String oldName = o.optString("name", "Profile");
        final EditText e = new EditText(this);
        e.setText(oldName);
        e.setSelection(e.getText().length());
        e.setSingleLine(true);
        new AlertDialog.Builder(this)
            .setTitle(tr("Rename profile"))
            .setMessage(tr("Only the name changes - the saved layout stays the same."))
            .setView(e)
            .setPositiveButton(tr("Rename"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    String n = uniqueProfileName(a, e.getText().toString(), selectedProfile);
                    try {
                        o.put("name", n);
                        a.put(selectedProfile, o);
                    } catch (Exception ignored) { }
                    writeProfiles(a);
                    if (activeProfile.equals(oldName)) activeProfile = n;
                    saveConfig();
                    showPanel(SCREEN_PROFILES);
                }
            })
            .setNegativeButton(tr("Cancel"), null)
            .show();
    }

    private void deleteSelectedProfile() {
        JSONArray a = readProfiles();
        if (a.length() <= 1) {
            Toast.makeText(this, tr("Keep at least one profile"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedProfile < 0 || selectedProfile >= a.length()) return;
        JSONObject doomed = a.optJSONObject(selectedProfile);
        String doomedName = doomed == null ? "" : doomed.optString("name", "");
        try { a.remove(selectedProfile); } catch (Exception ignored) { return; }
        writeProfiles(a);
        if (activeProfile.equals(doomedName)) {
            JSONObject first = a.optJSONObject(0);
            if (first != null) {
                activeProfile = first.optString("name", "Default");
                applyProfile(first);
            }
        }
        selectedProfile = 0;
        saveConfig();
    }

    private void resetPerformance() {
        uiScalePct = 100;
        stickScalePct = 100;
        buttonPct = 100;
        deadzonePct = 5;
        curve = 0;
        floatingStick = true;
        stickRangePct = 100;
        reportRateIndex = REPORT_RATE_MS.length - 1;
        hapticsOn = true;
        hapticLevel = 1;
        rumbleOn = true;
        showLabels = true;
        invertX = false;
        invertY = false;
        activeProfile = "Default";
        for (int i = 0; i < customPos.length; i++) {
            customPos[i][0] = Float.NaN;
            customPos[i][1] = Float.NaN;
            customScale[i] = 1f;
        }
        refreshCurveLut();
        if (view != null) {
            view.clearPointers();
            view.recompute();
            view.markStaticDirty();
            view.invalidate();
        }
        saveConfig();
    }

    private void buildSettingsPanel() {
        /* The whole page scrolls, header included: a phone in landscape has
           little height, so the title never eats the room. */
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) dp(18f);
        c.setPadding(pad, (int) dp(12f), pad, (int) dp(20f));
        c.addView(pageHead(tr("Settings"), "v9.21   /   " + tr("Theme") + ": "
                + tr(THEME_NAMES[themeIndex]) + "   /   " + padName, true));
        addGap(c, 14f);
        c.addView(tabBar());
        addGap(c, 6f);
        if (settingsPage == 0) buildPadPage(c);
        else if (settingsPage == 1) buildLookPage(c);
        else if (settingsPage == 2) buildFeelPage(c);
        else buildSystemPage(c);
        attachPanel(c);
    }

    private void buildPadPage(LinearLayout c) {
        section(c, "Performance");
        LinearLayout perf = group();
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView bolt = new ImageView(this);
        int bs = (int) dp(30f);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(bs, bs);
        bp.rightMargin = (int) dp(10f);
        bolt.setLayoutParams(bp);
        bolt.setImageResource(R.drawable.ic_bolt);
        bolt.setColorFilter(accent(), PorterDuff.Mode.SRC_IN);
        GradientDrawable bb = new GradientDrawable();
        bb.setColor(blend(accent(), panel(), 0.22f));
        bb.setCornerRadius(bs * 0.32f);
        bolt.setBackground(bb);
        int bpad = (int) (bs * 0.22f);
        bolt.setPadding(bpad, bpad, bpad, bpad);
        top.addView(bolt);
        TextView pt = uiText("Locked low latency", dp(15f));
        pt.setTextColor(textColor());
        pt.setTypeface(uiFace("sans-serif-medium", false));
        top.addView(pt);
        perf.addView(top);
        TextView ps = uiText("500 Hz  \u2022  " + tr("linear stick")
                + "  \u2022  " + tr("deadzone") + " \u2066" + deadzonePct + "%\u2069", dp(12.5f));
        ps.setTextColor(quietText());
        LinearLayout.LayoutParams psp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        psp.topMargin = (int) dp(6f);
        ps.setLayoutParams(psp);
        perf.addView(ps);
        perf.addView(uiOutlineFull("RE-APPLY OPTIMAL SETTINGS", new View.OnClickListener() {
            @Override public void onClick(View v) {
                resetPerformance();
                showPanel(SCREEN_SETTINGS);
            }
        }));
        addRow(c, perf, 8f);

        section(c, "Size");
        LinearLayout size = group();
        addRange(size, "Stick size", stickScalePct, 70, 140, 5, "%", new RangeCallback() {
            @Override public void onValue(int value) { stickScalePct = value; applySizes(); }
        });
        addRange(size, "Button size", buttonPct, 80, 170, 5, "%", new RangeCallback() {
            @Override public void onValue(int value) { buttonPct = value; applySizes(); }
        });
        addRange(size, "Pad scale", uiScalePct, 70, 140, 5, "%", new RangeCallback() {
            @Override public void onValue(int value) { uiScalePct = value; applySizes(); }
        });
        addRange(size, "Menu button size", menuScalePct, 70, 140, 5, "%",
                new RangeCallback() {
            @Override public void onValue(int value) {
                menuScalePct = value;
                if (view != null) {
                    view.recompute();
                    view.markStaticDirty();
                    view.invalidate();
                }
            }
        });
        addRow(c, size, 6f);
        addRow(c, uiHint("Pad scale changes the whole deck. Menu button size changes "
                + "only the round MENU button."), 8f);
        c.addView(uiAction("MOVE CONTROLS", new View.OnClickListener() {
            @Override public void onClick(View v) { enterLayoutEdit(); }
        }));
        c.addView(uiOutlineFull("RESET LAYOUT", new View.OnClickListener() {
            @Override public void onClick(View v) {
                resetLayout();
                showPanel(SCREEN_SETTINGS);
            }
        }));
        addRow(c, uiHint("Tap one control in MOVE CONTROLS, then SIZE - / SIZE + to change "
                + "only that control (60-160%)."), 0f);

        section(c, "Layouts");
        LinearLayout prof = group();
        prof.addView(navRow("Layout profiles", activeProfile, new Runnable() {
            @Override public void run() {
                profilesParent = SCREEN_SETTINGS;
                showPanel(SCREEN_PROFILES);
            }
        }));
        addRow(c, prof, 0f);
    }

    /** Feel page: stick shape, vibration and sound. Nothing else. */
    private void buildFeelPage(LinearLayout c) {
        section(c, "Stick");
        LinearLayout feel = group();
        addChoice(feel, "Stick mode", new String[] { "Mobile", "Fixed" }, new ChoiceState() {
            @Override public int get() { return floatingStick ? 0 : 1; }
            @Override public void set(int value) {
                floatingStick = (value == 0);
                refreshCurveLut();
                if (view != null) {
                    view.clearPointers();
                    view.recompute();
                    view.markStaticDirty();
                    view.invalidate();
                }
            }
        }, null);
        addRange(feel, "Stick travel", stickRangePct, 80, 120, 5, "%", new RangeCallback() {
            @Override public void onValue(int value) { stickRangePct = value; }
        });
        addRange(feel, "Deadzone", deadzonePct, 0, 15, 1, "%", new RangeCallback() {
            @Override public void onValue(int value) { deadzonePct = value; }
        });
        addChoice(feel, "Stick curve", CURVE_NAMES, new ChoiceState() {
            @Override public int get() { return curve; }
            @Override public void set(int value) { curve = value; refreshCurveLut(); }
        }, null);
        addToggle(feel, "Free stick travel", stickFree,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                stickFree = v;
                if (view != null) view.invalidate();
            }
        });
        addRange(feel, "Free travel", stickFreePct, 0, 40, 2, "%", new RangeCallback() {
            @Override public void onValue(int value) {
                stickFreePct = value;
                if (view != null) view.invalidate();
            }
        });
        addToggle(feel, "Invert X", invertX,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                invertX = v;
                if (view != null) view.invalidate();
            }
        });
        addToggle(feel, "Invert Y", invertY,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                invertY = v;
                if (view != null) view.invalidate();
            }
        });
        addRow(c, feel, 8f);
        addRow(c, uiHint("Mobile puts the base under your thumb. Fixed keeps the ring in "
                + "place. Free travel lets the cap ride a little outside the ring."), 8f);

        section(c, "Vibration");
        LinearLayout fb = group();
        addToggle(fb, "Touch haptics", hapticsOn,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                hapticsOn = v;
                if (v) buzz();
            }
        });
        addChoice(fb, "Strength", new String[] { "Soft", "Medium", "Strong" },
                new ChoiceState() {
            @Override public int get() { return hapticLevel; }
            @Override public void set(int value) { hapticLevel = value; }
        }, new Runnable() {
            @Override public void run() { buzz(); }
        });
        addRange(fb, "Haptic strength", hapticPct, 20, 100, 10, "%", new RangeCallback() {
            @Override public void onValue(int value) { hapticPct = value; }
        });
        addRange(fb, "Haptic length", hapticMs, 5, 60, 5, " ms", new RangeCallback() {
            @Override public void onValue(int value) { hapticMs = value; }
        });
        addToggle(fb, "Vibrate on buttons", hapticButtons,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                hapticButtons = v;
                if (v) buzz();
            }
        });
        addToggle(fb, "Vibrate on stick move", hapticStick,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                hapticStick = v;
                if (v) tick(0.5f);
            }
        });
        addToggle(fb, "PC rumble (game)", rumbleOn,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                rumbleOn = v;
            }
        });
        addRow(c, fb, 8f);
        c.addView(uiOutlineFull("TEST VIBRATION", new View.OnClickListener() {
            @Override public void onClick(View v) { testVibration(); }
        }));

        section(c, "Sound");
        LinearLayout snd = group();
        addToggle(snd, "Menu sounds", uiSounds,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                uiSounds = v;
                if (v) playUi(SND_CLICK);
            }
        });
        addToggle(snd, "Connection sounds", connSounds,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                connSounds = v;
            }
        });
        addToggle(snd, "Tactile menu press", tactileUi,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                tactileUi = v;
            }
        });
        addRow(c, snd, 8f);

        section(c, "Buttons");
        LinearLayout btns = group();
        addToggle(btns, "Swap A/B and X/Y", swapFace,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                swapFace = v;
            }
        });
        addToggle(btns, "Swap left and right sticks", swapSticks,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                swapSticks = v;
            }
        });
        addToggle(btns, "Swap L/R and ZL/ZR", swapTriggers,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                swapTriggers = v;
            }
        });
        addToggle(btns, "Menu button on the left", menuLeft,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                menuLeft = v;
                if (view != null) {
                    view.recompute();
                    view.markStaticDirty();
                    view.invalidate();
                }
            }
        });
        final String[] turboNames = { "Turbo A", "Turbo B", "Turbo X", "Turbo Y" };
        for (int t = 0; t < 4; t++) {
            final int bit = 1 << t;
            addToggle(btns, turboNames[t], (turboMask & bit) != 0,
                    new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                    turboMask = v ? (turboMask | bit) : (turboMask & ~bit);
                    if (!v && turboMask == 0) turboOn = false;
                }
            });
        }
        addRange(btns, "Turbo speed", turboHz, 2, 20, 1, " Hz", new RangeCallback() {
            @Override public void onValue(int value) { turboHz = value; }
        });
        addRow(c, btns, 0f);
    }

    private void buildLookPage(LinearLayout c) {
        section(c, "Theme");
        addThemeGrid(c);
        addGap(c, 8f);

        section(c, "Background picture");
        if (hasBgImage() && bgBitmap != null && !bgBitmap.isRecycled()) {
            ImageView preview = new ImageView(this);
            GradientDrawable pbg = new GradientDrawable();
            pbg.setColor(blend(panel(), 0xFF000000, 0.25f));
            pbg.setCornerRadius(dp(16f));
            preview.setBackground(pbg);
            preview.setClipToOutline(true);
            preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
            preview.setImageBitmap(bgBitmap);
            LinearLayout.LayoutParams ivp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, (int) dp(104f));
            ivp.bottomMargin = (int) dp(8f);
            preview.setLayoutParams(ivp);
            c.addView(preview);
        }
        c.addView(uiAction(hasBgImage() ? "CHANGE PICTURE" : "CHOOSE PICTURE",
                new View.OnClickListener() {
            @Override public void onClick(View v) { pickBackgroundImage(); }
        }));
        LinearLayout dim = group();
        addRange(dim, "Dim", bgDimPct, 0, 85, 5, "%", new RangeCallback() {
            @Override public void onValue(int value) {
                bgDimPct = value;
                if (view != null) {
                    view.markStaticDirty();
                    view.invalidate();
                }
            }
        });
        if (hasBgImage()) {
            addRange(dim, "Zoom", bgZoomPct, 100, 250, 5, "%", new RangeCallback() {
                @Override public void onValue(int value) {
                    bgZoomPct = value;
                    if (view != null) {
                        view.markStaticDirty();
                        view.invalidate();
                    }
                }
            });
        }
        addRow(c, dim, 6f);
        if (hasBgImage()) {
            c.addView(uiOutlineFull("ADJUST PICTURE...", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showBackgroundPreview(new File(bgImagePath), true);
                }
            }));
        }
        if (hasBgImage()) {
            c.addView(uiDangerFull("REMOVE PICTURE", new View.OnClickListener() {
                @Override public void onClick(View v) { removeBackgroundImage(); }
            }));
        }
        addRow(c, uiHint("JPG, PNG, WebP, HEIC and BMP are accepted. The picture is copied "
                + "into the app, so it keeps working after the gallery closes. Zoom and the "
                + "position sliders are applied before saving; Dim keeps the controls readable."), 0f);

        section(c, "Stick style");
        addChoice(c, "Stick art", new String[] { "Match buttons", "Nintendo", "Xbox", "PlayStation" },
                new ChoiceState() {
            @Override public int get() { return stickStyleOverride + 1; }
            @Override public void set(int value) {
                stickStyleOverride = value - 1;
                if (view != null) {
                    view.markStaticDirty();
                    view.invalidate();
                }
            }
        }, null);

        section(c, "Button style");
        addStylePicker(c);
        addRow(c, uiHint("Pick the glyphs you know: Nintendo shows X Y A B, Xbox and "
                + "PlayStation show their own letters and colours."), 6f);
        LinearLayout styleBox = group();
        addToggle(styleBox, "3D buttons (experimental)", buttons3d,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                buttons3d = v;
                if (view != null) {
                    view.markStaticDirty();
                    view.invalidate();
                }
            }
        });
        addRow(c, styleBox, 0f);

        addGap(c, 10f);
        section(c, "Accent colour");
        addAccentPicker(c);
        addRow(c, uiHint("Accent colour changes buttons, sliders and highlights. The theme "
                + "keeps its gradient."), 0f);
    }

    private void buildSystemPage(LinearLayout c) {
        section(c, "Connection");
        LinearLayout conn = group();
        TextView cs = uiHint(bluetoothSummary());
        cs.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dp(13f));
        cs.setLineSpacing(dp(4f), 1f);
        cs.setPadding(0, (int) dp(10f), 0, (int) dp(8f));
        conn.addView(cs);
        conn.addView(navRow("Link to phone",
                host != null ? tr("Connected") : tr("Not linked"), new Runnable() {
            @Override public void run() { showPanel(SCREEN_LINK); }
        }));
        addRow(c, conn, 8f);
        c.addView(uiAction("RECONNECT NOW", new View.OnClickListener() {
            @Override public void onClick(View v) {
                reconnectNow();
                showPanel(SCREEN_SETTINGS);
            }
        }));
        c.addView(uiOutlineFull("MAKE DISCOVERABLE (5 MIN)", new View.OnClickListener() {
            @Override public void onClick(View v) { startPhonePairing(); }
        }));
        c.addView(uiOutlineFull("FORGET SAVED HOST", new View.OnClickListener() {
            @Override public void onClick(View v) {
                forgetHost();
                showPanel(SCREEN_SETTINGS);
            }
        }));

        section(c, tr("Diagnostics"));
        LinearLayout diagBox = group();
        boolean diagLinked = host != null;
        long diagSecs = diagLinked && connectedAt > 0
                ? Math.max(0, (System.currentTimeMillis() - connectedAt) / 1000) : 0;
        diagBox.addView(diagRow(tr("Link state"), diagLinked ? tr("Connected") : tr("Disconnected")));
        divider(diagBox);
        diagBox.addView(diagRow(tr("PC"), diagLinked && lastHostName.length() > 0
                ? lastHostName : tr("None yet")));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Link time"), (diagSecs / 60) + tr("min") + " "
                + (diagSecs % 60) + tr("sec")));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Latency"), (latencyNs / 1_000_000L) + " ms"));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Mode"), tr("Gamepad")));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Report rate"), REPORT_RATE_NAMES[clampInt(reportRateIndex, 0,
                REPORT_RATE_NAMES.length - 1)]));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Reports sent"), String.valueOf(reportsSent)));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Send failures"), String.valueOf(reportsFailed)));
        divider(diagBox);
        diagBox.addView(diagRow(tr("Reconnects"), String.valueOf(reconnects)));
        addRow(c, diagBox, 6f);
        c.addView(uiOutlineFull(tr("SHARE DIAGNOSTICS"), new View.OnClickListener() {
            @Override public void onClick(View v) { shareDiagnostics(); }
        }));
        c.addView(uiOutlineFull(tr("RESET COUNTERS"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                resetCounters();
                showPanel(SCREEN_SETTINGS);
            }
        }));

        section(c, "PC identity");
        LinearLayout idg = group();
        addToggle(idg, "Match the selected button style", identityFollowsPreset,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                identityFollowsPreset = v;
                republishIdentity();
            }
        });
        addRow(c, idg, 6f);
        c.addView(uiOutlineFull("REPUBLISH IDENTITY", new View.OnClickListener() {
            @Override public void onClick(View v) { republishIdentity(); }
        }));
        addRow(c, uiHint("Android cannot send a USB vendor id. Windows reads the HID product "
                + "name, so changing the button style unregisters the old device and pairs the "
                + "new name automatically. Some XInput-only games still need the Windows bridge."), 8f);

        section(c, "Screen");
        LinearLayout scr = group();
        addToggle(scr, "Keep screen on", keepScreenOn,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                keepScreenOn = v;
                applyKeepScreenOn();
            }
        });
        addToggle(scr, "Secure window (no screenshots)", secureWindow,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                secureWindow = v;
                applySecureWindow();
            }
        });
        addRow(c, scr, 0f);

        section(c, "PC / Steam");
        addRow(c, uiHint("Silksong reads the pad directly. Mortal Kombat 1 needs Steam "
                + "Input in the middle - one setting, done once."), 8f);
        c.addView(uiAction("STEAM + MK1 SETUP", new View.OnClickListener() {
            @Override public void onClick(View v) { showSteamHelp(); }
        }));
        if (lastCrashText.length() > 0) {
            c.addView(uiDangerFull("SHARE LAST CRASH LOG", new View.OnClickListener() {
                @Override public void onClick(View v) { shareLastCrash(); }
            }));
        }

        section(c, "Screen edge");
        LinearLayout edge = group();
        addToggle(edge, "Use the camera cutout area", cutoutOn,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                cutoutOn = v;
                applyCutoutMode();
            }
        });
        addToggle(edge, "Focus mode (locked full screen)", focusMode,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                focusMode = v;
                applyFocusMode();
            }
        });
        addToggle(edge, "Connection glow", edgeGlowOn,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                edgeGlowOn = v;
                if (v) flashEdge(0xFF4ADE80);
            }
        });
        addRow(c, edge, 8f);
        addRow(c, uiHint("Cutout on draws the pad behind the selfie camera. Focus mode "
                + "hides the system bars; hold the MENU button for 3 seconds to leave it."), 0f);

        section(c, "Idle snooze");
        LinearLayout snz = group();
        addToggle(snz, "Snooze when idle", idleSnooze,
                new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                idleSnooze = v;
                lastActivityMs = SystemClock.uptimeMillis();
                if (!v) wakeFromSnooze();
            }
        });
        addRange(snz, "Snooze after", idleMinutes, 1, 60, 1, " min", new RangeCallback() {
            @Override public void onValue(int value) { idleMinutes = value; }
        });
        addRow(c, snz, 8f);

        section(c, "Update");
        updateLabel = uiHint(updateSummary());
        updateLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dp(13f));
        updateLabel.setLineSpacing(dp(4f), 1f);
        updateLabel.setPadding(0, (int) dp(10f), 0, (int) dp(8f));
        LinearLayout updBox = group();
        updBox.addView(updateLabel);
        updBox.addView(navRow("Check for updates", "GitHub", new Runnable() {
            @Override public void run() {
                UpdateBridge.install();
                if (updateLabel != null) updateLabel.setText(updateSummary());
            }
        }));
        addRow(c, updBox, 8f);
        handler.removeCallbacks(updatePoll);
        handler.postDelayed(updatePoll, 700);

        section(c, "Language");
        LinearLayout langBox = group();
        langBox.addView(languageRow());
        addRow(c, langBox, 8f);

        section(c, "About");
        LinearLayout aboutBox = group();
        aboutBox.addView(navRow(tr("About Controlatron"), "v9.21", new Runnable() {
            @Override public void run() { showPanel(SCREEN_ABOUT); }
        }));
        addRow(c, aboutBox, 0f);

        if (!bluetoothPermissionsGranted()) {
            addRow(c, uiHint(tr("Bluetooth permissions") + ": " + tr("Needed")), 6f);
            c.addView(uiAction(tr("GRANT PERMISSIONS"), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    permissionsDenied = false;
                    requestPermissionsIfNeeded();
                }
            }));
        }

        section(c, "Reset");
        c.addView(uiDangerFull("RESET EVERYTHING", new View.OnClickListener() {
            @Override public void onClick(View v) {
                resetEverything();
                showPanel(SCREEN_SETTINGS);
            }
        }));
        c.addView(uiAction("DONE   -   BACK TO GAME", new View.OnClickListener() {
            @Override public void onClick(View v) { hidePanels(); }
        }));
        addGap(c, 4f);
        TextView foot = uiText("Controlatron 9.15  \u2022  report id 1  \u2022  7 bytes", dp(11f));
        foot.setTextColor(blend(textColor(), bg(), 0.50f));
        foot.setGravity(Gravity.CENTER);
        c.addView(foot);
    }


    /* ---- accent: eight ready colours, the picker, and a reset ------------ */

    /** Overrides only the accent, so the theme gradient stays untouched. */
    private void addAccentPicker(LinearLayout parent) {
        final int[] colors = { 0xFF3B82F6, 0xFF22C55E, 0xFFEC4899, 0xFFF97316,
                0xFF8B5CF6, 0xFFEF4444, 0xFF06B6D4, 0xFFEAB308 };
        LinearLayout box = group();
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < colors.length; i++) {
            final int c = colors[i];
            boolean on = accentColor == c;
            View sw = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(c);
            g.setStroke((int) dp(on ? 3f : 1f), on ? textColor() : hairline());
            sw.setBackground(ripple(g, 0x55FFFFFF));
            int size = (int) dp(34f);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMarginStart(i == 0 ? 0 : (int) dp(10f));
            sw.setLayoutParams(lp);
            sw.setClickable(true);
            sw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    accentColor = c;
                    refreshThemeCache();
                    stylePanelHost(true);
                    if (view != null) {
                        view.markStaticDirty();
                        view.invalidate();
                    }
                    saveConfig();
                    buzz();
                    showPanel(SCREEN_SETTINGS);
                }
            });
            row.addView(sw);
        }
        box.addView(row);
        addRow(parent, box, 6f);
        parent.addView(uiOutlineFull("CUSTOM COLOUR...", new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(SCREEN_COLOR); }
        }));
        parent.addView(uiDangerFull("RESET ACCENT", new View.OnClickListener() {
            @Override public void onClick(View v) { resetAccent(); }
        }));
    }

    private void resetAccent() {
        accentColor = 0;
        refreshThemeCache();
        stylePanelHost(true);
        if (view != null) {
            view.markStaticDirty();
            view.invalidate();
        }
        saveConfig();
        Toast.makeText(this, tr("Accent reset to the theme colour"), Toast.LENGTH_SHORT).show();
        showPanel(SCREEN_SETTINGS);
    }

    /* ---- pick a button style by looking at the real glyphs ---------------- */

    private void addStylePicker(LinearLayout parent) {
        int[][] res = {
            { R.drawable.ic_x, R.drawable.ic_y, R.drawable.ic_a, R.drawable.ic_b },
            { R.drawable.xb_x, R.drawable.xb_y, R.drawable.xb_a, R.drawable.xb_b },
            { R.drawable.ps_x, R.drawable.ps_y, R.drawable.ps_a, R.drawable.ps_b }
        };
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < STYLE_NAMES.length; i++) {
            final int style = i;
            boolean on = buttonStyle == i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding((int) dp(8f), (int) dp(11f), (int) dp(8f), (int) dp(9f));
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(on ? blend(accent(), panel(), 0.24f) : surfaceColor());
            gd.setCornerRadius(dp(16f));
            gd.setStroke(on ? 2 : 1, on ? accent() : hairline());
            card.setBackground(ripple(gd, blend(accent(), 0xFFFFFFFF, 0.18f)));

            LinearLayout glyphs = new LinearLayout(this);
            glyphs.setOrientation(LinearLayout.HORIZONTAL);
            glyphs.setGravity(Gravity.CENTER);
            for (int k = 0; k < 4; k++) {
                ImageView iv = new ImageView(this);
                int size = (int) dp(21f);
                LinearLayout.LayoutParams lp =
                        new LinearLayout.LayoutParams(size, size);
                if (k > 0) lp.setMarginStart((int) dp(4f));
                iv.setLayoutParams(lp);
                iv.setImageResource(res[i][k]);
                glyphs.addView(iv);
            }
            card.addView(glyphs);

            TextView name = uiText(STYLE_NAMES[i], dp(11f));
            name.setTextColor(on ? onAccent() : quietText());
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setTypeface(uiFace("sans-serif-medium", true));
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            np.topMargin = (int) dp(8f);
            name.setLayoutParams(np);
            card.addView(name);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) clp.setMarginStart((int) dp(8f));
            card.setLayoutParams(clp);
            card.setClickable(true);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    boolean changed = buttonStyle != style;
                    buttonStyle = style;
                    saveConfig();
                    if (view != null) {
                        view.markStaticDirty();
                        view.invalidate();
                    }
                    buzz();
                    if (changed) republishIdentity();
                    showPanel(SCREEN_SETTINGS);
                }
            });
            row.addView(card);
        }
        addRow(parent, row, 0f);
    }

    private String updateSummary() {
        int st = UpdateBridge.state();
        String ver = UpdateBridge.version();
        if (st == UpdateBridge.ST_CHECKING) return tr("Checking for updates") + "\u2026";
        if (st == UpdateBridge.ST_UP_TO_DATE) return tr("You have the latest version");
        if (st == UpdateBridge.ST_AVAILABLE) {
            return tr("Update available") + (ver.length() > 0 ? ": " + ver : "");
        }
        if (st == UpdateBridge.ST_DOWNLOADING) {
            return tr("Downloading update") + " " + UpdateBridge.progress() + "%";
        }
        if (st == UpdateBridge.ST_INSTALLING) return tr("Installing update") + "\u2026";
        if (st == UpdateBridge.ST_NEED_PERMISSION) {
            return tr("Allow installing unknown apps, then tap again");
        }
        if (st == UpdateBridge.ST_NEED_OVERLAY) {
            return tr("Allow display over other apps, then tap again");
        }
        if (st == UpdateBridge.ST_NEED_UNINSTALL) {
            return tr("Uninstall the old version, then install the downloaded APK");
        }
        if (st == UpdateBridge.ST_FAILED) {
            return tr("Could not check or download the update. Check the internet connection and tap again.");
        }
        return "";
    }

    private void enterSnooze() {
        if (snoozed) return;
        snoozed = true;
        turboOn = false;
        releaseAll();
        applyKeepScreenOn();
        try {
            if (panelView != null) {
                PanelView.SnoozeView sv = panelView.new SnoozeView(this);
                sv.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { wakeFromSnooze(); }
                });
                if (root != null) {
                    root.addView(sv, new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                }
                snoozeView = sv;
            }
        } catch (Throwable ignored) { }
    }

    private void wakeFromSnooze() {
        if (!snoozed) return;
        snoozed = false;
        lastActivityMs = SystemClock.uptimeMillis();
        if (snoozeView != null && root != null) {
            try { root.removeView(snoozeView); } catch (Throwable ignored) { }
        }
        snoozeView = null;
        applyKeepScreenOn();
        applyImmersiveMode();
        if (view != null) view.invalidate();
    }

    /* ---- language -------------------------------------------------------- */

    private View languageRow() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        final int[] picked = { Strings.lang };
        addChoice(wrap, "Language", Strings.NAMES,
                new ChoiceState() {
                    @Override public int get() { return picked[0]; }
                    @Override public void set(int value) { picked[0] = value; }
                }, new Runnable() {
                    @Override public void run() { setLanguage(Strings.codeOf(picked[0])); }
                });
        addRow(wrap, uiHint("The whole app flips to right-to-left in Arabic, including this "
                + "drawer, the settings arrows and the pad menu button."), 0f);
        return wrap;
    }

    private void setLanguage(String code) {
        if (code.equals(prefs.getString("lang", "en"))) return;
        prefs.edit().putString("lang", code).apply();
        recreate();
    }

    private boolean bluetoothPermissionsGranted() {
        if (Build.VERSION.SDK_INT < 31) return true;
        return checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE)
                == PackageManager.PERMISSION_GRANTED;
    }

    /* ---- about ----------------------------------------------------------- */

    private void infoRow(LinearLayout parent, String label, String value) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight((int) dp(46f));
        r.setPadding((int) dp(2f), (int) dp(4f), (int) dp(2f), (int) dp(4f));
        TextView l = uiLabel(label);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.addView(l);
        TextView v = uiValue(value);
        v.setMaxLines(2);
        r.addView(v);
        parent.addView(r);
    }


    /* ---- saved devices: favourite, block, remove ------------------------- */

    private java.util.Set<String> prefsSet(String key) {
        java.util.LinkedHashSet<String> set = new java.util.LinkedHashSet<>();
        String raw = prefs.getString(key, "");
        for (String part : raw.split(",")) {
            String v = part.trim();
            if (v.length() > 0) set.add(v);
        }
        return set;
    }

    private void savePrefsSet(String key, java.util.Set<String> set) {
        StringBuilder sb = new StringBuilder();
        for (String v : set) {
            if (sb.length() > 0) sb.append(',');
            sb.append(v);
        }
        prefs.edit().putString(key, sb.toString()).apply();
    }

    private java.util.Set<String> favoriteHosts() { return prefsSet("favhosts"); }
    private java.util.Set<String> bannedHosts() { return prefsSet("bannedhosts"); }

    /** Paired PCs, phones and peripherals only. A headset is not a host. */
    private java.util.List<BluetoothDevice> bondedHosts() {
        java.util.ArrayList<BluetoothDevice> out = new java.util.ArrayList<>();
        try {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null) return out;
            Set<BluetoothDevice> bonded = a.getBondedDevices();
            if (bonded == null) return out;
            for (BluetoothDevice d : bonded) {
                if (d == null) continue;
                android.bluetooth.BluetoothClass cls = d.getBluetoothClass();
                if (cls == null) continue;
                int major = cls.getMajorDeviceClass();
                if (major == android.bluetooth.BluetoothClass.Device.Major.COMPUTER
                        || major == android.bluetooth.BluetoothClass.Device.Major.PHONE
                        || major == android.bluetooth.BluetoothClass.Device.Major.PERIPHERAL) {
                    out.add(d);
                }
            }
        } catch (Throwable ignored) { }
        return out;
    }

    private String deviceSummary() {
        int n = bondedHosts().size();
        if (n == 0) return tr("None yet");
        return n + " " + tr(n == 1 ? "device" : "devices");
    }

    private void removeBond(BluetoothDevice d) {
        try {
            java.lang.reflect.Method m = d.getClass().getMethod("removeBond");
            m.invoke(d);
        } catch (Throwable ignored) { }
    }

    private void buildDevicesPanel() {
        LinearLayout c = card();
        float mm = uiMm();
        c.addView(uiTitle("SAVED DEVICES", mm * 0.030f));
        c.addView(uiSub(tr("Tap a device to connect. The star makes it the favourite. Block stops auto-connect."),
                mm * 0.0165f));

        java.util.List<BluetoothDevice> devices = bondedHosts();
        section(c, "Devices");
        if (devices.isEmpty()) {
            addRow(c, uiHint(tr("No saved devices yet. Pair one and it appears here.")), 8f);
        }
        for (BluetoothDevice d : devices) {
            c.addView(deviceCard(d));
            addGap(c, 8f);
        }
        c.addView(uiAction(tr("PAIR A NEW DEVICE"), new View.OnClickListener() {
            @Override public void onClick(View v) { startPairingMode(); }
        }));
        addRow(c, uiHint(tr("Blocked devices never connect again until you unblock them.")), 0f);

        section(c, "Exit");
        c.addView(uiOutlineFull("BACK", new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(SCREEN_MENU); }
        }));
        attachPanel(c);
    }

    private View deviceCard(final BluetoothDevice d) {
        final String addr;
        try { addr = d.getAddress(); } catch (Throwable t) { return new View(this); }
        boolean connected = host != null && addr.equals(host.getAddress());
        boolean favorite = favoriteHosts().contains(addr);
        boolean banned = bannedHosts().contains(addr);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding((int) dp(14f), (int) dp(12f), (int) dp(12f), (int) dp(10f));
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(surfaceColor());
        gd.setCornerRadius(dp(18f));
        gd.setStroke(connected ? 2 : 1,
                connected ? accent() : banned ? 0x66FF7B72 : hairline());
        card.setBackground(gd);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = uiLabel(safeName(d));
        name.setTextColor(banned ? blend(textColor(), bg(), 0.55f) : textColor());
        name.setTypeface(uiFace("sans-serif-medium", true));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(name);

        TextView state = uiText(connected ? "Connected" : banned ? "Blocked"
                : favorite ? "Favorite" : "Saved", dp(11f));
        state.setTextColor(connected ? statusConnectedColor()
                : banned ? 0xFFFF8A80 : favorite ? accentBright() : quietText());
        state.setTypeface(uiFace("sans-serif-medium", true));
        state.setSingleLine(true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.leftMargin = (int) dp(8f);
        state.setLayoutParams(sp);
        head.addView(state);
        card.addView(head);

        TextView sub = uiText(tr(hostKind(d)) + "  \u00B7  " + addr, dp(11f));
        sub.setTextColor(quietText());
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subp.topMargin = (int) dp(3f);
        sub.setLayoutParams(subp);
        card.addView(sub);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ap.topMargin = (int) dp(9f);
        actions.setLayoutParams(ap);

        View star = iconButton(R.drawable.ic_star, "Favorite", new Runnable() {
            @Override public void run() {
                java.util.Set<String> set = favoriteHosts();
                if (!set.remove(addr)) set.add(addr);
                savePrefsSet("favhosts", set);
                buzz();
                showPanel(SCREEN_DEVICES);
            }
        });
        if (favorite) ((ImageView) star).setColorFilter(accent(), PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams slp = (LinearLayout.LayoutParams) star.getLayoutParams();
        slp.rightMargin = (int) dp(8f);
        actions.addView(star);

        View block = iconButton(R.drawable.ic_block, "Block", new Runnable() {
            @Override public void run() {
                java.util.Set<String> set = bannedHosts();
                if (!set.remove(addr)) {
                    set.add(addr);
                    if (host != null && addr.equals(host.getAddress())) {
                        try { if (hid != null) hid.disconnect(host); } catch (Throwable ignored) { }
                        host = null;
                        sendHost = null;
                    }
                }
                savePrefsSet("bannedhosts", set);
                buzz();
                showPanel(SCREEN_DEVICES);
            }
        });
        if (banned) ((ImageView) block).setColorFilter(0xFFFF8A80, PorterDuff.Mode.SRC_IN);
        LinearLayout.LayoutParams blp = (LinearLayout.LayoutParams) block.getLayoutParams();
        blp.rightMargin = (int) dp(8f);
        actions.addView(block);

        View trash = iconButton(R.drawable.ic_trash, "Remove", new Runnable() {
            @Override public void run() {
                if (host != null && addr.equals(host.getAddress())) {
                    try { if (hid != null) hid.disconnect(host); } catch (Throwable ignored) { }
                    host = null;
                    sendHost = null;
                }
                removeBond(d);
                java.util.Set<String> fav = favoriteHosts();
                fav.remove(addr);
                savePrefsSet("favhosts", fav);
                java.util.Set<String> ban = bannedHosts();
                ban.remove(addr);
                savePrefsSet("bannedhosts", ban);
                if (addr.equals(prefs.getString("host", ""))) {
                    prefs.edit().remove("host").remove("hostname").apply();
                    lastHostName = "";
                }
                buzz();
                showPanel(SCREEN_DEVICES);
            }
        });
        actions.addView(trash);

        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        actions.addView(gap);

        Button connect = uiOutlineAction(connected ? tr("DISCONNECT") : tr("CONNECT"),
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (host != null && addr.equals(host.getAddress())) {
                    try { if (hid != null) hid.disconnect(host); } catch (Throwable ignored) { }
                    host = null;
                    sendHost = null;
                    setStatus("Disconnected");
                } else if (hid != null && registered) {
                    try {
                        if (hid.connect(d)) {
                            autoConnectEnabled = true;
                            armConnectWatchdog();
                            setStatus("Connecting to " + safeName(d) + "...");
                        }
                    } catch (Throwable ignored) { }
                } else {
                    setStatus("HID is not ready yet");
                }
                showPanel(SCREEN_DEVICES);
            }
        });
        connect.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, dp(12.5f));
        connect.setMinHeight((int) dp(38f));
        connect.setMinimumHeight((int) dp(38f));
        connect.setMinWidth((int) dp(104f));
        connect.setMinimumWidth((int) dp(104f));
        connect.setPadding((int) dp(14f), 0, (int) dp(14f), 0);
        actions.addView(connect);
        card.addView(actions);
        return card;
    }

    private void buildAboutPanel() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) dp(18f);
        c.setPadding(pad, (int) dp(12f), pad, (int) dp(22f));
        c.addView(pageHead(tr("About Controlatron"),
                tr("A phone turned into a real Bluetooth gamepad."), true));
        addGap(c, 16f);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable hg = new GradientDrawable();
        hg.setColor(surfaceColor());
        hg.setCornerRadius(dp(22f));
        hg.setStroke(1, hairline());
        hero.setBackground(hg);
        hero.setPadding((int) dp(16f), (int) dp(16f), (int) dp(16f), (int) dp(16f));

        ImageView icon = new ImageView(this);
        int is = (int) dp(56f);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(is, is);
        ip.rightMargin = (int) dp(14f);
        icon.setLayoutParams(ip);
        icon.setImageResource(R.drawable.app_icon);
        icon.setBackground(ripple(new GradientDrawable(), 0x00000000));
        icon.setClipToOutline(true);
        GradientDrawable ib = new GradientDrawable();
        ib.setCornerRadius(dp(16f));
        ib.setColor(blend(panel(), 0xFFFFFFFF, 0.06f));
        icon.setBackground(ib);
        icon.setClipToOutline(true);
        hero.addView(icon);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView brand = uiText("Controlatron", dp(21f));
        brand.setTypeface(uiFace("sans-serif-black", true));
        brand.setTextColor(textColor());
        texts.addView(brand);
        TextView ver = uiText("9.18-Java   \u00B7   build 41   \u00B7   xoventic", dp(12f));
        ver.setTextColor(quietText());
        texts.addView(ver);
        hero.addView(texts);
        addRow(c, hero, 12f);

        section(c, "Details");
        LinearLayout d = group();
        infoRow(d, tr("Developer"), "Xoventic");
        divider(d);
        infoRow(d, tr("Version"), "9.23-Java  (46)");
        divider(d);
        infoRow(d, tr("Device"), Build.MANUFACTURER + " " + Build.MODEL);
        divider(d);
        infoRow(d, tr("Android"), Build.VERSION.RELEASE
                + "  (API " + Build.VERSION.SDK_INT + ")");
        divider(d);
        infoRow(d, tr("Native core"), NativeCore.AVAILABLE
                ? "Rust " + NativeCore.VERSION : "Java");
        divider(d);
        infoRow(d, tr("Report"), "7 bytes  \u00B7  id 1");
        addRow(c, d, 10f);

        section(c, "Privacy");
        addRow(c, uiHint(tr("No internet permission. No ads. No tracking.")), 6f);
        addRow(c, uiHint(tr("Protocol: Bluetooth HID gamepad, 7-byte report id 1.")), 12f);

        section(c, "Security");
        addRow(c, uiHint(tr("Checks the installed file: signing certificate, installer and "
                + "debug flag. A changed certificate means the app was rebuilt by someone else.")), 8f);
        c.addView(uiAction("SECURITY CHECK", new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this)
                    .setTitle(tr("Security check"))
                    .setMessage(securityReport())
                    .setPositiveButton(tr("OK"), null)
                    .show();
            }
        }));

        TextView made = uiText(tr("Made by Xoventic"), dp(12f));
        made.setGravity(Gravity.CENTER);
        made.setTextColor(blend(textColor(), bg(), 0.48f));
        c.addView(made);
        attachPanel(c);
    }

    /** A different signing key means someone else rebuilt this app. The pin
        is set on the first launch and never leaves the phone. */
    private void checkCopyIntegrity() {
        try {
            android.content.pm.PackageInfo pi = getPackageManager()
                    .getPackageInfo(getPackageName(),
                            android.content.pm.PackageManager.GET_SIGNATURES);
            if (pi.signatures == null || pi.signatures.length == 0) return;
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(pi.signatures[0].toByteArray());
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 8; i++) h.append(String.format("%02x", d[i]));
            String hex = h.toString();
            String pin = prefs.getString("sigpin", "");
            if (pin.length() == 0) {
                prefs.edit().putString("sigpin", hex).apply();
            } else if (!pin.equals(hex)) {
                new AlertDialog.Builder(this)
                        .setTitle(tr("Security check"))
                        .setMessage(tr("This copy is signed with a different key. "
                                + "It was not built by Xoventic."))
                        .setPositiveButton(tr("OK"), null)
                        .show();
            }
        } catch (Throwable ignored) { }
    }

    /** Real, local tamper check: the APK signature is pinned on first run. */
    private String securityReport() {
        StringBuilder sb = new StringBuilder();
        try {
            android.content.pm.PackageInfo pi = getPackageManager()
                    .getPackageInfo(getPackageName(), android.content.pm.PackageManager.GET_SIGNATURES);
            String hex = "unknown";
            if (pi.signatures != null && pi.signatures.length > 0) {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                byte[] d = md.digest(pi.signatures[0].toByteArray());
                StringBuilder h = new StringBuilder();
                for (int i = 0; i < 8; i++) h.append(String.format("%02x", d[i]));
                hex = h.toString();
            }
            sb.append(tr("Signature")).append(": ").append(hex).append("\n");
            String pin = prefs.getString("sigpin", "");
            if (pin.length() == 0) {
                prefs.edit().putString("sigpin", hex).apply();
                sb.append(tr("Status")).append(": ").append(tr("pinned now, no change")).append("\n");
            } else if (pin.equals(hex)) {
                sb.append(tr("Status")).append(": ").append(tr("signature unchanged")).append("\n");
            } else {
                sb.append(tr("Status")).append(": ").append(tr("SIGNATURE CHANGED")).append("\n");
            }
            boolean debuggable = (getApplicationInfo().flags
                    & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            sb.append(tr("Debug build")).append(": ").append(debuggable ? tr("yes") : tr("no"))
                    .append("\n");
            sb.append(tr("Installer")).append(": ");
            try {
                sb.append(getPackageManager().getInstallSourceInfo(getPackageName())
                        .getInstallingPackageName());
            } catch (Throwable t) {
                sb.append("-");
            }
            sb.append("\n").append(tr("Package")).append(": ").append(getPackageName())
                    .append("\n").append(tr("Version")).append(": ")
                    .append(pi.versionName).append("  (").append(pi.versionCode).append(")");
            sb.append("\n").append(tr("Config seal")).append(": ")
                    .append(configTampered ? tr("CHANGED - layout reset") : tr("intact"));
            sb.append("\n").append(tr("Debugger")).append(": ")
                    .append(android.os.Debug.isDebuggerConnected() ? tr("yes") : tr("no"));
            sb.append("\n").append(tr("Root files")).append(": ")
                    .append(rootFilesFound() ? tr("found") : tr("not found"));
            sb.append("\n").append(tr("Secure window")).append(": ")
                    .append(secureWindow ? tr("on") : tr("off"));
        } catch (Throwable t) {
            sb.append(tr("Check failed")).append(": ").append(t.getClass().getSimpleName());
        }
        return sb.toString();
    }

    /** Best-effort local root check: package-private apps cannot see much, but
        the common su binaries are world-readable paths. */
    private boolean rootFilesFound() {
        String[] paths = { "/system/bin/su", "/system/xbin/su", "/sbin/su",
                "/data/local/bin/su", "/data/local/xbin/su", "/su/bin/su",
                "/system/app/Superuser.apk", "/system/app/Magisk.apk" };
        for (String p : paths) {
            try {
                if (new File(p).exists()) return true;
            } catch (Throwable ignored) { }
        }
        return false;
    }

    /* ---- first run: splash, then the tutorial ---------------------------- */

    private void showFirstRun() {
        /* v8.0: the splash is the app's face, so it opens every launch, in the
           current theme, language and font. Only the tutorial is first-run. */
        final boolean firstRun = !prefs.getBoolean("seen_intro", false);
        if (!showSplash && panelView != null) {
            if (firstRun) panelView.openTutorial();
            return;
        }
        final SplashView splash = new SplashView(this, bg(), bgBottom(), accent(),
                Strings.arabic, 0x5EED);
        splash.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(splash);
        splash.play(new Runnable() {
            @Override public void run() {
                try { root.removeView(splash); } catch (Throwable ignored) { }
                if (firstRun && panelView != null) panelView.openTutorial();
            }
        });
    }

    private void showTutorial(final int step) {
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if ("tutorial".equals(root.getChildAt(i).getTag())) root.removeViewAt(i);
        }
        final String[][] pages = {
            { "Welcome", "This phone is now a gamepad." },
            { "Play", "The pad fills the screen. The round MENU button opens this drawer." },
            { "Pair", "Tap PAIR A PC, then add the pad in Windows, Android or Linux Bluetooth." },
            { "Make it yours", "8 themes, a photo background, 11 languages, and a grid to align the buttons." }
        };
        final int last = pages.length - 1;

        FrameLayout layer = new FrameLayout(this);
        layer.setTag("tutorial");
        layer.setBackgroundColor(0xE6000000);
        layer.setClickable(true);
        root.addView(layer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding((int) dp(20f), (int) dp(18f), (int) dp(20f), (int) dp(16f));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { blend(panel(), 0xFFFFFFFF, 0.09f), blend(panel(), 0xFF000000, 0.16f) });
        cg.setCornerRadius(dp(26f));
        cg.setStroke(1, blend(accent(), 0xFFFFFFFF, 0.18f));
        card.setBackground(cg);
        card.setElevation(dp(8f));
        card.setClickable(true);

        TextView count = uiText((step + 1) + " / " + pages.length, dp(11f));
        count.setTextColor(accent());
        count.setLetterSpacing(Strings.arabic ? 0f : 0.14f);
        count.setTypeface(uiFace("sans-serif-medium", true));
        card.addView(count);

        TextView title = uiText(pages[step][0], dp(24f));
        title.setTextColor(textColor());
        title.setTypeface(uiFace("sans-serif-black", true));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.topMargin = (int) dp(6f);
        title.setLayoutParams(tp);
        card.addView(title);

        TextView body = uiText(pages[step][1], dp(14f));
        body.setTextColor(quietText());
        body.setLineSpacing(dp(5f), 1f);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = (int) dp(10f);
        bp.bottomMargin = (int) dp(16f);
        body.setLayoutParams(bp);
        card.addView(body);

        LinearLayout dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < pages.length; i++) {
            View dot = new View(this);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(i == step ? accent() : blend(textColor(), bg(), 0.72f));
            dot.setBackground(dg);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(
                    (int) dp(i == step ? 18f : 7f), (int) dp(7f));
            if (i > 0) dp2.leftMargin = (int) dp(5f);
            dot.setLayoutParams(dp2);
            dots.addView(dot);
        }
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.bottomMargin = (int) dp(16f);
        dots.setLayoutParams(dlp);
        card.addView(dots);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button skip = uiOutlineAction(tr("SKIP"), new View.OnClickListener() {
            @Override public void onClick(View v) { finishTutorial(); }
        });
        Button next = uiButton(tr(last == step ? "START" : "NEXT"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (step >= last) finishTutorial();
                else showTutorial(step + 1);
            }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                0, (int) dp(46f), 0.8f);
        sp.rightMargin = (int) dp(8f);
        skip.setLayoutParams(sp);
        next.setLayoutParams(new LinearLayout.LayoutParams(
                0, (int) dp(46f), 1.2f));
        actions.addView(skip);
        actions.addView(next);
        card.addView(actions);

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                Math.min((int) dp(380f), (int) (getResources().getDisplayMetrics().widthPixels * 0.86f)),
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        layer.addView(card, clp);
    }

    private void finishTutorial() {
        for (int i = root.getChildCount() - 1; i >= 0; i--) {
            if ("tutorial".equals(root.getChildAt(i).getTag())) root.removeViewAt(i);
        }
        prefs.edit().putBoolean("seen_intro", true).apply();
        requestPermissionsIfNeeded();
    }

    /** The five finished themes as full-width rows: swatch, name, tick. */
    private void addThemeGrid(LinearLayout parent) {
        LinearLayout box = group();
        for (int i = 0; i < THEME_NAMES.length; i++) {
            final int idx = i;
            boolean on = themeIndex == idx;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight((int) dp(52f));
            row.setPadding((int) dp(6f), (int) dp(5f), (int) dp(6f), (int) dp(5f));

            View dot = new View(this);
            GradientDrawable dg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[] { THEME_BG[idx], THEME_BG2[idx] });
            dg.setShape(GradientDrawable.OVAL);
            dg.setStroke(2, THEME_ACCENT[idx]);
            dot.setBackground(dg);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    (int) dp(26f), (int) dp(26f));
            dlp.setMarginEnd((int) dp(12f));
            dot.setLayoutParams(dlp);
            row.addView(dot);

            TextView t = uiText(THEME_NAMES[idx], dp(14.5f));
            t.setTextColor(on ? onAccent() : blend(textColor(), bg(), 0.10f));
            t.setTypeface(uiFace("sans-serif-medium", on));
            t.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(t);

            TextView tick = uiText(on ? "\u2713" : "", dp(16f));
            tick.setTextColor(on ? onAccent() : accent());
            tick.setTypeface(uiFace("sans-serif-medium", true));
            row.addView(tick);

            GradientDrawable rbg = new GradientDrawable();
            rbg.setColor(on ? blend(accent(), panel(), 0.16f) : Color.TRANSPARENT);
            rbg.setCornerRadius(dp(12f));
            row.setBackground(ripple(rbg, blend(accent(), 0xFFFFFFFF, 0.16f)));
            row.setClickable(true);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { applyTheme(idx); }
            });
            box.addView(row);
            if (i < THEME_NAMES.length - 1) divider(box);
        }
        addRow(parent, box, 8f);
    }

    private void applyTheme(int idx) {
        themeIndex = Math.max(0, Math.min(THEME_NAMES.length - 1, idx));
        refreshThemeCache();
        if (view != null) {
            view.markStaticDirty();
            view.invalidate();
        }
        styleEditBar();
        saveConfig();
        startThemeAnim();
        showPanel(SCREEN_SETTINGS);
    }

    /** Test vibration sits here so the settings layout stays easy to read. */
    private void testVibration() {
        if (vibrator == null) {
            setStatus("This phone reported no vibrator.");
            return;
        }
        try {
            int a = hapticLevel == 0 ? 95 : hapticLevel == 1 ? 170 : 235;
            a = clampInt(a * hapticPct / 100, 10, 255);
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createWaveform(
                        new long[] { 0, 45, 70, 45 }, new int[] { 0, a, 0, a }, -1));
            } else {
                vibrator.vibrate(new long[] { 0, 45, 70, 45 }, -1);
            }
        } catch (Throwable ignored) { }
    }

    /** The second phone is a Bluetooth HID *host* (Android has one built in),
        so the pad it pairs with is a normal gamepad, exactly like on a PC.
        There is no companion app on the other side. */
    private void buildLinkPanel() {
        LinearLayout c = card();
        float mm = uiMm();
        c.addView(uiTitle("LINK TO PHONE", mm * 0.030f));
        c.addView(uiSub("This phone is the controller. The other phone is the host, "
                + "exactly like a PC over Bluetooth.", mm * 0.0165f));
        c.addView(uiOutlineFull(tr("BACK") + "  \u203A", new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(SCREEN_MENU); }
        }));

        section(c, "Status");
        LinearLayout st = card();
        boolean linked = host != null;
        st.addView(uiTitle(linked ? "CONNECTED" : "WAITING FOR A HOST", mm * 0.0235f));
        st.addView(uiSub(bluetoothSummary(), mm * 0.0155f));
        c.addView(st);

        section(c, "Pair it with the other phone");
        c.addView(uiSub("1.  " + tr("On the other phone open Settings > Bluetooth.") + "\n"
                + "2.  " + tr("Pair the pad") + " \"" + padName + "\" - "
                + tr("Android lists it as a gamepad, not as a headset or speaker.") + "\n"
                + "3.  " + tr("Keep this app in front while pairing, then start the game.") + "\n\n"
                + tr("The second phone needs no app, no cable and no PC. Anything it can do with a Bluetooth controller, it can do with this phone."),
                mm * 0.017f));
        c.addView(uiAction("MAKE DISCOVERABLE (5 MIN)", new View.OnClickListener() {
            @Override public void onClick(View v) { startPhonePairing(); }
        }));
        c.addView(uiOutlineFull("OPEN BLUETOOTH SETTINGS", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)); }
                catch (Exception ignored) { }
            }
        }));
        if (host != null) {
            c.addView(uiDangerFull("DISCONNECT THIS HOST", new View.OnClickListener() {
                @Override public void onClick(View v) { forgetHost(); showPanel(SCREEN_LINK); }
            }));
        }

        section(c, "Honest limits");
        c.addView(uiSub("The game must read controllers. Touch-only mobile games will not "
                + "see this pad - they need screen-touch mapping, which is a different "
                + "mechanism and is not part of this build.\n\n"
                + "If the other phone finds the pad but the game ignores it, the game is "
                + "touch-only: check its controller support first, not the pad.", mm * 0.0155f));
        attachPanel(c);
    }

    private void startPhonePairing() {
        permissionsDenied = false;
        autoConnectEnabled = true;
        prefs.edit().putBoolean("autoconnect", true).apply();
        trySetAdapterName();
        discoverableAsked = false;
        makeDiscoverableSilently();
        setStatus("Discoverable as '" + padName + "' for 5 minutes");
        new AlertDialog.Builder(this)
                .setTitle(tr("Pair with another phone"))
                .setMessage("1.  " + tr("Second phone: Settings > Bluetooth.") + "\n"
                        + "2.  " + tr("Add device, choose") + " \"" + padName + "\".\n"
                        + "3.  " + tr("Keep Controlatron in front while pairing.") + "\n\n"
                        + tr("It appears under gamepads. Games with controller support pick it up automatically - no app on the second phone."))
                .setPositiveButton(tr("OK"), null)
                .show();
    }

    private void reconnectNow() {
        autoConnectEnabled = true;
        prefs.edit().putBoolean("autoconnect", true).apply();
        if (registered) {
            autoConnect();
            setStatus("Looking for the last host...");
        } else {
            initStarted = false;
            registered = false;
            setStatus("Re-opening Bluetooth HID...");
            initBluetooth();
        }
    }

    /** A generic Bluetooth HID pad is DirectInput to Windows. Silksong reads
        that directly; MK1 is XInput-only, so Steam Input has to be the bridge.
        These are the exact clicks, kept in the app so they are not lost. */
    private void showSteamHelp() {
        String msg = tr("1.  Pair the pad (PAIR). Windows lists it as \"Controlatron\".") + "\n\n"
                + tr("2.  Steam  >  Settings  >  Controller  >  enable \"Generic Gamepad Configuration Support\" and \"Xbox Configuration Support\".") + "\n\n"
                + tr("3.  Same page  >  Test controller. Move a stick / press A. If nothing lights up, open Steam in Big Picture, Controller settings, and map the axes and buttons once - Steam then presents an Xbox 360 pad to games.") + "\n\n"
                + tr("4.  Library  >  Mortal Kombat 1  >  Properties  >  Controller  >  \"Enable Steam Input\". Without this MK1 ignores every HID gamepad.") + "\n\n"
                + tr("5.  Connect the pad first, then launch MK1.") + "\n\n"
                + tr("Why Silksong worked: it reads the pad itself (DirectInput), so it never needed Steam in the middle.");
        /* The steps are longer than a dialog on a phone in landscape, so the
           text scrolls instead of being cut off mid-sentence. */
        android.widget.TextView body = new android.widget.TextView(this);
        int pad = (int) (uiMm() * 0.018f);
        body.setPadding(pad, pad, pad, pad);
        body.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, uiMm() * 0.0185f);
        body.setText(msg);
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.addView(body);
        new android.app.AlertDialog.Builder(this)
                .setTitle(tr("Steam / MK1 setup"))
                .setView(sc)
                .setPositiveButton(tr("GOT IT"), null)
                .show();
    }

    private void buildColorPanel() {
        LinearLayout c = card();
        float mm = uiMm();

        /* Open where the user actually is, not at a fixed blue. */
        float[] seed = new float[3];
        Color.colorToHSV(accent(), seed);
        nativeH = seed[0] / 360f;
        nativeS = seed[1];
        nativeV = seed[2];

        c.addView(uiTitle("PICK AN ACCENT", mm * 0.030f));
        c.addView(uiSub("Starts from the current accent. Apply to save.", mm * 0.017f));

        section(c, "Preview");
        final View preview = new View(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (mm * 0.11f)));
        final GradientDrawable pv = new GradientDrawable();
        pv.setColor(Color.HSVToColor(new float[] { nativeH * 360f, nativeS, nativeV }));
        pv.setCornerRadius(mm * 0.016f);
        pv.setStroke(2, accent());
        preview.setBackground(pv);
        c.addView(preview);

        final TextView readout = uiText("", dp(12.5f));
        readout.setTextColor(switchOn());
        readout.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = (int) (mm * 0.006f);
        readout.setLayoutParams(rp);
        updateColorReadout(readout, pv);
        c.addView(readout);

        section(c, "Channels");
        SeekBar hs = new SeekBar(this);
        hs.setMax(360);
        hs.setProgress((int) (nativeH * 360f));
        hs.setOnSeekBarChangeListener(seek(readout, pv, 0));
        styleSeek(hs);
        c.addView(uiRow("Hue", hs));

        SeekBar ss = new SeekBar(this);
        ss.setMax(100);
        ss.setProgress((int) (nativeS * 100f));
        ss.setOnSeekBarChangeListener(seek(readout, pv, 1));
        styleSeek(ss);
        c.addView(uiRow("Saturation", ss));

        SeekBar vs = new SeekBar(this);
        vs.setMax(100);
        vs.setProgress((int) (nativeV * 100f));
        vs.setOnSeekBarChangeListener(seek(readout, pv, 2));
        styleSeek(vs);
        c.addView(uiRow("Brightness", vs));

        section(c, "Apply");
        c.addView(uiAction("APPLY COLOUR", new View.OnClickListener() {
            @Override public void onClick(View v) {
                /* The picker used to jump the theme to the last entry, which
                   replaced Daylight with a flat colour. Now it only overrides
                   the accent and the gradient stays. */
                accentColor = Color.HSVToColor(new float[] { nativeH * 360f, nativeS, nativeV });
                refreshThemeCache();
                view.markStaticDirty();
                saveConfig();
                stylePanelHost(true);
                styleEditBar();
                showPanel(SCREEN_SETTINGS);
            }
        }));
        c.addView(uiOutlineFull("BACK TO SETTINGS", new View.OnClickListener() {
            @Override public void onClick(View v) { showPanel(SCREEN_SETTINGS); }
        }));
        attachPanel(c);
    }

    private String hexColor(int c) {
        return String.format(Locale.US, "#%06X", 0xFFFFFF & c);
    }

    private void updateColorReadout(TextView label, GradientDrawable preview) {
        int c = Color.HSVToColor(new float[] { nativeH * 360f, nativeS, nativeV });
        if (preview != null) preview.setColor(c);
        if (label != null) {
            label.setText(tr("Hue") + " " + Math.round(nativeH * 360f) + "°   "
                    + tr("Saturation") + " " + Math.round(nativeS * 100f) + "%   "
                    + tr("Brightness") + " " + Math.round(nativeV * 100f) + "%   "
                    + hexColor(c));
        }
    }

    /** Shared seek listener for the native colour picker. */
    private SeekBar.OnSeekBarChangeListener seek(final TextView readout,
                                                  final GradientDrawable preview,
                                                  final int which) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (which == 0) nativeH = progress / 360f;
                else if (which == 1) nativeS = progress / 100f;
                else nativeV = progress / 100f;
                updateColorReadout(readout, preview);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        };
    }

    /** Last line of defence: if no finger owns anything but the report is not
        neutral, force a neutral report. Catches missed UP events forever. */
    private final Runnable safetyTick = new Runnable() {
        @Override public void run() {
            try {
                if (view != null && view.hasNoPointers()) {
                    boolean dirty;
                    synchronized (reportLock) {
                        dirty = lx != 0f || ly != 0f || rx != 0f || ry != 0f
                            || hat != 8 || buttonBits != 0;
                    }
                    if (dirty) releaseAll();
                }
                /* Heartbeat: keeps the host in sync and lets the Windows shim
                   detect a dropped Bluetooth link instead of latching input. */
                if (host != null) send();
                if (overlay != null && overlay.getVisibility() == View.VISIBLE) refreshMenuText();
            } catch (Throwable ignored) { }
            handler.postDelayed(this, 700);
        }
    };

    /* ---- named layout profiles ------------------------------------------ */
    private void pput(JSONObject o, String key, Object value) {
        try { o.put(key, value); } catch (Exception ignored) { }
    }

    private void parseProfiles(String raw, JSONArray out) throws Exception {
        JSONArray saved = new JSONArray(raw);
        for (int i = 0; i < saved.length(); i++) {
            JSONObject o = saved.optJSONObject(i);
            if (o != null && o.optString("name", "").length() > 0) out.put(o);
        }
    }

    private JSONArray readProfiles() {
        JSONArray a = new JSONArray();
        String raw = prefs.getString("profiles_v1", "");
        if (raw.length() > 0) {
            try {
                parseProfiles(raw, a);
            } catch (Exception broken) {
                /* Never destroy a user's profiles silently: keep the broken
                   payload and try the previous good snapshot. */
                prefs.edit().putString("profiles_v1_corrupt", raw).apply();
                String previous = prefs.getString("profiles_v1_prev", "");
                if (previous.length() > 0 && !previous.equals(raw)) {
                    try {
                        parseProfiles(previous, a);
                        prefs.edit().putString("profiles_v1", previous).apply();
                    } catch (Exception ignored) { }
                }
            }
        }
        /* First run: seed the Default profile from the current settings. */
        if (a.length() == 0) a.put(snapshotProfile("Default"));
        return a;
    }

    private void writeProfiles(JSONArray a) {
        String next = a.toString();
        String old = prefs.getString("profiles_v1", "");
        SharedPreferences.Editor e = prefs.edit();
        if (old.length() > 0 && !old.equals(next)) e.putString("profiles_v1_prev", old);
        e.putString("profiles_v1", next).apply();
    }

    private int profileIndex(JSONArray a, String name) {
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && name.equals(o.optString("name", ""))) return i;
        }
        return -1;
    }

    /** A profile is a full snapshot of the pad layout + feel/style settings.
        Bluetooth identity and the paired host are deliberately NOT included. */
    private JSONObject snapshotProfile(String name) {
        JSONObject o = new JSONObject();
        pput(o, "name", name);
        pput(o, "pver", 4);
        pput(o, "ui", uiScalePct);
        pput(o, "stick", stickScalePct);
        pput(o, "button", buttonPct);
        pput(o, "dead", deadzonePct);
        pput(o, "curve", curve);
        pput(o, "padstyle", buttonStyle);
        pput(o, "stickrange", stickRangePct);
        pput(o, "floatingstick", floatingStick);
        pput(o, "labels", showLabels);
        pput(o, "invertx", invertX);
        pput(o, "invert", invertY);
        pput(o, "haptics", hapticsOn);
        pput(o, "haptics_level", hapticLevel);
        pput(o, "rumble", rumbleOn);
        pput(o, "latency", showLatency);
        pput(o, "reportrate", reportRateIndex);
        pput(o, "theme", themeIndex);
        pput(o, "custombg", customBg);
        pput(o, "accent", accentColor);
        pput(o, "menuscale", menuScalePct);
        pput(o, "padtitle", padTitle);
        pput(o, "edgeglow", edgeGlowOn);
        pput(o, "stickstyle", stickStyleOverride);
        pput(o, "settingszoom", settingsZoomPct);
        for (int i = 1; i <= C_CAPTURE; i++) {
            if (!Float.isNaN(customPos[i][0])) pput(o, "px" + i, customPos[i][0]);
            if (!Float.isNaN(customPos[i][1])) pput(o, "py" + i, customPos[i][1]);
            if (customScale[i] != 1f) pput(o, "ps" + i, customScale[i]);
        }
        return o;
    }

    private void applyProfile(JSONObject o) {
        if (o == null) return;
        uiScalePct = snapStep(clampInt(o.optInt("ui", uiScalePct), 70, 140), 70, 5);
        stickScalePct = snapStep(clampInt(o.optInt("stick", stickScalePct), 70, 140), 70, 5);
        buttonPct = snapStep(clampInt(o.optInt("button", buttonPct), 80, 170), 80, 5);
        deadzonePct = snapStep(clampInt(o.optInt("dead", deadzonePct), 0, 30), 0, 1);
        curve = clampInt(o.optInt("curve", curve), 0, CURVE_NAMES.length - 1);
        buttonStyle = clampInt(o.optInt("padstyle", buttonStyle), 0, STYLE_NAMES.length - 1);
        stickRangePct = snapStep(clampInt(o.optInt("stickrange", stickRangePct), 80, 120), 80, 10);
        floatingStick = o.optBoolean("floatingstick", floatingStick);
        showLabels = o.optBoolean("labels", showLabels);
        invertX = o.optBoolean("invertx", invertX);
        invertY = o.optBoolean("invert", invertY);
        hapticsOn = o.optBoolean("haptics", hapticsOn);
        hapticLevel = clampInt(o.optInt("haptics_level", hapticLevel), 0, 2);
        rumbleOn = o.optBoolean("rumble", rumbleOn);
        showLatency = o.optBoolean("latency", showLatency);
        reportRateIndex = clampInt(o.optInt("reportrate", reportRateIndex), 0, REPORT_RATE_MS.length - 1);
        int savedTheme = o.optInt("theme", themeIndex);
        if (!o.has("pver") && savedTheme == 8) savedTheme = THEME_NAMES.length - 1;
        themeIndex = clampInt(savedTheme, 0, THEME_NAMES.length - 1);
        customBg = o.optInt("custombg", customBg);
        accentColor = o.optInt("accent", accentColor);
        menuScalePct = clampInt(o.optInt("menuscale", menuScalePct), 70, 140);
        padTitle = o.optBoolean("padtitle", padTitle);
        edgeGlowOn = o.optBoolean("edgeglow", edgeGlowOn);
        stickStyleOverride = clampInt(o.optInt("stickstyle", stickStyleOverride), -1, 2);
        settingsZoomPct = clampInt(o.optInt("settingszoom", settingsZoomPct), 90, 170);
        for (int i = 0; i < customPos.length; i++) {
            customPos[i][0] = Float.NaN;
            customPos[i][1] = Float.NaN;
            customScale[i] = 1f;
        }
        for (int i = 1; i <= C_CAPTURE; i++) {
            String kx = "px" + i, ky = "py" + i, ks = "ps" + i;
            if (o.has(kx)) {
                try { customPos[i][0] = (float) Math.max(0d, Math.min(1d, o.getDouble(kx))); }
                catch (Exception ignored) { }
            }
            if (o.has(ky)) {
                try { customPos[i][1] = (float) Math.max(0d, Math.min(1d, o.getDouble(ky))); }
                catch (Exception ignored) { }
            }
            if (o.has(ks)) {
                try {
                    float s = (float) o.getDouble(ks);
                    customScale[i] = s < 0.6f ? 0.6f : s > 1.6f ? 1.6f : s;
                } catch (Exception ignored) { }
            }
        }
        refreshThemeCache();
        refreshCurveLut();
        if (view != null) {
            view.clearPointers();
            view.recompute();
            view.markStaticDirty();
            view.invalidate();
        }
    }

    private String uniqueProfileName(JSONArray a, String base, int skip) {
        String name = base.trim();
        if (name.length() == 0) name = "Profile";
        if (name.length() > 24) name = name.substring(0, 24);
        String candidate = name;
        int n = 2;
        while (profileIndex(a, candidate) >= 0 && profileIndex(a, candidate) != skip) {
            candidate = name + " " + n++;
        }
        return candidate;
    }

    private void saveProfileAt(int idx) {
        JSONArray a = readProfiles();
        if (idx < 0 || idx >= a.length()) return;
        JSONObject old = a.optJSONObject(idx);
        String name = old == null ? "Profile" : old.optString("name", "Profile");
        try { a.put(idx, snapshotProfile(name)); } catch (Exception ignored) { }
        writeProfiles(a);
        activeProfile = name;
        selectedProfile = idx;
        saveConfig();
    }

    private void loadProfileAt(int idx) {
        JSONArray a = readProfiles();
        if (idx < 0 || idx >= a.length()) return;
        JSONObject o = a.optJSONObject(idx);
        if (o == null) return;
        String name = o.optString("name", "Profile");
        applyProfile(o);
        activeProfile = name;
        selectedProfile = idx;
        saveConfig();
    }

    private void loadConfig() {
        padName = prefs.getString("name", "Controlatron");
        themeIndex = prefs.getInt("theme", 0);
        /* v6 cut the list from 25 themes to 21. Map the old indexes once so
           nobody opens the app in a different colour. */
        if (prefs.getInt("cfgver", 0) < 10) {
            if (themeIndex >= THEME_NAMES.length) themeIndex = 0;
            if (themeIndex == 22) themeIndex = 16;        // Paper
            else if (themeIndex == 23) themeIndex = 17;   // Daylight
            else if (themeIndex == 24) themeIndex = THEME_NAMES.length - 1;
            else if (themeIndex == 19) themeIndex = 15;   // Sand -> Copper
            else if (themeIndex == 20) themeIndex = 12;   // Mint -> Lime
            else if (themeIndex == 21) themeIndex = 14;   // Royal -> Indigo
        }
        customBg = prefs.getInt("custombg", 0xFF12141A);
        bgImagePath = prefs.getString("bgimage", "");
        bgDimPct = clampInt(prefs.getInt("bgdim", 55), 0, 85);
        buttonStyle = prefs.getInt("padstyle", 0);
        showLatency = prefs.getBoolean("latency", false);
        rumbleOn = prefs.getBoolean("rumble", true);
        /* Always on for every user: the pad reconnects to the saved host as
           soon as Bluetooth is up, with no slower scan-first mode. */
        autoConnectEnabled = true;

        /* Feel (deadzone, curve, report rate) stays locked. Size is a comfort
           choice, so it is remembered from v5.1 on. */
        uiScalePct = clampInt(prefs.getInt("ui", 100), 70, 140);
        stickScalePct = clampInt(prefs.getInt("stick", 100), 70, 140);
        buttonPct = clampInt(prefs.getInt("button", 100), 80, 170);
        deadzonePct = clampInt(prefs.getInt("dead", 8), 0, 15);
        keepScreenOn = prefs.getBoolean("keepon", true);
        lastHostName = prefs.getString("hostname", "");
        curve = clampInt(prefs.getInt("curve", 0), 0, CURVE_NAMES.length - 1);
        /* v5.2: stick mode and haptics are choices again (hidden dead code
           since v5.0). Feel stays locked, these two are comfort. */
        floatingStick = prefs.getBoolean("floatingstick", true);
        stickRangePct = clampInt(prefs.getInt("stickrange", 100), 80, 120);
        reportRateIndex = REPORT_RATE_MS.length - 1; // 500 Hz
        hapticsOn = prefs.getBoolean("haptics", true);
        buttons3d = prefs.getBoolean("buttons3d", false);
        stickFree = prefs.getBoolean("stickfree", true);
        stickFreePct = clampInt(prefs.getInt("stickfree_pct", 22), 0, 40);
        hapticButtons = prefs.getBoolean("haptic_buttons", true);
        hapticStick = prefs.getBoolean("haptic_stick", true);
        uiSounds = prefs.getBoolean("ui_sounds", true);
        connSounds = prefs.getBoolean("conn_sounds", true);
        cutoutOn = prefs.getBoolean("cutout", true);
        focusMode = prefs.getBoolean("focus", false);
        tactileUi = prefs.getBoolean("tactile_ui", true);
        secureWindow = prefs.getBoolean("secure_window", false);
        identityFollowsPreset = prefs.getBoolean("identity_preset", true);
        bgZoomPct = clampInt(prefs.getInt("bgzoom", 100), 100, 250);
        bgFx = clampFloat(prefs.getFloat("bgfx", 0.5f), 0f, 1f);
        bgFy = clampFloat(prefs.getFloat("bgfy", 0.5f), 0f, 1f);
        hapticLevel = clampInt(prefs.getInt("haptics_level", 1), 0, 2);
        swapFace = prefs.getBoolean("swap_face", false);
        swapSticks = prefs.getBoolean("swap_sticks", false);
        swapTriggers = prefs.getBoolean("swap_triggers", false);
        menuLeft = prefs.getBoolean("menu_left", false);
        idleSnooze = prefs.getBoolean("idle_snooze", true);
        idleMinutes = clampInt(prefs.getInt("idle_minutes", 5), 1, 60);
        hapticPct = clampInt(prefs.getInt("haptic_pct", 100), 20, 100);
        hapticMs = clampInt(prefs.getInt("haptic_ms", 14), 5, 60);
        turboMask = clampInt(prefs.getInt("turbo_mask", 0), 0, 15);
        turboHz = clampInt(prefs.getInt("turbo_hz", 8), 2, 20);
        showLabels = true;
        /* These were saved but always reloaded as defaults, so a chosen invert,
           curve or accent never survived a restart. Now they persist. */
        invertX = prefs.getBoolean("invertx", false);
        invertY = prefs.getBoolean("invert", false);
        accentColor = prefs.getInt("accent", 0);
        menuScalePct = clampInt(prefs.getInt("menuscale", 100), 70, 140);
        padTitle = prefs.getBoolean("padtitle", true);
        edgeGlowOn = prefs.getBoolean("edgeglow", true);
        stickStyleOverride = clampInt(prefs.getInt("stickstyle", 2), -1, 2);
        settingsZoomPct = clampInt(prefs.getInt("settingszoom", 130), 90, 170);
        activeProfile = prefs.getString("active_profile", "Default");
        if (activeProfile == null || activeProfile.length() == 0) activeProfile = "Default";
        selectedProfile = Math.max(0, profileIndex(readProfiles(), activeProfile));

        int cfgver = prefs.getInt("cfgver", 0);
        for (int i = 0; i < customPos.length; i++) {
            customPos[i][0] = Float.NaN;
            customPos[i][1] = Float.NaN;
            customScale[i] = 1f;
        }
        /* v5 resets the old oversized layout once. After that, moving a
           control is kept; from cfgver 6 resizing one control is kept too. */
        if (cfgver >= 5) {
            for (int i = 1; i <= C_CAPTURE; i++) {
                String x = prefs.getString("px_" + i, "");
                String y = prefs.getString("py_" + i, "");
                if (x.length() > 0) {
                    try { customPos[i][0] = Float.parseFloat(x); } catch (Exception ignored) { }
                }
                if (y.length() > 0) {
                    try { customPos[i][1] = Float.parseFloat(y); } catch (Exception ignored) { }
                }
            }
        }
        if (cfgver >= 6) {
            for (int i = 1; i <= C_CAPTURE; i++) {
                String s = prefs.getString("ps_" + i, "");
                if (s.length() > 0) {
                    try {
                        float v = Float.parseFloat(s);
                        customScale[i] = v < 0.6f ? 0.6f : v > 1.6f ? 1.6f : v;
                    } catch (Exception ignored) { }
                }
            }
        }
        /* A checksum over the layout blocks silent edits of the preference
           file: a changed layout is reset instead of moving controls off the
           screen. The seal only exists after the first v8 save. */
        String seal = prefs.getString("cfgseal", "");
        if (seal.length() > 0 && !seal.equals(configSeal())) {
            configTampered = true;
            for (int i = 0; i < customPos.length; i++) {
                customPos[i][0] = Float.NaN;
                customPos[i][1] = Float.NaN;
                customScale[i] = 1f;
            }
        }
        if (themeIndex < 0 || themeIndex >= THEME_NAMES.length) themeIndex = 0;
        if (buttonStyle < 0 || buttonStyle >= STYLE_NAMES.length) buttonStyle = 0;
        if (rumbleOn && !hapticsOn) {
            /* PC rumble is independent from local button haptics. */
        }
        /* Up to v5.1 loadConfig itself forced haptics and rumble to false and
           saved that, so an upgrade would stay silent. This one-shot flag turns
           the motor on at Medium; after that the switches win. */
        if (!prefs.getBoolean("haptic_default", false)) {
            hapticsOn = true;
            rumbleOn = true;
            hapticLevel = Math.max(hapticLevel, 1);
        }
        if (cfgver < 10) saveConfig();
    }

    private void saveConfig() {
        SharedPreferences.Editor e = prefs.edit();
        e.putInt("cfgver", 10);
        e.putString("name", padName);
        e.putString("active_profile", activeProfile);
        e.putInt("ui", uiScalePct);
        e.putInt("stick", stickScalePct);
        e.putInt("button", buttonPct);
        e.putInt("dead", deadzonePct);
        e.putInt("theme", themeIndex);
        e.putInt("curve", curve);
        e.putInt("padstyle", buttonStyle);
        e.putInt("custombg", customBg);
        e.putString("bgimage", bgImagePath);
        e.putInt("bgdim", bgDimPct);
        e.putInt("settingszoom", settingsZoomPct);
        e.putInt("reportrate", reportRateIndex);
        e.putBoolean("latency", showLatency);
        e.putBoolean("labels", showLabels);
        e.putBoolean("invertx", invertX);
        e.putBoolean("invert", invertY);
        e.putBoolean("haptics", hapticsOn);
        e.putInt("haptics_level", hapticLevel);
        e.putBoolean("swap_face", swapFace);
        e.putBoolean("swap_sticks", swapSticks);
        e.putBoolean("swap_triggers", swapTriggers);
        e.putBoolean("menu_left", menuLeft);
        e.putBoolean("idle_snooze", idleSnooze);
        e.putInt("idle_minutes", idleMinutes);
        e.putInt("haptic_pct", hapticPct);
        e.putInt("haptic_ms", hapticMs);
        e.putInt("turbo_mask", turboMask);
        e.putInt("turbo_hz", turboHz);
        e.putBoolean("rumble", rumbleOn);
        e.putBoolean("autoconnect", autoConnectEnabled);
        e.putBoolean("keepon", keepScreenOn);
        e.putString("hostname", lastHostName);
        e.putBoolean("haptic_default", true);
        e.putBoolean("floatingstick", floatingStick);
        e.putInt("stickrange", stickRangePct);
        e.putBoolean("buttons3d", buttons3d);
        e.putBoolean("stickfree", stickFree);
        e.putInt("stickfree_pct", stickFreePct);
        e.putBoolean("haptic_buttons", hapticButtons);
        e.putBoolean("haptic_stick", hapticStick);
        e.putBoolean("ui_sounds", uiSounds);
        e.putBoolean("conn_sounds", connSounds);
        e.putBoolean("cutout", cutoutOn);
        e.putBoolean("focus", focusMode);
        e.putBoolean("tactile_ui", tactileUi);
        e.putBoolean("secure_window", secureWindow);
        e.putBoolean("identity_preset", identityFollowsPreset);
        e.putInt("bgzoom", bgZoomPct);
        e.putFloat("bgfx", bgFx);
        e.putFloat("bgfy", bgFy);
        e.putInt("accent", accentColor);
        e.putInt("menuscale", menuScalePct);
        e.putBoolean("padtitle", padTitle);
        e.putBoolean("edgeglow", edgeGlowOn);
        e.putInt("stickstyle", stickStyleOverride);
        for (int i = 1; i <= C_CAPTURE; i++) {
            if (Float.isNaN(customPos[i][0])) e.remove("px_" + i);
            else e.putString("px_" + i, Float.toString(customPos[i][0]));
            if (Float.isNaN(customPos[i][1])) e.remove("py_" + i);
            else e.putString("py_" + i, Float.toString(customPos[i][1]));
            if (customScale[i] == 1f) e.remove("ps_" + i);
            else e.putString("ps_" + i, Float.toString(customScale[i]));
        }
        e.putString("cfgseal", configSeal());
        e.apply();
    }

    private String configSeal() {
        StringBuilder b = new StringBuilder(320);
        b.append("v8|").append(padName).append('|').append(themeIndex).append('|')
                .append(buttonStyle).append('|').append(stickScalePct).append('|')
                .append(buttonPct).append('|').append(deadzonePct).append('|')
                .append(stickFreePct).append('|').append(customBg).append('|')
                .append(bgImagePath).append('|').append(bgZoomPct).append('|')
                .append(bgFx).append('|').append(bgFy);
        for (int i = 1; i <= C_CAPTURE; i++) {
            b.append('|').append(customPos[i][0]).append(',')
                    .append(customPos[i][1]).append(',').append(customScale[i]);
        }
        try {
            java.security.MessageDigest md =
                    java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((b.toString() + "|xoventic").getBytes("UTF-8"));
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 12; i++) h.append(String.format("%02x", d[i]));
            return h.toString();
        } catch (Throwable t) {
            return "none";
        }
    }

    /** Recompute the palette once per theme change instead of blending on
        every draw or every freshly built row. */
    private void refreshThemeCache() {
        if (themeIndex < 0 || themeIndex >= THEME_NAMES.length) themeIndex = 0;
        themeCacheIndex = themeIndex;
        themeCacheBg = THEME_BG[themeIndex];
        themeCacheBg2 = THEME_BG2[themeIndex];
        themeCachePanel = THEME_PANEL[themeIndex];
        themeCacheAccent = accentColor != 0 ? accentColor : THEME_ACCENT[themeIndex];
        themeCacheText = lightSurface(themeCacheBg) ? 0xFF11151C : 0xFFF4F7FF;
        if (root != null) {
            GradientDrawable rg = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] { themeCacheBg, themeCacheBg2 });
            root.setBackground(rg);
        }
    }

    /** RGB walks the full hue circle. RGM walks red -> green -> magenta. */
    private int animatedAccent() {
        float t = (System.currentTimeMillis() % 7200L) / 7200f;
        float hue;
        if (themeIndex == THEME_RGB) {
            hue = t * 360f;
        } else {
            if (t < 0.34f) hue = (t / 0.34f) * 140f;
            else if (t < 0.67f) hue = 140f + ((t - 0.34f) / 0.33f) * 180f;
            else hue = 320f + ((t - 0.67f) / 0.33f) * 40f;
        }
        if (hue >= 360f) hue -= 360f;
        return Color.HSVToColor(new float[] { hue, 0.74f, 1f });
    }

    private boolean animatedTheme() {
        return themeIndex == THEME_RGB || themeIndex == THEME_RGM;
    }

    private final Runnable themeAnim = new Runnable() {
        @Override public void run() {
            if (destroyed || !animatedTheme()) return;
            refreshThemeCache();
            if (view != null) {
                view.markStaticDirty();
                view.invalidate();
            }
            handler.postDelayed(this, 90);
        }
    };

    private void startThemeAnim() {
        handler.removeCallbacks(themeAnim);
        if (animatedTheme()) handler.post(themeAnim);
    }

    private void ensureThemeCache() {
        if (themeCacheIndex != themeIndex) refreshThemeCache();
    }

    private int bg() { ensureThemeCache(); return themeCacheBg; }
    private int bgBottom() { ensureThemeCache(); return themeCacheBg2; }
    private int panel() { ensureThemeCache(); return themeCachePanel; }
    private int accent() { ensureThemeCache(); return themeCacheAccent; }
    private boolean lightSurface(int c) {
        double lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c);
        return lum > 145d;
    }

    private int textColor() { ensureThemeCache(); return themeCacheText; }

    private int statusReadyColor() {
        return lightSurface(bg()) ? 0xFF8A5A00 : 0xFFFFC46B;
    }

    private int statusConnectedColor() {
        return lightSurface(bg()) ? 0xFF1F7A3A
                : themeIndex == 0 ? 0xFF8BE39A : accentBright();
    }

    private int latencyGoodColor() {
        return themeIndex == 0 ? 0xFF8BE39A : accentBright();
    }

    private int latencyWarnColor() { return 0xFFFFC46B; }

    private int snapStep(int value, int min, int step) {
        if (step <= 0) return value;
        int snapped = min + Math.round((float) (value - min) / step) * step;
        return snapped < min ? min : snapped;
    }

    private void setStatus(final String s) {
        handler.post(new Runnable() {
            @Override public void run() {
                status = s;
                if (view != null) view.invalidate();
                refreshMenuText();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] result) {
        super.onRequestPermissionsResult(code, perms, result);
        if (code == 7) {
            permissionRequestInFlight = false;
            boolean allGranted = true;
            if (Build.VERSION.SDK_INT >= 31) {
                allGranted = checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                        == PackageManager.PERMISSION_GRANTED
                        && checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE)
                        == PackageManager.PERMISSION_GRANTED;
            }
            if (hid == null) {
                initStarted = false;
                initBluetooth();
            }
            if (!allGranted) {
                permissionsDenied = true;
                setStatus("Allow Nearby devices to pair the pad");
                return;
            }
            permissionsDenied = false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        UpdateBridge.refresh();
        applyMaxRefreshRate();
        lastActivityMs = SystemClock.uptimeMillis();
        releaseAll();
        if (hid == null) {
            initStarted = false;
            initBluetooth();
        } else if (registered && host == null) {
            reconnectBackoffMs = 450;
            autoConnect();
        }
    }

    @Override
    protected void onPause() {
        saveConfig();
        releaseAll();
        super.onPause();
    }

    /* ---- sender thread: throttled, retries failed reports -------------- */
    /** Called on the UI thread when sendReport keeps failing: link is gone. */
    private final Runnable linkLost = new Runnable() {
        @Override public void run() {
            if (host == null && sendHost == null) return;
            host = null;
            sendHost = null;
            sendHid = null;
            stopHeartbeat();
            synchronized (sendLock) {
                qCount = 0;
                qHead = 0;
                pendingReady = false;
                pendingUrgent = false;
                hasSent = false;
                forceSend = false;
            }
            releaseAll();
            setStatus("Link lost - reconnecting...");
            if (view != null) view.invalidate();
            if (registered) autoConnect();
            else scheduleReRegister();
        }
    };

    private void startSender() {
        if (senderRunning) return;
        senderRunning = true;
        senderThread = new Thread(new Runnable() {
            @Override public void run() {
                int consecFail = 0;
                while (senderRunning) {
                    long minIntervalNs = REPORT_RATE_MS[reportRateIndex] * 1_000_000L;
                    long queued = 0;
                    try {
                        synchronized (sendLock) {
                            while (qCount == 0 && !pendingReady && senderRunning) {
                                try { sendLock.wait(); }
                                catch (InterruptedException ignored) { }
                            }
                            if (!senderRunning) return;
                        }

                        BluetoothHidDevice h = sendHid;
                        BluetoothDevice d = sendHost;
                        if (h == null || d == null) {
                            try { Thread.sleep(20); }
                            catch (InterruptedException ignored) { }
                            continue;
                        }

                        /* Buttons and D-pad go out immediately; only continuous
                           stick motion is rate-limited. */
                        boolean urgent;
                        synchronized (sendLock) { urgent = pendingUrgent || qCount > 0; }
                        long waitNs = urgent ? 0 : minIntervalNs - (System.nanoTime() - lastSendNs);
                        if (waitNs > 0) {
                            /* parkNanos keeps sub-millisecond accuracy; a
                               Thread.sleep rounds up and costs a millisecond. */
                            java.util.concurrent.locks.LockSupport.parkNanos(waitNs);
                            if (!senderRunning) return;
                        }

                        /* Copy AFTER the wait so we always send the freshest state. */
                        long evMs;
                        synchronized (sendLock) {
                            if (qCount > 0) {
                                System.arraycopy(eventQ[qHead], 0, sending, 0, 7);
                                queued = eventQns[qHead];
                                evMs = eventQev[qHead];
                                qHead = (qHead + 1) % QCAP;
                                qCount--;
                            } else if (pendingReady) {
                                System.arraycopy(pending, 0, sending, 0, 7);
                                queued = pendingNs;
                                evMs = pendingEventMs;
                                pendingEventMs = 0;
                                pendingReady = false;
                                pendingUrgent = false;
                            } else {
                                continue;
                            }
                        }

                        /* Identical consecutive reports add latency and can look
                           like a second press. Never send the same state twice,
                           except for the deliberate heartbeat. */
                        boolean force = forceSend;
                        forceSend = false;
                        boolean same = hasSent && !force;
                        for (int i = 0; i < 7 && same; i++) {
                            if (lastSent[i] != sending[i]) same = false;
                        }
                        if (same) {
                            lastSendNs = System.nanoTime();
                            continue;
                        }

                        boolean ok = false;
                        try { ok = h.sendReport(d, 1, sending); }
                        catch (Throwable ignored) { ok = false; }

                        if (ok) {
                            consecFail = 0;
                            lastSendNs = System.nanoTime();
                            reportsSent++;
                            lastX = sending[0];
                            lastY = sending[1];
                            lastRx = sending[2];
                            lastRy = sending[3];
                            lastHat = sending[4] & 0x0F;
                            lastButtons = (sending[5] & 0xFF) | ((sending[6] & 0xFF) << 8);
                            System.arraycopy(sending, 0, lastSent, 0, 7);
                            hasSent = true;
                            /* Real input latency: touch event -> HID report submitted.
                               (The old number only timed the Binder call, which is
                               why it always looked like 2-3 ms.) */
                            if (evMs > 0) {
                                long dtMs = android.os.SystemClock.uptimeMillis() - evMs;
                                if (dtMs >= 0 && dtMs < 2000) {
                                    long real = dtMs * 1_000_000L;
                                    long oldR = latencyNs;
                                    latencyNs = oldR == 0 ? real : (oldR * 70 + real * 30) / 100;
                                    if (real > peakNs) peakNs = real;
                                }
                            }
                        } else {
                            /* A dropped neutral report is exactly what latches a
                               stick. Requeue it unless a newer report arrived. */
                            reportsFailed++;
                            synchronized (sendLock) {
                                if (!pendingReady) {
                                    System.arraycopy(sending, 0, pending, 0, 7);
                                    pendingNs = queued;
                                    pendingReady = true;
                                    pendingUrgent = urgent;
                                    reportsRetried++;
                                }
                            }
                            try { Thread.sleep(2); }
                            catch (InterruptedException ignored) { }
                            if (++consecFail >= 40) {
                                consecFail = 0;
                                handler.post(linkLost);
                                try { Thread.sleep(250); }
                                catch (InterruptedException ignored) { }
                            }
                        }
                    } catch (Throwable ignored) {
                        /* never let the sender die because of one bad HID call */
                        try { Thread.sleep(2); }
                        catch (InterruptedException ignored2) { }
                    }
                }
            }
        }, "switchpad-sender");
        senderThread.setPriority(Thread.MAX_PRIORITY);
        senderThread.start();
    }

    /* ---- Bluetooth HID (unchanged protocol) ----------------------------- */
    private void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT < 31) return;
        if (permissionRequestInFlight || permissionsDenied) return;
        java.util.ArrayList<String> missing = new java.util.ArrayList<>();
        if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            missing.add(android.Manifest.permission.BLUETOOTH_CONNECT);
        }
        if (checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE)
                != PackageManager.PERMISSION_GRANTED) {
            missing.add(android.Manifest.permission.BLUETOOTH_ADVERTISE);
        }
        if (!missing.isEmpty()) {
            permissionRequestInFlight = true;
            requestPermissions(missing.toArray(new String[0]), 7);
        }
    }

    /* ---- Bluetooth events: adapter on/off and a host that just bonded ----- */

    private void registerBtEvents() {
        if (btEventsOn) return;
        try {
            android.content.IntentFilter f = new android.content.IntentFilter();
            f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
            f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
            f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
            f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(btEvents, f, Context.RECEIVER_NOT_EXPORTED);
            else registerReceiver(btEvents, f);
            btEventsOn = true;
        } catch (Throwable ignored) { }
    }

    private void unregisterBtEvents() {
        if (!btEventsOn) return;
        try { unregisterReceiver(btEvents); } catch (Throwable ignored) { }
        btEventsOn = false;
    }

    private final android.content.BroadcastReceiver btEvents = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (intent == null) return;
            String action = intent.getAction();
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(action)) {
                int st = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                if (st == BluetoothAdapter.STATE_OFF) {
                    registered = false;
                    host = null;
                    sendHost = null;
                    sendHid = null;
                    initStarted = false;
                    setStatus("Bluetooth is off - turn it on to play");
                } else if (st == BluetoothAdapter.STATE_ON) {
                    initStarted = false;
                    registered = false;
                    setStatus("Bluetooth on - opening HID...");
                    handler.postDelayed(new Runnable() {
                        @Override public void run() { initBluetooth(); }
                    }, 700);
                }
            } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
                /* Windows sometimes drops the ACL link before the HID callback
                   arrives. React at once instead of waiting for the watchdog. */
                BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                if (d != null && host != null && safeName(d).equals(safeName(host))) {
                    host = null;
                    sendHost = null;
                    setStatus("Disconnected - reconnecting automatically...");
                    reconnectBackoffMs = 300;
                    scheduleReconnect();
                }
            } else if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(action)) {
                BluetoothDevice d = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
                int bond = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1);
                if (d != null && bond == BluetoothDevice.BOND_BONDED && host == null) {
                    /* A PC or a second phone just finished pairing: connect now
                       instead of waiting for the next discovery round. */
                    hostBonded(d);
                }
            }
        }
    };

    /** The product string Windows caches for this HID device. Android SDP has
        no USB vendor/product id field, so the name is the only identity a phone
        can honestly publish; it is rebuilt whenever the preset changes. */
    private String hidProductName() {
        if (!identityFollowsPreset) return "Wireless HID Gamepad";
        if (buttonStyle == 1) return "Xbox Wireless Controller";
        if (buttonStyle == 2) return "DualSense Wireless Controller";
        return "Nintendo Switch Pro Controller";
    }

    /** Unregister and register the HID app again with the new product string.
        Windows only reads SDP when the device appears, so a plain reconnect
        would keep showing the old controller. */
    private void republishIdentity() {
        trySetAdapterName();
        /* Store the English key: the drawer translates on every draw, so a
           language switch never leaves one Arabic line in an English menu. */
        setStatus("Switching the PC identity to " + hidProductName() + "...");
        reRegister();
    }

    private void hostBonded(BluetoothDevice d) {
        try {
            if (hid == null || !registered) return;
            if (autoConnectEnabled && hid.connect(d)) {
                setStatus("Paired with " + safeName(d) + " - connecting...");
                armConnectWatchdog();
            }
        } catch (Throwable ignored) { }
    }

    /** COMPUTER / PHONE / AUDIO / HOST - the menu and the link page say what is
        on the other end, which is the difference between a PC dongle and a
        second phone. */
    private String hostKind(BluetoothDevice d) {
        if (d == null) return "";
        String name = safeName(d).toLowerCase(Locale.US);
        /* The Bluetooth class is often generic on desktops, so the name is
           checked first: this tells Windows, Android and Linux apart. */
        if (name.contains("windows") || name.contains("desktop") || name.contains("laptop")
                || name.contains("thinkpad") || name.contains("-pc") || name.contains("pc-")) {
            return "WINDOWS";
        }
        if (name.contains("android") || name.contains("galaxy") || name.contains("pixel")
                || name.contains("redmi") || name.contains("xiaomi") || name.contains("oneplus")
                || name.contains("oppo") || name.contains("vivo") || name.contains("huawei")) {
            return "ANDROID";
        }
        if (name.contains("linux") || name.contains("ubuntu") || name.contains("fedora")
                || name.contains("steam") || name.contains("arch") || name.contains("debian")) {
            return "LINUX";
        }
        try {
            android.bluetooth.BluetoothClass cls = d.getBluetoothClass();
            if (cls != null) {
                switch (cls.getMajorDeviceClass()) {
                    case android.bluetooth.BluetoothClass.Device.Major.COMPUTER: return "WINDOWS";
                    case android.bluetooth.BluetoothClass.Device.Major.PHONE: return "ANDROID";
                    case android.bluetooth.BluetoothClass.Device.Major.AUDIO_VIDEO: return "AUDIO";
                }
            }
        } catch (Throwable ignored) { }
        return "HOST";
    }

    /** A previously paired PC/phone lets the pad reconnect silently, so it does
        not have to ask Android to become discoverable on every launch. */
    private boolean hasLinkableHost() {
        try {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null) return false;
            Set<BluetoothDevice> bonded = a.getBondedDevices();
            if (bonded == null) return false;
            for (BluetoothDevice d : bonded) {
                if (d == null) continue;
                android.bluetooth.BluetoothClass cls = d.getBluetoothClass();
                if (cls == null) continue;
                int major = cls.getMajorDeviceClass();
                if (major == android.bluetooth.BluetoothClass.Device.Major.COMPUTER
                        || major == android.bluetooth.BluetoothClass.Device.Major.PHONE) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private void applyCutoutMode() {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.layoutInDisplayCutoutMode = cutoutOn
                        ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER;
                getWindow().setAttributes(lp);
            }
        } catch (Throwable ignored) { }
        if (root != null) root.requestApplyInsets();
        if (view != null) view.invalidate();
    }

    private void applySecureWindow() {
        try {
            if (secureWindow) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } catch (Throwable ignored) { }
    }

    private void applyFocusMode() {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                android.view.WindowInsetsController c = getWindow().getInsetsController();
                if (c != null) {
                    if (focusMode) {
                        c.hide(android.view.WindowInsets.Type.systemBars());
                        c.setSystemBarsBehavior(
                                android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    } else {
                        c.show(android.view.WindowInsets.Type.systemBars());
                    }
                }
            } catch (Throwable ignored) { }
        } else {
            /* Android 9 and 10 have no WindowInsetsController: use the old
               systemUiVisibility flags so focus mode works there too. */
            try {
                View decor = getWindow().getDecorView();
                if (focusMode) {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                } else {
                    decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                }
            } catch (Throwable ignored) { }
        }
        if (focusMode) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else applyKeepScreenOn();
        if (!focusMode && screen == SCREEN_PAD) applyImmersiveMode();
        if (view != null) view.invalidate();
    }

    private final Runnable focusExit = new Runnable() {
        @Override public void run() {
            if (!focusMode) return;
            focusMode = false;
            saveConfig();
            applyFocusMode();
            Toast.makeText(MainActivity.this, tr("Focus mode is off"), Toast.LENGTH_SHORT).show();
        }
    };

    private void applyKeepScreenOn() {
        try {
            if (keepScreenOn) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Throwable ignored) { }
    }

    /** Asks the display to run at its highest supported refresh rate. */
    private void applyMaxRefreshRate() {
        try {
            if (Build.VERSION.SDK_INT < 23) return;
            Display d = getWindowManager().getDefaultDisplay();
            Display.Mode[] modes = d.getSupportedModes();
            if (modes == null || modes.length == 0) return;
            int bestId = d.getMode().getModeId();
            float best = 0f;
            for (Display.Mode m : modes) {
                if (m.getRefreshRate() > best + 0.5f) {
                    best = m.getRefreshRate();
                    bestId = m.getModeId();
                }
            }
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            if (lp.preferredDisplayModeId != bestId) {
                lp.preferredDisplayModeId = bestId;
                getWindow().setAttributes(lp);
            }
        } catch (Throwable ignored) { }
    }

    private String bluetoothSummary() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        String on = a == null ? tr("missing") : tr(a.isEnabled() ? "on" : "off");
        String name = "-";
        String addr = "-";
        try {
            if (a != null) {
                if (a.getName() != null) name = a.getName();
                if (a.getAddress() != null) addr = a.getAddress();
            }
        } catch (Throwable ignored) { }
        return tr("Adapter") + ": " + name + "  (" + addr + ")  " + tr("Bluetooth") + " " + on
                + "\n" + tr("HID") + ": " + tr(registered ? "registered" : "not registered")
                + "\n" + tr("Host") + ": "
                + (host != null ? safeName(host) + " [" + tr(hostKind(host)) + "]" : tr("none"))
                + "\n" + tr("Last host") + ": "
                + (lastHostName.length() > 0 ? lastHostName : tr("none"))
                + "\n" + tr("sent") + " " + reportsSent + "  " + tr("fail") + " " + reportsFailed
                + "  " + tr("peak") + " " + (peakNs / 1_000_000L) + " ms";
    }

    @SuppressWarnings("deprecation")
    private void initBluetooth() {
        if (initStarted) return;
        initStarted = true;
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            initStarted = false;
            setStatus("No Bluetooth adapter on this phone");
            return;
        }
        if (!adapter.isEnabled()) {
            boolean enabled = false;
            if (Build.VERSION.SDK_INT <= 30) {
                try { enabled = adapter.enable(); }
                catch (SecurityException ignored) { }
            }
            if (!enabled && !enableAsked) {
                enableAsked = true;
                try { startActivity(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); }
                catch (Exception ignored) { }
            }
        }
        try {
            BluetoothProfile.ServiceListener listener = new BluetoothProfile.ServiceListener() {
                @Override
                public void onServiceConnected(int profile, BluetoothProfile proxy) {
                    if (proxy instanceof BluetoothHidDevice) {
                        hid = (BluetoothHidDevice) proxy;
                        registerHid();
                    }
                }
                @Override
                public void onServiceDisconnected(int profile) {
                    hid = null;
                    host = null;
                    sendHid = null;
                    sendHost = null;
                    registered = false;
                    initStarted = false;
                    setStatus("HID service lost - reconnecting...");
                    scheduleReRegister();
                }
            };
            adapter.getProfileProxy(this, listener, BluetoothProfile.HID_DEVICE);
            setStatus("Opening Bluetooth HID...");
        } catch (Exception e) {
            initStarted = false;
            setStatus("Bluetooth permission not granted");
        }
    }

    private void registerHid() {
        if (hid == null) return;
        try {
            BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
                padName, hidProductName(), "xoventic",
                BluetoothHidDevice.SUBCLASS2_GAMEPAD, DESCRIPTOR);
            /* Run every Bluetooth callback on the main thread. The old code
               ran them directly on a Binder thread; any view call there threw
               "Only the original thread ... can touch its views", which killed
               the reconnect path and left the menu half drawn. */
            Executor executor = new Executor() {
                @Override public void execute(Runnable command) { handler.post(command); }
            };
            boolean ok = hid.registerApp(sdp, null, null, executor, new BluetoothHidDevice.Callback() {
                @Override
                public void onAppStatusChanged(BluetoothDevice device, boolean isRegistered) {
                    registered = isRegistered;
                    if (isRegistered) {
                        registerBackoffMs = 450;
                        reconnectBackoffMs = 450;
                        if (registerWatchdog != null) handler.removeCallbacks(registerWatchdog);
                        trySetAdapterName();
                        autoConnect();
                        /* Do not auto-open the system "visible for 300 seconds"
                           dialog at launch: it covered the splash and blocked
                           the menu. PAIRING MODE asks for it explicitly. */
                        setStatus("HID gamepad '" + padName + "' ready - pair from PC");
                    } else {
                        setStatus("HID registration lost - retrying...");
                        scheduleReRegister();
                    }
                }
                @Override
                public void onConnectionStateChanged(BluetoothDevice device, int state) {
                    if (state == BluetoothProfile.STATE_CONNECTED) {
                        host = device;
                        sendHid = hid;
                        sendHost = device;
                        connectedAt = System.currentTimeMillis();
                        autoConnectEnabled = true;
                        reconnectBackoffMs = 450;
                        connectFails = 0;
                        skipSavedHost = false;
                        startHeartbeat();
                        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
                        lastHostName = safeName(device);
                        prefs.edit().putString("host", device.getAddress())
                                .putString("hostname", lastHostName)
                                .putBoolean("autoconnect", true).apply();
                        setStatus("CONNECTED to " + lastHostName + " [" + hostKind(device)
                                + "] - gamepad ready");
                        neutral();
                        flashEdge(0xFF34D399);
                        playUi(SND_CONN);
                    } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                        host = null;
                        sendHost = null;
                        stopHeartbeat();
                        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
                        setStatus("Disconnected - reconnecting automatically...");
                        flashEdge(0xFFFF5C6C);
                        playUi(SND_DISC);
                        scheduleReconnect();
                    }
                }
                @Override
                public void onGetReport(BluetoothDevice device, byte type, byte id, int bufferSize) {
                    try {
                        if (hid == null) return;
                        /* Answer every GET_REPORT. Windows/HID drivers can ask
                           for feature report 0 or an input report while they
                           start the device; an unanswered request makes the
                           Bluetooth HID driver fail with a protocol error. */
                        byte[] out = new byte[Math.max(0, bufferSize)];
                        if (type == BluetoothHidDevice.REPORT_TYPE_FEATURE
                                && id == FEATURE_REPORT_ID) {
                            byte[] magic = FEATURE_MAGIC.getBytes(
                                    java.nio.charset.StandardCharsets.US_ASCII);
                            System.arraycopy(magic, 0, out, 0, Math.min(magic.length, out.length));
                        }
                        hid.replyReport(device, type, id, out);
                    } catch (Throwable ignored) { }
                }
                @Override
                public void onInterruptData(BluetoothDevice device, byte reportId, byte[] data) {
                    if (reportId == OUTPUT_REPORT_ID) onPcRumble(data);
                }
                @Override
                public void onVirtualCableUnplug(BluetoothDevice device) {
                    host = null;
                    sendHost = null;
                    sendHid = null;
                    stopHeartbeat();
                    releaseAll();
                    setStatus("Cable unplugged - reconnecting...");
                    scheduleReconnect();
                }
            });
            setStatus(ok ? "Registering HID gamepad '" + padName + "'..." : "HID registerApp failed - retrying...");
            if (!ok) {
                scheduleReRegister();
            } else {
                if (registerWatchdog != null) handler.removeCallbacks(registerWatchdog);
                registerWatchdog = new Runnable() {
                    @Override public void run() {
                        if (registered) return;
                        setStatus("HID registration timed out - retrying...");
                        scheduleReRegister();
                    }
                };
                handler.postDelayed(registerWatchdog, 4000);
            }
        } catch (Exception e) {
            setStatus("Bluetooth permission not granted");
            scheduleReRegister();
        }
    }

    private void armConnectWatchdog() {
        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
        final Runnable[] self = new Runnable[1];
        self[0] = new Runnable() {
            @Override public void run() {
                if (host != null) {
                    connectFails = 0;
                    return;
                }
                connectFails++;
                /* The remembered host can be an old device that is gone. Drop
                   it after two tries, then look at the other bonded hosts. */
                if (connectFails == 2) {
                    skipSavedHost = true;
                    prefs.edit().remove("host").apply();
                    setStatus("Saved PC is not answering - trying other devices");
                    autoConnect();
                    handler.postDelayed(self[0], 3000);
                    return;
                }
                /* Windows sometimes keeps a half-open HID record and stops
                   answering. A fresh registerApp announces the SDP record
                   again and clears that state. */
                if (connectFails == 4) {
                    setStatus("Refreshing the link with the PC...");
                    reRegister();
                    return;
                }
                if (connectFails > 8) {
                    setStatus("PC did not answer - use PAIRING MODE");
                    return;
                }
                setStatus("Waiting for the PC...");
                autoConnect();
                handler.postDelayed(self[0], 3000);
            }
        };
        connectWatchdog = self[0];
        handler.postDelayed(connectWatchdog, 5000);
    }

    /* One tiny report a second keeps the Windows HID link from going idle.
       Windows drops silent links, and that drop was the "random" disconnect. */
    private Runnable heartbeat;

    private void startHeartbeat() {
        if (heartbeat == null) {
            heartbeat = new Runnable() {
                @Override public void run() {
                    if (destroyed || host == null) return;
                    send();
                    handler.postDelayed(this, 1000);
                }
            };
        }
        handler.removeCallbacks(heartbeat);
        handler.postDelayed(heartbeat, 1000);
    }

    private void stopHeartbeat() {
        if (heartbeat != null) handler.removeCallbacks(heartbeat);
    }

    private void scheduleReconnect() {
        if (reconnectPending) return;
        reconnects++;
        reconnectPending = true;
        final int delay = reconnectBackoffMs;
        reconnectBackoffMs = Math.min(3000, Math.max(300, reconnectBackoffMs * 2));
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                reconnectPending = false;
                if (host != null) return;
                if (registered) autoConnect();
                else scheduleReRegister();
            }
        }, delay);
    }

    private void scheduleReRegister() {
        if (reRegisterPending) return;
        reRegisterPending = true;
        final int delay = registerBackoffMs;
        registerBackoffMs = Math.min(5000, registerBackoffMs * 2);
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                reRegisterPending = false;
                if (registered) return;
                try { if (hid != null) hid.unregisterApp(); }
                catch (Exception ignored) { }
                hid = null;
                host = null;
                sendHid = null;
                sendHost = null;
                initStarted = false;
                initBluetooth();
            }
        }, delay);
    }

    private void trySetAdapterName() {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) return;
        try { adapter.setName(padName); }
        catch (Exception ignored) { }
    }

    private void autoConnect() {
        if (!autoConnectEnabled) return;
        if (hid == null) return;
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) return;
        String last = prefs.getString("host", "");
        java.util.Set<String> banned = bannedHosts();
        java.util.Set<String> favorites = favoriteHosts();
        if (!skipSavedHost && last.length() > 0 && !banned.contains(last)) {
            try {
                BluetoothDevice device = adapter.getRemoteDevice(last);
                if (hid.connect(device)) {
                    setStatus("Reconnecting to " + safeName(device) + "...");
                    armConnectWatchdog();
                    return;
                }
            } catch (Exception ignored) { }
        }
        try {
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            java.util.List<BluetoothDevice> order = new java.util.ArrayList<>();
            for (BluetoothDevice device : bonded) {
                if (banned.contains(device.getAddress())) continue;
                if (favorites.contains(device.getAddress())) order.add(0, device);
                else order.add(device);
            }
            for (BluetoothDevice device : order) {
                try {
                    /* Never try HID against a headset or speaker. The old
                       fallback connected to every bonded device, including a
                       Bluetooth headset, and filled the log with L2CAP
                       errors while the real PC waited. */
                    android.bluetooth.BluetoothClass cls = device.getBluetoothClass();
                    /* A PC and a second phone are both valid hosts. Headsets
                       and speakers are not, and used to spam L2CAP errors. */
                    if (cls != null) {
                        int major = cls.getMajorDeviceClass();
                        boolean host = major == android.bluetooth.BluetoothClass.Device.Major.COMPUTER
                                || major == android.bluetooth.BluetoothClass.Device.Major.PHONE
                                || major == android.bluetooth.BluetoothClass.Device.Major.PERIPHERAL;
                        if (!host) continue;
                    }
                    if (hid.connect(device)) {
                        setStatus("Reconnecting to " + safeName(device) + "...");
                        armConnectWatchdog();
                        return;
                    }
                } catch (Exception ignored) { }
            }
        } catch (Exception ignored) { }
    }

    @SuppressWarnings("deprecation")
    private void makeDiscoverableSilently() {
        if (discoverableAsked) return;
        discoverableAsked = true;
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(android.Manifest.permission.BLUETOOTH_ADVERTISE)
                        != PackageManager.PERMISSION_GRANTED) {
            setStatus("Allow Nearby devices to make the pad discoverable");
            requestPermissionsIfNeeded();
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) return;
        try {
            java.lang.reflect.Method method = adapter.getClass().getMethod("setScanMode", int.class, int.class);
            method.invoke(adapter, BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE, 300);
        } catch (Exception ignored) {
            /* Public-API fallback if a phone blocks the hidden call. It asks the
               user once with the standard Android discoverable prompt. */
            try {
                Intent i = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
                i.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception ignored2) { }
        }
    }

    private void reRegister() {
        try { if (hid != null) hid.unregisterApp(); }
        catch (Exception ignored) { }
        hid = null;
        host = null;
        sendHid = null;
        sendHost = null;
        registered = false;
        initStarted = false;
        setStatus("Restarting HID with new name...");
        scheduleReRegister();
    }

    private void showNameDialog() {
        final EditText input = new EditText(this);
        input.setText(padName);
        input.setSelection(padName.length());
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
            .setTitle(tr("Controller name"))
            .setMessage(tr("Windows will show this name when pairing. Use any name you like."))
            .setView(input)
            .setPositiveButton(tr("Use this name"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialog, int which) {
                    String n = input.getText().toString().trim();
                    if (n.length() > 0 && !n.equals(padName)) {
                        padName = n;
                        saveConfig();
                        trySetAdapterName();
                        reRegister();
                    }
                }
            })
            .setNegativeButton(tr("Cancel"), null)
            .show();
    }

    /* ---- local crash log (no INTERNET, share via any app) ---------------- */
    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable error) {
                try {
                    String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",
                            Locale.US).format(new java.util.Date());
                    File file = new File(getFilesDir(), "crash-" + stamp + ".txt");
                    StringBuilder sb = new StringBuilder(4096);
                    sb.append("Controlatron 5.0\n");
                    sb.append("thread: ").append(t.getName()).append('\n');
                    sb.append("status: ").append(status).append('\n');
                    sb.append("device: ").append(Build.MANUFACTURER).append(' ')
                            .append(Build.MODEL).append(" / Android ").append(Build.VERSION.RELEASE)
                            .append('\n');
                    sb.append("native: ").append(NativeCore.AVAILABLE ? NativeCore.VERSION : 0)
                            .append("\n\n");
                    java.io.StringWriter sw = new java.io.StringWriter();
                    error.printStackTrace(new java.io.PrintWriter(sw));
                    sb.append(sw);
                    try (FileOutputStream out = new FileOutputStream(file)) {
                        out.write(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                    lastCrashText = sb.toString();
                } catch (Throwable ignored) { }
                if (previous != null) previous.uncaughtException(t, error);
                else {
                    android.os.Process.killProcess(android.os.Process.myPid());
                    System.exit(10);
                }
            }
        });
    }

    private void loadLastCrash() {
        try {
            File[] files = getFilesDir().listFiles((dir, name) ->
                    name.startsWith("crash-") && name.endsWith(".txt"));
            if (files == null || files.length == 0) return;
            File newest = files[0];
            for (File f : files) if (f.lastModified() > newest.lastModified()) newest = f;
            byte[] data = java.nio.file.Files.readAllBytes(newest.toPath());
            if (data.length > 12288) {
                byte[] cut = new byte[12288];
                System.arraycopy(data, data.length - 12288, cut, 0, 12288);
                data = cut;
            }
            lastCrashText = new String(data, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Throwable ignored) { }
    }

    /** Same recovery card as R-Controlatron: shown at start after a crash. */
    private void showCrashRecovery() {
        if (lastCrashText.length() == 0) return;
        if (panelView != null) panelView.showCrashCard();
    }

    private void shareLastCrash() {
        if (lastCrashText.length() == 0) return;
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, "Controlatron crash log");
            i.putExtra(Intent.EXTRA_TEXT, lastCrashText);
            startActivity(Intent.createChooser(i, "Share crash log"));
        } catch (Throwable ignored) { }
    }

    private LinearLayout diagRow(String label, String value) {
        TextView v = uiValue(value);
        v.setTypeface(uiFace("sans-serif-medium", true));
        v.setGravity(isRtl() ? Gravity.START : Gravity.END);
        v.setMaxWidth((int) dp(200f));
        return uiRow(label, v);
    }

    private void resetCounters() {
        reportsSent = 0;
        reportsFailed = 0;
        reportsRetried = 0;
        reconnects = 0;
        latencyNs = 0;
        peakNs = 0;
        try { Toast.makeText(this, tr("Counters reset"), Toast.LENGTH_SHORT).show(); }
        catch (Throwable ignored) { }
    }

    private void shareDiagnostics() {
        boolean linked = host != null;
        long secs = linked && connectedAt > 0
                ? Math.max(0, (System.currentTimeMillis() - connectedAt) / 1000) : 0;
        String ver = "9.21-Java";
        try {
            android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            ver = pi.versionName + " (" + pi.versionCode + ")";
        } catch (Throwable ignored) { }
        StringBuilder b = new StringBuilder();
        b.append("Controlatron diagnostics\n");
        b.append("App: Controlatron ").append(ver).append(" (Java)\n");
        b.append("Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
                .append(" - Android ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        b.append("Pad name: ").append(padName).append("\n");
        b.append("Link: ").append(linked ? "Connected" : "Disconnected");
        if (linked && lastHostName.length() > 0) b.append(" to ").append(lastHostName);
        b.append("\n");
        b.append("Link time: ").append(secs / 60).append("m ").append(secs % 60).append("s\n");
        b.append("Latency: ").append(latencyNs / 1_000_000L).append(" ms (peak ")
                .append(peakNs / 1_000_000L).append(" ms)\n");
        b.append("Mode: Gamepad\n");
        b.append("Report rate: ").append(REPORT_RATE_NAMES[clampInt(reportRateIndex, 0,
                REPORT_RATE_NAMES.length - 1)]).append("\n");
        b.append("Reports sent: ").append(reportsSent).append("\n");
        b.append("Send failures: ").append(reportsFailed).append("\n");
        b.append("Retries: ").append(reportsRetried).append("\n");
        b.append("Reconnects: ").append(reconnects).append("\n");
        b.append("Theme: ").append(THEME_NAMES[clampInt(themeIndex, 0, THEME_NAMES.length - 1)]).append("\n");
        b.append("Language: ").append(Strings.codeOf(Strings.lang)).append("\n");
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_SUBJECT, "Controlatron diagnostics");
            i.putExtra(Intent.EXTRA_TEXT, b.toString());
            startActivity(Intent.createChooser(i, tr("Share diagnostics")));
        } catch (Throwable ignored) { }
    }

    private void initVibrator() {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager manager = (VibratorManager) getSystemService(VIBRATOR_MANAGER_SERVICE);
                if (manager != null) vibrator = manager.getDefaultVibrator();
            } else {
                vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            }
        } catch (Exception ignored) {
            vibrator = null;
        }
    }

    private void initSounds() {
        try {
            soundPool = new android.media.SoundPool.Builder().setMaxStreams(3).build();
            sndClick = soundPool.load(this, R.raw.menu_click, 1);
            sndConn = soundPool.load(this, R.raw.connected, 1);
            sndDisc = soundPool.load(this, R.raw.disconnected, 1);
        } catch (Throwable ignored) { }
    }

    private void playUi(int which) {
        if (soundPool == null) return;
        if (which == SND_CLICK ? !uiSounds : !connSounds) return;
        int id = which == SND_CONN ? sndConn : which == SND_DISC ? sndDisc : sndClick;
        if (id == 0) return;
        float vol = which == SND_CLICK ? 0.55f : 0.75f;
        try { soundPool.play(id, vol, vol, 1, 0, 1f); }
        catch (Throwable ignored) { }
    }

    /** A soft tick for a stick move. Never blocks the touch thread. */
    private void tick(float strength) {
        if (vibrator == null || !hapticsOn) return;
        try {
            if (!vibrator.hasVibrator()) return;
            int amp = Math.max(10, Math.min(255, (int) (255 * strength * hapticPct / 100)));
            if (Build.VERSION.SDK_INT >= 30) {
                vibrator.vibrate(VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK,
                                amp / 255f * 0.45f, 0).compose());
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(6, amp / 2));
            }
        } catch (Throwable ignored) { }
    }

    private void buzz() {
        if (!hapticsOn || vibrator == null) return;
        try {
            if (!vibrator.hasVibrator()) return;
            int amp = hapticLevel == 0 ? 90 : hapticLevel == 1 ? 165 : 240;
            amp = clampInt(amp * hapticPct / 100, 10, 255);
            if (Build.VERSION.SDK_INT >= 30) {
                vibrator.vibrate(VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, amp / 255f, 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK,
                                amp / 255f * 0.70f, 10)
                        .compose());
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(14, amp));
            }
        } catch (Exception ignored) { }
    }

    /** PC/game rumble (HID output report 2). Windows sends this through the
        shim; the phone vibrates with the requested strength. */
    private void onPcRumble(byte[] data) {
        if (!rumbleOn || vibrator == null || data == null) return;
        try {
            if (!vibrator.hasVibrator()) return;
            int off = (data.length >= 3 && (data[0] & 0xFF) == OUTPUT_REPORT_ID) ? 1 : 0;
            if (data.length - off < 2) return;
            int left = data[off] & 0xFF;
            int right = data[off + 1] & 0xFF;
            int amp = Math.max(left, right);
            if (amp <= 0) return;
            long now = SystemClock.uptimeMillis();
            /* 55 ms floor: a game that streams rumble every frame must not
               queue a hundred motor commands behind the HID callback. */
            if (now - lastRumbleMs < 55) return;
            lastRumbleMs = now;
            int duration = 55 + (amp * 55 / 255);
            if (Build.VERSION.SDK_INT >= 30) {
                vibrator.vibrate(VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD,
                                Math.min(1f, amp / 190f), 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK,
                                Math.min(1f, amp / 255f * 0.85f), duration)
                        .compose());
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(duration,
                        Math.max(1, Math.min(255, amp))));
            }
        } catch (Throwable ignored) { }
    }

    /* ---- sound: generated WAV + SoundPool (4 packs x 8 clips) ----------- */




    


    

    
    

    /* ---- color helpers --------------------------------------------------- */
    private int blend(int a, int b, float ratio) {
        int ar = Color.red(a), ag = Color.green(a), ab = Color.blue(a);
        int br = Color.red(b), bgc = Color.green(b), bb = Color.blue(b);
        return Color.rgb(
            Math.round(ar + (br - ar) * ratio),
            Math.round(ag + (bgc - ag) * ratio),
            Math.round(ab + (bb - ab) * ratio));
    }

    /** Re-measure every control after a size change and redraw the cached pad. */
    private void applySizes() {
        if (view == null) return;
        view.recompute();
        view.markStaticDirty();
        view.invalidate();
    }

    private void resetLayout() {
        for (int i = 0; i < customPos.length; i++) {
            customPos[i][0] = Float.NaN;
            customPos[i][1] = Float.NaN;
            customScale[i] = 1f;
        }
        stickScalePct = 100;
        buttonPct = 100;
        saveConfig();
        applySizes();
    }

    private void resetEverything() {
        uiScalePct = 100; stickScalePct = 100; buttonPct = 100; deadzonePct = 5;
        curve = 0; buttonStyle = 0; showLabels = true; invertX = false; invertY = false;
        hapticsOn = true; hapticLevel = 1;
        hapticPct = 100; hapticMs = 14;
        swapFace = false; swapSticks = false; swapTriggers = false; menuLeft = false;
        turboMask = 0; turboHz = 8; turboOn = false;
        idleSnooze = true; idleMinutes = 5;
        wakeFromSnooze();
        settingsZoomPct = 130;
        rumbleOn = true; keepScreenOn = false; applyKeepScreenOn();
        floatingStick = true; stickRangePct = 100;
        reportRateIndex = REPORT_RATE_MS.length - 1; showLatency = false;
        themeIndex = 0; customBg = 0xFF12141A;
        accentColor = 0; menuScalePct = 100; padTitle = true; edgeGlowOn = true;
        activeProfile = "Default";
        selectedProfile = 0;
        resetLayout();
        refreshThemeCache();
        refreshCurveLut();
        saveConfig();
        if (view != null) {
            view.recompute();
            view.markStaticDirty();
            view.invalidate();
        }
    }

    private void neutral() {
        synchronized (reportLock) {
            lx = ly = rx = ry = 0f;
            hat = 8;
            buttonBits = 0;
            dpadUp = dpadRight = dpadDown = dpadLeft = false;
            buildAndQueue();
        }
    }

    /** Full panic: neutral report + forget every pointer that might still be down. */
    private void releaseAll() {
        synchronized (reportLock) {
            lx = ly = rx = ry = 0f;
            hat = 8;
            buttonBits = 0;
            dpadUp = dpadRight = dpadDown = dpadLeft = false;
            buildAndQueue();
        }
        if (view != null) {
            view.clearPointers();
            view.invalidate();
        }
    }

    private String safeName(BluetoothDevice device) {
        if (device == null) return "PC";
        try { return device.getName() != null ? device.getName() : device.getAddress(); }
        catch (SecurityException e) { return device.getAddress(); }
    }

    private static float curvePower(int curveIndex) {
        float p = curveIndex == 0 ? 1f : curveIndex == 1 ? 1.5f
                : curveIndex == 2 ? 0.78f : 0.62f;
        /* A phone screen needs a gentler curve than a physical stick; otherwise
           tiny thumb corrections feel like random steering. */
        return p;
    }

    /** Build the response LUT in Rust when available; otherwise pure Java.
        The touch hot path then does one array lookup instead of pow(). */
    private void refreshCurveLut() {
        float[] lut = null;
        if (NativeCore.AVAILABLE) {
            try { lut = NativeCore.nativeCurveLut(curve, floatingStick); }
            catch (Throwable ignored) { lut = null; }
        }
        float p = curvePower(curve);
        if (floatingStick && p < 0.85f) p = 0.85f;
        if (lut == null || lut.length != 4097) {
            lut = new float[4097];
            for (int i = 0; i <= 4096; i++) {
                lut[i] = (float) Math.pow(i / 4096f, p);
            }
        }
        curveLut = lut;
    }

    private float curve(float v) {
        float[] lut = curveLut;
        if (lut == null) {
            float p = curvePower(curve);
            if (floatingStick && p < 0.85f) p = 0.85f;
            float r = (float) Math.pow(Math.abs(v), p);
            return v < 0f ? -r : r;
        }
        int idx = (int) (Math.abs(v) * 4096f);
        if (idx < 0) idx = 0;
        if (idx > 4096) idx = 4096;
        float r = lut[idx];
        return v < 0f ? -r : r;
    }

    private int clampInt(int v, int lo, int hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }

    private float clampFloat(float v, float lo, float hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }

    private void axisPair(float vx, float vy, byte[] out, int i) {
        if (invertX) vx = -vx;
        if (invertY) vy = -vy;
        float mag = (float) Math.sqrt(vx * vx + vy * vy);
        float dz = deadzonePct / 100f;
        if (mag < 1e-4f || mag <= dz) {
            out[i] = 0;
            out[i + 1] = 0;
            return;
        }
        float s = (mag - dz) / (1f - dz);
        if (s > 1f) s = 1f;
        s = curve(s);
        float nx = vx / mag * s;
        float ny = vy / mag * s;
        out[i] = (byte) clampInt(Math.round(nx * 127f), -127, 127);
        out[i + 1] = (byte) clampInt(Math.round(ny * 127f), -127, 127);
    }

    /** Must be called while holding reportLock. */
    private void buildAndQueue() { buildAndQueue(false); }

    /** Must be called while holding reportLock. */
    private void buildAndQueue(boolean urgent) {
        if (snoozed) {
            java.util.Arrays.fill(scratch, (byte) 0);
            scratch[4] = 8;
        } else {
            float ax = swapSticks ? rx : lx, ay = swapSticks ? ry : ly;
            float bx = swapSticks ? lx : rx, by = swapSticks ? ly : ry;
            axisPair(ax, ay, scratch, 0);
            axisPair(bx, by, scratch, 2);
            scratch[4] = (byte) (hat & 0x0F);
            int bits = buttonBits;
            if (!turboOn && turboMask != 0) {
                for (int i = 0; i < 4; i++) {
                    if ((turboMask & (1 << i)) != 0) bits &= ~(1 << i);
                }
            }
            if (swapFace) {
                int fa = bits & 1, fb = (bits >> 1) & 1;
                bits = (bits & ~3) | (fa << 1) | fb;
                int fx = (bits >> 2) & 1, fy = (bits >> 3) & 1;
                bits = (bits & ~12) | (fx << 3) | (fy << 2);
            }
            if (swapTriggers) {
                int l = (bits >> 4) & 1, r = (bits >> 5) & 1;
                bits = (bits & ~0x30) | (l << 5) | (r << 4);
                int zl = (bits >> 6) & 1, zr = (bits >> 7) & 1;
                bits = (bits & ~0xC0) | (zl << 7) | (zr << 6);
            }
            scratch[5] = (byte) (bits & 0xFF);
            scratch[6] = (byte) ((bits >> 8) & 0xFF);
        }
        long t = System.nanoTime();
        long evMs = lastEventMs;
        lastEventMs = 0;
        synchronized (sendLock) {
            if (urgent) {
                if (qCount == QCAP) qHead = (qHead + 1) % QCAP;
                else qCount++;
                int idx = (qHead + qCount - 1) % QCAP;
                System.arraycopy(scratch, 0, eventQ[idx], 0, 7);
                eventQns[idx] = t;
                eventQev[idx] = evMs;
            } else {
                System.arraycopy(scratch, 0, pending, 0, 7);
                pendingNs = t;
                pendingEventMs = evMs;
                pendingReady = true;
            }
            sendLock.notify();
        }
    }

    /** Send the newest stick state straight from the touch thread when the
        report slot is free. The sender thread stays as the fallback, so a
        failed write is still retried and never lost. */
    private void flushNow() {
        BluetoothHidDevice h = sendHid;
        BluetoothDevice d = sendHost;
        if (h == null || d == null || !senderRunning) return;
        long minNs = REPORT_RATE_MS[reportRateIndex] * 1_000_000L;
        if (System.nanoTime() - lastSendNs < minNs) return;
        long evMs;
        synchronized (sendLock) {
            if (!pendingReady || qCount > 0) return;
            System.arraycopy(pending, 0, directBuf, 0, 7);
            evMs = pendingEventMs;
            pendingEventMs = 0;
            pendingReady = false;
        }
        synchronized (hidSendLock) {
            if (System.nanoTime() - lastSendNs < minNs) {
                synchronized (sendLock) {
                    if (!pendingReady) {
                        System.arraycopy(directBuf, 0, pending, 0, 7);
                        pendingReady = true;
                        pendingEventMs = evMs;
                    }
                }
                return;
            }
            boolean ok;
            try { ok = h.sendReport(d, 1, directBuf); }
            catch (Throwable t) { ok = false; }
            if (ok) {
                lastSendNs = System.nanoTime();
                reportsSent++;
                lastX = directBuf[0];
                lastY = directBuf[1];
                lastRx = directBuf[2];
                lastRy = directBuf[3];
                lastHat = directBuf[4] & 0x0F;
                lastButtons = (directBuf[5] & 0xFF) | ((directBuf[6] & 0xFF) << 8);
                System.arraycopy(directBuf, 0, lastSent, 0, 7);
                hasSent = true;
                if (evMs > 0) {
                    long dtMs = SystemClock.uptimeMillis() - evMs;
                    if (dtMs >= 0 && dtMs < 2000) {
                        long real = dtMs * 1_000_000L;
                        long old = latencyNs;
                        latencyNs = old == 0 ? real : (old * 70 + real * 30) / 100;
                        if (real > peakNs) peakNs = real;
                    }
                }
            } else {
                synchronized (sendLock) {
                    if (!pendingReady) {
                        System.arraycopy(directBuf, 0, pending, 0, 7);
                        pendingReady = true;
                        pendingUrgent = true;
                        pendingEventMs = evMs;
                    }
                }
            }
        }
    }

    private void send() {
        synchronized (reportLock) {
            forceSend = true;
            buildAndQueue();
        }
    }

    private void setButton(int id, boolean down) {
        if (id < B_A || id > B_R3) return;
        int mask = 1 << id;
        synchronized (reportLock) {
            boolean already = (buttonBits & mask) != 0;
            if (already == down) return;
            if (down) buttonBits |= mask;
            else buttonBits &= ~mask;
            buildAndQueue(true);
        }
        if (down) feedbackPin(id);
        view.invalidateButton(id);
    }

    /** Touch feedback runs on its own thread, keyed by the button bit.
        Sounds are gone in v6: only shaped haptics remain. */
    private void feedbackPin(final int bit) {
        if (!hapticButtons) return;
        if (!hapticsOn || feedbackHandler == null) return;
        feedbackHandler.post(new Runnable() {
            @Override public void run() { hapticForBit(bit); }
        });
    }

    /** Crisp, short haptics. Shoulders tick longer, the d-pad is lightest. */
    private void hapticForBit(int bit) {
        if (vibrator == null) return;
        int amp = hapticLevel == 0 ? 75 : hapticLevel == 1 ? 145 : 225;
        amp = clampInt(amp * hapticPct / 100, 10, 255);
        int ms;
        if (bit < 0) ms = 8;
        else if (bit == B_L || bit == B_R || bit == B_ZL || bit == B_ZR) ms = 18;
        else if (bit == B_PLUS || bit == B_MINUS || bit == B_HOME || bit == B_CAPTURE) ms = 7;
        else ms = 12;
        ms = clampInt(ms * hapticMs / 14, 4, 60);
        try {
            if (!vibrator.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 30) {
                VibrationEffect comp = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK,
                                Math.max(0.10f, amp / 255f * 0.60f), 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK,
                                Math.max(0.06f, amp / 255f * 0.85f), Math.max(2, ms - 6))
                        .compose();
                vibrator.vibrate(comp);
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp));
            }
        } catch (Throwable ignored) { }
    }

    private boolean isDown(int bit) { return (buttonBits & (1 << bit)) != 0; }

    private void setHatFromDpad(boolean pressed) {
        int dir = 0;
        if (dpadUp) dir |= 1;
        if (dpadRight) dir |= 2;
        if (dpadDown) dir |= 4;
        if (dpadLeft) dir |= 8;
        int next;
        switch (dir) {
            case 1: next = 0; break;
            case 3: next = 1; break;
            case 2: next = 2; break;
            case 6: next = 3; break;
            case 4: next = 4; break;
            case 12: next = 5; break;
            case 8: next = 6; break;
            case 9: next = 7; break;
            default: next = 8; break;
        }
        synchronized (reportLock) {
            if (hat == next) return;
            hat = next;
            buildAndQueue(true);
        }
        /* only make a sound when a direction becomes active, never on release */
        if (pressed && next != 8) feedbackPin(-1);
    }

    private void setDpad(int dir, boolean down) {
        switch (dir) {
            case C_UP: if (dpadUp == down) return; dpadUp = down; break;
            case C_RIGHT: if (dpadRight == down) return; dpadRight = down; break;
            case C_DOWN: if (dpadDown == down) return; dpadDown = down; break;
            case C_LEFT: if (dpadLeft == down) return; dpadLeft = down; break;
            default: return;
        }
        setHatFromDpad(down);
        view.invalidateControl(dir);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applyImmersiveMode();
        else releaseAll();
    }

    /** Full-screen gamepad: hide both system bars, keep a swipe to reveal. */
    private void applyImmersiveMode() {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                getWindow().setDecorFitsSystemWindows(false);
                android.view.WindowInsetsController controller = getWindow().getInsetsController();
                if (controller != null) {
                    controller.hide(WindowInsets.Type.systemBars());
                    controller.setSystemBarsBehavior(
                            android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                }
            } else {
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }
        } catch (Throwable ignored) { }
    }

    protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacks(safetyTick);
        stopHeartbeat();
        if (registerWatchdog != null) handler.removeCallbacks(registerWatchdog);
        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
        senderRunning = false;
        synchronized (sendLock) { sendLock.notifyAll(); }
        if (feedbackHandler != null) {
            try { feedbackHandler.getLooper().quitSafely(); } catch (Throwable ignored) { }
            feedbackHandler = null;
        }
        try { if (hid != null) hid.unregisterApp(); }
        catch (Exception ignored) { }
        unregisterBtEvents();
        super.onDestroy();
    }

    /* ---- HUD ------------------------------------------------------------ */
    private class PadView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG
                | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        /* Smooth, dithered blit of the cached pad. */
        private final Paint blit = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        private final RectF tmpRect = new RectF();
        /* Source / destination rects for the optional photo backdrop. */
        private final android.graphics.Rect photoSrc = new android.graphics.Rect();
        private final RectF photoDst = new RectF();
        private final float[] hsvBuf = new float[3];
        private final int[] pointerControl = new int[32];
        private int draggingControl = -1;

        private final float[][] pc = new float[C_CAPTURE + 1][3];
        /* Dynamic stick state: each stick remembers which finger grabbed it and
           where that finger landed, so input starts at zero and the whole range
           is reachable from any comfortable thumb position. */
        private final int[] stOwner = { -1, -1 };
        private final float[] stBaseX = new float[2];
        private final float[] stBaseY = new float[2];
        private final float[] stKnobX = new float[2];
        private final float[] stKnobY = new float[2];
        private int selectedControl = -1;

        /* The pad background is expensive to draw (anti-aliased circles and 18
           glyph bitmaps). Cache it and redraw it only when the layout changes.
           Stick moves then need just one bitmap blit, so Android never builds
           up a backlog of touch events - buttons stay instant. */
        private Bitmap staticLayer;
        private Canvas staticCanvas;
        private boolean staticDirty = true;
        private long lastRedrawMs;

        private int cachedW = -1, cachedH = -1;
        private float menuX, menuY, menuR;
        private float latX0, latX1, latY0, latY1;
        private String latencyText = "-- ms";
        private long latencyTextAt = 0;

        private float pickH = 0.6f, pickS = 0.85f, pickV = 0.85f;
        private Bitmap svBitmap;
        private int[] svPixels;
        private float svX0, svX1, svY0, svY1, hueX0, hueX1, hueY0, hueY1;
        private float pickUseX0, pickUseX1, pickUseY0, pickUseY1;
        private float pickResetX0, pickResetX1, pickResetY0, pickResetY1;
        private float xTap;

        private final Bitmap bmpA = BitmapFactory.decodeResource(getResources(), R.drawable.ic_a);
        private final Bitmap bmpB = BitmapFactory.decodeResource(getResources(), R.drawable.ic_b);
        private final Bitmap bmpX = BitmapFactory.decodeResource(getResources(), R.drawable.ic_x);
        private final Bitmap bmpY = BitmapFactory.decodeResource(getResources(), R.drawable.ic_y);
        private final Bitmap bmpL = BitmapFactory.decodeResource(getResources(), R.drawable.ic_l);
        private final Bitmap bmpR = BitmapFactory.decodeResource(getResources(), R.drawable.ic_r);
        private final Bitmap bmpZL = BitmapFactory.decodeResource(getResources(), R.drawable.ic_zl);
        private final Bitmap bmpZR = BitmapFactory.decodeResource(getResources(), R.drawable.ic_zr);
        private final Bitmap bmpPlus = BitmapFactory.decodeResource(getResources(), R.drawable.ic_plus);
        private final Bitmap bmpMinus = BitmapFactory.decodeResource(getResources(), R.drawable.ic_minus);
        private final Bitmap bmpHome = BitmapFactory.decodeResource(getResources(), R.drawable.ic_home);
        private final Bitmap bmpCapture = BitmapFactory.decodeResource(getResources(), R.drawable.ic_capture);
        private final Bitmap bmpUp = BitmapFactory.decodeResource(getResources(), R.drawable.ic_dup);
        private final Bitmap bmpRight = BitmapFactory.decodeResource(getResources(), R.drawable.ic_dright);
        private final Bitmap bmpDown = BitmapFactory.decodeResource(getResources(), R.drawable.ic_ddown);
        private final Bitmap bmpLeft = BitmapFactory.decodeResource(getResources(), R.drawable.ic_dleft);
        private final Bitmap bmpL3 = BitmapFactory.decodeResource(getResources(), R.drawable.ic_l3);
        private final Bitmap bmpR3 = BitmapFactory.decodeResource(getResources(), R.drawable.ic_r3);

        /* Face order: X, Y, A, B. System order: L, R, ZL, ZR, -, +, Home, Capture.
           Nintendo uses the original assets; Xbox / PlayStation use generated
           64x64 PNG assets from res/drawable-nodpi. */
        private final Bitmap[][] styleFace = new Bitmap[3][4];
        private final Bitmap[][] styleSys = new Bitmap[3][8];
        /* new Bitmap[3][4] creates three non-null rows of nulls, so a
           null-row check could never work - that is why Xbox/PS buttons were
           invisible. This flag is the real "already decoded" marker. */
        private final boolean[] styleReady = new boolean[STYLE_NAMES.length];

        private Bitmap asset(int id) { return BitmapFactory.decodeResource(getResources(), id); }

        PadView(Context context) {
            super(context);
            for (int i = 0; i < pointerControl.length; i++) pointerControl[i] = -1;
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(4f);
            blit.setFilterBitmap(false);
            styleFace[0] = new Bitmap[] { bmpX, bmpY, bmpA, bmpB };
            styleSys[0] = new Bitmap[] {
                bmpL, bmpR, bmpZL, bmpZR, bmpMinus, bmpPlus, bmpHome, bmpCapture
            };
            /* Xbox / PlayStation assets are decoded on first use. A Nintendo
               player never pays for 24 extra bitmaps at startup. */
        }

        private void ensureStyle(int style) {
            if (style <= 0 || style >= STYLE_NAMES.length) return;
            if (styleReady[style]) return;
            styleReady[style] = true;
            if (style == 1) {
                styleFace[1] = new Bitmap[] {
                    asset(R.drawable.xb_x), asset(R.drawable.xb_y),
                    asset(R.drawable.xb_a), asset(R.drawable.xb_b)
                };
                styleSys[1] = new Bitmap[] {
                    asset(R.drawable.xb_l), asset(R.drawable.xb_r),
                    asset(R.drawable.xb_zl), asset(R.drawable.xb_zr),
                    asset(R.drawable.xb_minus), asset(R.drawable.xb_plus),
                    asset(R.drawable.xb_home), asset(R.drawable.xb_capture)
                };
            } else {
                styleFace[2] = new Bitmap[] {
                    asset(R.drawable.ps_x), asset(R.drawable.ps_y),
                    asset(R.drawable.ps_a), asset(R.drawable.ps_b)
                };
                styleSys[2] = new Bitmap[] {
                    asset(R.drawable.ps_l), asset(R.drawable.ps_r),
                    asset(R.drawable.ps_zl), asset(R.drawable.ps_zr),
                    asset(R.drawable.ps_minus), asset(R.drawable.ps_plus),
                    asset(R.drawable.ps_home), asset(R.drawable.ps_capture)
                };
            }
        }

        private Bitmap faceBmp(int i) {
            ensureStyle(buttonStyle);
            return styleFace[buttonStyle][i];
        }

        private Bitmap sysBmp(int i) {
            ensureStyle(buttonStyle);
            return styleSys[buttonStyle][i];
        }

        private void markStaticDirty() { staticDirty = true; }

        void beginLayoutEdit() {
            clearPointers();
            selectedControl = -1;
            draggingControl = -1;
            layoutEdit = true;
            invalidate();
        }

        void endLayoutEdit() {
            clearPointers();
            selectedControl = -1;
            draggingControl = -1;
            layoutEdit = false;
            markStaticDirty();
            invalidate();
        }

        void setSelected(int control) {
            selectedControl = control;
            if (layoutEdit) refreshEditHint();
            invalidate();
        }

        int getSelected() { return selectedControl; }

        float getScale(int control) {
            return control > 0 && control < customScale.length ? customScale[control] : 1f;
        }

        boolean isEditing() { return layoutEdit; }

        /** Drawing is throttled to ~40 fps while a stick moves. HID reporting is
            NOT throttled here - it still runs on every touch event, so a button
            press is never stuck behind a queue of stick redraws. */
        private void redraw(boolean immediate) {
            long now = android.os.SystemClock.uptimeMillis();
            if (!immediate && now - lastRedrawMs < 16) return;
            lastRedrawMs = now;
            invalidate();
        }

        private int controlForBit(int bit) {
            switch (bit) {
                case B_A: return C_A;
                case B_B: return C_B;
                case B_X: return C_X;
                case B_Y: return C_Y;
                case B_L: return C_L;
                case B_R: return C_R;
                case B_ZL: return C_ZL;
                case B_ZR: return C_ZR;
                case B_PLUS: return C_PLUS;
                case B_MINUS: return C_MINUS;
                case B_HOME: return C_HOME;
                case B_CAPTURE: return C_CAPTURE;
                case B_L3: return C_L3;
                case B_R3: return C_R3;
                default: return -1;
            }
        }

        private void invalidateButton(int bit) {
            int control = controlForBit(bit);
            if (control > 0) invalidateControl(control);
            else invalidate();
        }

        private void invalidateControl(int id) {
            if (id <= 0 || id >= pc.length || getWidth() <= 0 || getHeight() <= 0) {
                invalidate();
                return;
            }
            float[] p = pos(id);
            float r = p[2] * 1.55f + m() * 0.025f;
            invalidate((int) (p[0] - r), (int) (p[1] - r),
                    (int) (p[0] + r), (int) (p[1] + r));
        }

        private void invalidateStick(int s) {
            int ctl = s == 0 ? C_LSTICK : C_RSTICK;
            float[] p = pos(ctl);
            float r = p[2] * 2.1f + m() * 0.035f;
            float cx = stOwner[s] >= 0 ? stBaseX[s] : p[0];
            float cy = stOwner[s] >= 0 ? stBaseY[s] : p[1];
            float left = Math.min(p[0], cx) - r;
            float top = Math.min(p[1], cy) - r;
            float right = Math.max(p[0], cx) + r;
            float bottom = Math.max(p[1], cy) + r;
            invalidate((int) left, (int) top, (int) right, (int) bottom);
        }

        private void redrawStick(int s) {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - lastRedrawMs < 16) return;
            lastRedrawMs = now;
            invalidateStick(s);
        }

        private void clearPointer(int pid) {
            if (pid >= 0 && pid < pointerControl.length) pointerControl[pid] = -1;
        }

        private void clearPointers() {
            for (int i = 0; i < pointerControl.length; i++) pointerControl[i] = -1;
            draggingControl = -1;
            for (int s = 0; s < 2; s++) {
                stOwner[s] = -1;
                int ctl = s == 0 ? C_LSTICK : C_RSTICK;
                stBaseX[s] = pc[ctl][0];
                stBaseY[s] = pc[ctl][1];
                stKnobX[s] = pc[ctl][0];
                stKnobY[s] = pc[ctl][1];
            }
        }

        private boolean hasNoPointers() {
            for (int i = 0; i < pointerControl.length; i++) {
                if (pointerControl[i] >= 0) return false;
            }
            return true;
        }

        /** Release the HID state owned by one control (used by self-healing). */
        private void releaseControl(int control) {
            if (control == C_LSTICK) {
                releaseStick(control);
                lx = ly = 0f;
                send();
                invalidate();
            } else if (control == C_RSTICK) {
                releaseStick(control);
                rx = ry = 0f;
                send();
                invalidate();
            } else if (control >= C_UP && control <= C_LEFT) {
                setDpad(control, false);
            } else {
                int bit = bitFor(control);
                if (bit >= 0) setButton(bit, false);
            }
        }

        /** If Android drops an UP event, the next MOVE tells us which pointers
            really exist. Any owner not present is released immediately. */
        private void reconcilePointers(MotionEvent event) {
            int present = 0;
            int n = event.getPointerCount();
            for (int i = 0; i < n; i++) {
                int id = event.getPointerId(i);
                if (id >= 0 && id < pointerControl.length) present |= (1 << id);
            }
            for (int pid = 0; pid < pointerControl.length; pid++) {
                int control = pointerControl[pid];
                if (control >= 0 && (present & (1 << pid)) == 0) {
                    pointerControl[pid] = -1;
                    releaseControl(control);
                }
            }
        }

        private float m() { return Math.min(getWidth(), getHeight()) * (uiScalePct / 100f); }
        private float sr() { return m() * 0.105f * (stickScalePct / 100f); }
        private float br() { return m() * 0.041f * (buttonPct / 100f); }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            recompute();
        }

        private void recompute() {
            float w = getWidth(), h = getHeight(), mm = m();
            if (w <= 0 || h <= 0) return;
            cachedW = (int) w;
            cachedH = (int) h;
            float r = sr();
            float faceR = br();
            float shoulderR = mm * 0.052f * (buttonPct / 100f);
            float smallR = mm * 0.030f * (buttonPct / 100f);
            float faceOff = mm * 0.095f;
            float lsr = r * customScale[C_LSTICK], rsr = r * customScale[C_RSTICK];
            set(C_LSTICK, w * 0.28f, h * 0.64f, r);
            set(C_RSTICK, w * 0.72f, h * 0.64f, r);
            set(C_L3, pc[C_LSTICK][0], Math.min(h * 0.93f, pc[C_LSTICK][1] + lsr + mm * 0.045f), mm * 0.026f);
            set(C_R3, pc[C_RSTICK][0], Math.min(h * 0.93f, pc[C_RSTICK][1] + rsr + mm * 0.045f), mm * 0.026f);
            /* Keep the whole D-pad / face cluster inside the safe area. The old
               code clamped each button after placement, which squashed the
               cross (and could put X/A on top of each other) on narrow phones. */
            float safeX = mm * 0.06f;
            float dpadCx = Math.max(w * 0.10f, safeX + faceOff + faceR);
            float faceCx = Math.min(w * 0.90f, w - safeX - faceOff - faceR);
            set(C_UP, dpadCx, h * 0.42f, faceR);
            set(C_RIGHT, dpadCx + faceOff, h * 0.52f, faceR);
            set(C_DOWN, dpadCx, h * 0.62f, faceR);
            set(C_LEFT, dpadCx - faceOff, h * 0.52f, faceR);
            set(C_X, faceCx, h * 0.42f, faceR);
            set(C_A, faceCx + faceOff, h * 0.52f, faceR);
            set(C_B, faceCx, h * 0.62f, faceR);
            set(C_Y, faceCx - faceOff, h * 0.52f, faceR);
            set(C_L, w * 0.07f, h * 0.16f, shoulderR);
            set(C_R, w * 0.93f, h * 0.16f, shoulderR);
            set(C_ZL, w * 0.07f, h * 0.27f, shoulderR * 0.82f);
            set(C_ZR, w * 0.93f, h * 0.27f, shoulderR * 0.82f);
            set(C_PLUS, w * 0.56f, h * 0.28f, smallR);
            set(C_MINUS, w * 0.44f, h * 0.28f, smallR);
            set(C_HOME, w * 0.47f, h * 0.16f, smallR);
            set(C_CAPTURE, w * 0.53f, h * 0.16f, smallR);
            for (int i = 1; i <= C_CAPTURE; i++) {
                if (!Float.isNaN(customPos[i][0])) pc[i][0] = customPos[i][0] * w;
                if (!Float.isNaN(customPos[i][1])) pc[i][1] = customPos[i][1] * h;
                pc[i][0] = Math.max(mm * 0.04f, Math.min(w - mm * 0.04f, pc[i][0]));
                pc[i][1] = Math.max(h * 0.14f, Math.min(h * 0.88f, pc[i][1]));
                pc[i][2] *= customScale[i];
            }
            for (int s = 0; s < 2; s++) {
                if (stOwner[s] < 0) {
                    int ctl = s == 0 ? C_LSTICK : C_RSTICK;
                    stBaseX[s] = pc[ctl][0];
                    stBaseY[s] = pc[ctl][1];
                }
            }
            /* Arabic flips the whole deck: MENU on the right, the latency card
               on the left, exactly like the drawer opens from the right. */
            boolean menuRight = Strings.arabic ^ menuLeft;
            menuX = menuRight ? w - mm * 0.075f : mm * 0.075f;
            /* A little higher, so the word under the button is never cut by
               the bottom edge on a phone with a gesture bar. */
            menuY = h - mm * 0.105f;
            menuR = mm * 0.045f * (menuScalePct / 100f);
            latX0 = Strings.arabic ? w * 0.02f : w * 0.84f;
            latX1 = Strings.arabic ? w * 0.16f : w * 0.98f;
            latY0 = h * 0.88f; latY1 = h * 0.965f;
            staticDirty = true;
        }

        private void set(int id, float x, float y, float r) {
            pc[id][0] = x;
            pc[id][1] = y;
            pc[id][2] = r;
        }

        private float[] pos(int control) {
            if (cachedW != (int) getWidth() || cachedH != (int) getHeight()) recompute();
            return pc[control];
        }

        /** Buttons/shoulders/system keys only - sticks are handled separately. */
        private int hitNonStick(float x, float y) {
            for (int id = C_L3; id <= C_CAPTURE; id++) {
                float[] p = pos(id);
                float dx = x - p[0], dy = y - p[1];
                if (dx * dx + dy * dy <= p[2] * p[2]) return id;
            }
            return -1;
        }

        private int hit(float x, float y) {
            for (int id = C_LSTICK; id <= C_CAPTURE; id++) {
                float[] p = pos(id);
                float dx = x - p[0], dy = y - p[1];
                if (dx * dx + dy * dy <= p[2] * p[2]) return id;
            }
            return -1;
        }

        /** Which stick zone contains this point: 0 = left, 1 = right, -1 = none.
            The grab zone is much larger than the drawn ring so a thumb that
            lands a bit off still works - like a real analogue stick. */
        private int stickAt(float x, float y) {
            for (int s = 0; s < 2; s++) {
                int ctl = s == 0 ? C_LSTICK : C_RSTICK;
                float[] p = pos(ctl);
                float rr = p[2] * 2.0f;
                float dx = x - p[0], dy = y - p[1];
                if (dx * dx + dy * dy <= rr * rr) return s;
            }
            return -1;
        }

        /** Keep the virtual zero close to the drawn stick. A thumb may land
            off-centre, but its landing point can never be more than 42% of a
            radius away - otherwise tiny hand movements look like random
            steering and the stick never feels centred. */
        private void setStickBase(int s, float x, float y) {
            float[] p = pos(s == 0 ? C_LSTICK : C_RSTICK);
            /* Floating mode: the virtual zero appears exactly under the thumb,
               like an Android game. Real mode keeps the zero near the ring. */
            float lim = floatingStick ? p[2] * 1.90f : p[2] * 0.42f;
            stBaseX[s] = Math.max(p[0] - lim, Math.min(p[0] + lim, x));
            stBaseY[s] = Math.max(p[1] - lim, Math.min(p[1] + lim, y));
            stKnobX[s] = stBaseX[s];
            stKnobY[s] = stBaseY[s];
        }

        private void stick(int id, float x, float y) {
            int s = (id == C_LSTICK) ? 0 : 1;
            float[] p = pos(id);
            /* Real mode: 1.35 radii of travel from a centred virtual zero.
               Floating mode: one radius reaches 100%, but the knob keeps
               following the thumb far outside the ring (up to 1.8 radii). */
            float range = stickRangePct / 100f;
            float max = Math.max(1f, p[2] * (floatingStick ? 1.0f : 1.35f) * range);
            float dx = (x - stBaseX[s]) / max;
            float dy = (y - stBaseY[s]) / max;
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            if (len > 1f) { dx /= len; dy /= len; }
            if (floatingStick) {
                /* Normal mobile game feel: the knob slides INSIDE the base
                   circle and stops at its edge, while the finger may keep
                   moving outside. No floating-outside-ring weirdness. */
                float knobMax = Math.max(1f, p[2] * (stickFree
                        ? 0.58f + stickFreePct * 0.010f : 0.58f));
                /* The knob must follow what the host receives, not the raw
                   finger delta: this is the Invert X / Invert Y visual fix. */
                float kx = (invertX ? -dx : dx) * max;
                float ky = (invertY ? -dy : dy) * max;
                float kl = (float) Math.sqrt(kx * kx + ky * ky);
                if (kl > knobMax) { kx = kx / kl * knobMax; ky = ky / kl * knobMax; }
                stKnobX[s] = stBaseX[s] + kx;
                stKnobY[s] = stBaseY[s] + ky;
            }
            /* Snap micro-jitter to true zero before the deadzone. */
            if (Math.abs(dx) < 0.012f) dx = 0f;
            if (Math.abs(dy) < 0.012f) dy = 0f;
            synchronized (reportLock) {
                if (s == 0) { lx = dx; ly = dy; }
                else { rx = dx; ry = dy; }
                buildAndQueue();
            }
            /* Light-speed path: no queue hop when the link is idle. */
            flushNow();
            redrawStick(s);
            if (hapticStick) {
                long now = System.currentTimeMillis();
                if (len > 0.30f && now - lastStickHapticMs[s] > 95) {
                    lastStickHapticMs[s] = now;
                    final int sIdx = s;
                    feedbackHandler.post(new Runnable() {
                        @Override public void run() { tick(sIdx == 0 ? 0.35f : 0.55f); }
                    });
                }
            }
        }

        private void releaseStick(int id) {
            int s = (id == C_LSTICK) ? 0 : 1;
            stOwner[s] = -1;
            float[] p = pos(id);
            stBaseX[s] = p[0];
            stBaseY[s] = p[1];
            stKnobX[s] = p[0];
            stKnobY[s] = p[1];
        }

        private int bitFor(int control) {
            switch (control) {
                case C_A: return B_A;
                case C_B: return B_B;
                case C_X: return B_X;
                case C_Y: return B_Y;
                case C_L: return B_L;
                case C_R: return B_R;
                case C_ZL: return B_ZL;
                case C_ZR: return B_ZR;
                case C_PLUS: return B_PLUS;
                case C_MINUS: return B_MINUS;
                case C_HOME: return B_HOME;
                case C_CAPTURE: return B_CAPTURE;
                case C_L3: return B_L3;
                case C_R3: return B_R3;
                default: return -1;
            }
        }




        private int clamp(int v, int lo, int hi) {
            return v < lo ? lo : v > hi ? hi : v;
        }


        private void openColorPicker() {
            int c = bg();
            Color.RGBToHSV(Color.red(c), Color.green(c), Color.blue(c), hsvBuf);
            pickH = hsvBuf[0];
            pickS = hsvBuf[1];
            pickV = hsvBuf[2];
            regenSv();
            screen = SCREEN_COLOR;
        }

        private void regenSv() {
            int w = 256, h = 256;
            if (svBitmap == null || svBitmap.getWidth() != w) {
                svBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            }
            if (svPixels == null || svPixels.length != w * h) svPixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                float v = 1f - (float) y / (h - 1);
                for (int x = 0; x < w; x++) {
                    hsvBuf[0] = pickH;
                    hsvBuf[1] = (float) x / (w - 1);
                    hsvBuf[2] = v;
                    svPixels[y * w + x] = Color.HSVToColor(hsvBuf);
                }
            }
            svBitmap.setPixels(svPixels, 0, w, 0, 0, w, h);
        }


        private float clampFloat(float v, float lo, float hi) {
            return v < lo ? lo : v > hi ? hi : v;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            lastEventMs = event.getEventTime();
            lastActivityMs = SystemClock.uptimeMillis();
            if (snoozed) {
                wakeFromSnooze();
                return true;
            }
            int action = event.getActionMasked();
            /* Gamepad input must not wait for Android's batched dispatch. */
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                requestUnbufferedDispatch(event);
            }
            int index = event.getActionIndex();
            int pid = event.getPointerId(index);
            if (pid < 0 || pid >= pointerControl.length) return true;
            float x = event.getX(index), y = event.getY(index);
            boolean up = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                || action == MotionEvent.ACTION_CANCEL;

            /* A cancelled gesture must never leave a stick or button latched. */
            if (action == MotionEvent.ACTION_CANCEL) {
                releaseAll();
                return true;
            }
            /* If a finger lifts while a menu is open, drop ownership for good. */
            if (up && screen != SCREEN_PAD) {
                clearPointer(pid);
                return true;
            }

            /* The native panel sits on top and consumes its own touches. A pad
               touch can never reach a button behind the menu. */
            if (screen != SCREEN_PAD) return true;

            /* Move-controls mode: never send HID, just reposition a control. */
            if (layoutEdit) {
                float dx = x - menuX, dy = y - menuY;
                if (dx * dx + dy * dy <= menuR * menuR * 2.2f) {
                    exitLayoutEdit(true);
                    return true;
                }
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                    int c = hit(x, y);
                    draggingControl = c > 0 ? c : -1;
                    setSelected(draggingControl);
                    if (draggingControl > 0) invalidate();
                    return true;
                }
                if (action == MotionEvent.ACTION_MOVE && draggingControl > 0) {
                    float w = getWidth(), h = getHeight();
                    /* Snap to a 40 x 25 grid, then to another control when it is
                       almost aligned - so two buttons line up perfectly. */
                    float nx = Math.round(clampFloat(x / w, 0.04f, 0.96f) / 0.025f) * 0.025f;
                    float ny = Math.round(clampFloat(y / h, 0.14f, 0.88f) / 0.04f) * 0.04f;
                    float tol = m() * 0.022f;
                    for (int other = 1; other <= C_CAPTURE; other++) {
                        if (other == draggingControl) continue;
                        float[] op = pos(other);
                        if (Math.abs(nx * w - op[0]) < tol) nx = op[0] / w;
                        if (Math.abs(ny * h - op[1]) < tol) ny = op[1] / h;
                    }
                    customPos[draggingControl][0] = clampFloat(nx, 0.04f, 0.96f);
                    customPos[draggingControl][1] = clampFloat(ny, 0.14f, 0.88f);
                    recompute();
                    invalidate();
                    return true;
                }
                if (up && draggingControl > 0) {
                    /* Stay in edit mode: one drag must not end the whole editor.
                       Select another control or press DONE on the toolbar. */
                    draggingControl = -1;
                    clearPointers();
                    saveConfig();
                    invalidate();
                }
                return true;
            }

            /* Self-heal before doing anything: release pointers that Android
               no longer reports as present (a missed UP event). */
            if (screen == SCREEN_PAD) reconcilePointers(event);

            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                float dx = x - menuX, dy = y - menuY;
                if (dx * dx + dy * dy <= menuR * menuR * 2.2f) {
                    /* One tap always opens the menu. The old 3-second hold in
                       focus mode looked like a dead button. */
                    if (focusMode) {
                        focusMode = false;
                        saveConfig();
                        applyImmersiveMode();
                    }
                    showPanel(SCREEN_MENU);
                    return true;
                }
                if (x >= latX0 && x <= latX1 && y >= latY0 && y <= latY1) {
                    showLatency = !showLatency;
                    saveConfig();
                    invalidate();
                    return true;
                }
                /* Buttons win over the stick grab zone, so a bigger zone can
                   never steal a button press. */
                int bctl = hitNonStick(x, y);
                int sidx = bctl < 0 ? stickAt(x, y) : -1;
                int newControl = sidx >= 0 ? (sidx == 0 ? C_LSTICK : C_RSTICK) : bctl;

                /* A repeated DOWN for a control this finger already owns is
                   NOT a new press. Ignore it - this is the double-press bug. */
                int oldControl = pointerControl[pid];
                if (oldControl >= 0 && oldControl == newControl && newControl > 0) return true;
                if (oldControl >= 0) releaseControl(oldControl);

                if (sidx >= 0) {
                    int sc = sidx == 0 ? C_LSTICK : C_RSTICK;
                    for (int i = 0; i < pointerControl.length; i++) {
                        if (i != pid && pointerControl[i] == sc) return true;
                    }
                    pointerControl[pid] = sc;
                    stOwner[sidx] = pid;
                    setStickBase(sidx, x, y);
                    synchronized (reportLock) {
                        if (sidx == 0) { lx = ly = 0f; } else { rx = ry = 0f; }
                        buildAndQueue();
                    }
                    invalidateStick(sidx);
                    return true;
                }

                int control = bctl;
                /* HARD GUARD: one real control can only be owned by one finger */
                if (control > 0) {
                    for (int i = 0; i < pointerControl.length; i++) {
                        if (i != pid && pointerControl[i] == control) return true;
                    }
                }
                pointerControl[pid] = control;
                if (control == C_LSTICK || control == C_RSTICK) {
                    stick(control, x, y);
                } else if (control >= C_UP && control <= C_LEFT) {
                    setDpad(control, true);
                } else {
                    int bit = bitFor(control);
                    if (bit >= 0) setButton(bit, true);
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    int id = event.getPointerId(i);
                    if (id < 0 || id >= pointerControl.length) continue;
                    int control = pointerControl[id];
                    if (control == C_LSTICK || control == C_RSTICK) {
                        stick(control, event.getX(i), event.getY(i));
                    }
                }
            } else if (up) {
                handler.removeCallbacks(focusExit);
                int control = pointerControl[pid];
                pointerControl[pid] = -1;
                if (control == C_LSTICK || control == C_RSTICK) {
                    releaseStick(control);
                    synchronized (reportLock) {
                        if (control == C_LSTICK) { lx = ly = 0f; }
                        else { rx = ry = 0f; }
                        buildAndQueue();
                    }
                    invalidateStick(control == C_LSTICK ? 0 : 1);
                } else if (control >= C_UP && control <= C_LEFT) {
                    setDpad(control, false);
                } else {
                    int bit = bitFor(control);
                    if (bit >= 0) setButton(bit, false);
                }
            }
            return true;
        }

        /* ---- drawing ----------------------------------------------------- */
        private void glyph(Canvas c, float x, float y, float r, Bitmap b, boolean on) {
            float size = r * 2.15f;
            tmpRect.set(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f);
            if (buttons3d) {
                /* Moulded cap: contact shadow, bezel, dome and specular top.
                   Pressing shrinks the cap by 4.5%, removes the lift and adds an
                   inner shadow, so the press reads as real travel. */
                float press = on ? 0.955f : 1f;
                float cap = r * 1.16f * press;
                float lift = on ? 0f : Math.max(2f, r * 0.10f);
                paint.setStyle(Paint.Style.FILL);
                if (!on) {
                    paint.setColor(0x70000000);
                    c.drawCircle(x, y + lift * 2.05f, cap * 0.99f, paint);
                    paint.setColor(0x2E000000);
                    c.drawCircle(x, y + lift * 1.22f, cap * 1.09f, paint);
                }
                RadialGradient capG = new RadialGradient(
                        x - cap * 0.34f, y + lift - cap * 0.46f, cap * 1.80f,
                        blend(panel(), 0xFFFFFFFF, on ? 0.20f : 0.66f),
                        blend(panel(), 0xFF000000, on ? 0.66f : 0.44f),
                        Shader.TileMode.CLAMP);
                paint.setShader(capG);
                c.drawCircle(x, y + lift * 0.55f, cap, paint);
                paint.setShader(null);
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setStrokeWidth(Math.max(1f, r * 0.048f));
                stroke.setColor(blend(panel(), 0xFFFFFFFF, on ? 0.10f : 0.34f));
                c.drawCircle(x, y + lift * 0.55f, cap - stroke.getStrokeWidth() / 2f, stroke);
                if (on) {
                    stroke.setStrokeWidth(Math.max(1f, r * 0.075f));
                    stroke.setColor(0x3D000000);
                    c.drawCircle(x, y + r * 0.02f, cap * 0.80f, stroke);
                } else {
                    paint.setColor(0x26FFFFFF);
                    c.drawCircle(x - cap * 0.20f, y + lift - cap * 0.34f,
                            cap * 0.44f, paint);
                }
                stroke.setStyle(Paint.Style.FILL);
                if (b != null) {
                    float gsize = r * 2.02f * (on ? 0.97f : 1f);
                    tmpRect.set(x - gsize / 2f, y + lift * 0.55f - gsize / 2f,
                            x + gsize / 2f, y + lift * 0.55f + gsize / 2f);
                    int oldAlpha = paint.getAlpha();
                    paint.setAlpha(on ? 225 : 255);
                    c.drawBitmap(b, null, tmpRect, paint);
                    paint.setAlpha(oldAlpha);
                }
                return;
            }
            if (on) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.argb(85, 255, 255, 255));
                c.drawCircle(x, y, r * 1.22f, paint);
            }
            if (b != null) c.drawBitmap(b, null, tmpRect, paint);
        }

        private Bitmap stickArt(boolean base) {
            Bitmap[] cache = base ? stickBaseBmps : stickKnobBmps;
            int i = stickStyleOverride >= 0 ? stickStyleOverride
                    : Math.max(0, Math.min(2, buttonStyle));
            if (cache[i] == null || cache[i].isRecycled()) {
                int id;
                if (i == 1) id = base ? R.drawable.stick_xb_base : R.drawable.stick_xb_knob;
                else if (i == 2) id = base ? R.drawable.stick_ps_base : R.drawable.stick_ps_knob;
                else id = base ? R.drawable.stick_nin_base : R.drawable.stick_nin_knob;
                cache[i] = BitmapFactory.decodeResource(getResources(), id);
            }
            return cache[i];
        }

        /** The 3D well. One image per controller style, drawn into the static
            layer, so a playing pad pays nothing for it. */
        private void drawStickBase(Canvas c, float x, float y, float r) {
            Bitmap b = stickArt(true);
            if (b != null) {
                float size = r * 2.26f;
                tmpRect.set(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f);
                c.drawBitmap(b, null, tmpRect, blit);
                return;
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(panel(), 0xFF000000, 0.30f));
            c.drawCircle(x, y, r, paint);
            stroke.setColor(blend(accent(), 0xFFFFFFFF, 0.20f));
            stroke.setStrokeWidth(Math.max(2f, m() * 0.004f));
            c.drawCircle(x, y, r, stroke);
        }

        /** The 3D cap. No inner mini-circle: one solid, shaded thumb. */
        private void knob(Canvas c, float x, float y, float r) {
            Bitmap b = stickArt(false);
            if (b != null) {
                float size = r * 2.40f;
                tmpRect.set(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f);
                c.drawBitmap(b, null, tmpRect, blit);
                return;
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(accent(), panel(), 0.34f));
            c.drawCircle(x, y, r, paint);
            stroke.setColor(blend(accent(), 0xFFFFFFFF, 0.34f));
            stroke.setStrokeWidth(Math.max(2f, m() * 0.0035f));
            c.drawCircle(x, y, r * 0.94f, stroke);
        }

        private void circle(Canvas c, float x, float y, float r, int color) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            c.drawCircle(x, y, r, paint);
        }



        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            c.drawColor(bg());
            /* The pad is always the only canvas layer. Menus, settings and the
               colour picker are native Android views in a separate overlay, so
               they cannot bleed onto the buttons behind them. */
            drawPad(c);
        }

        /** Everything that never changes while playing, drawn once into a cache. */
        private void drawStaticPad() {
            float mm = m();
            Canvas c = staticCanvas;
            float w = getWidth(), h = getHeight();
            float[] ls = pos(C_LSTICK), rs = pos(C_RSTICK);

            /* Backdrop: the user's photo when one is set, otherwise a tinted
               radial glow. Both are cached with the pad, so play stays cheap. */
            if (bgBitmap != null && !bgBitmap.isRecycled()
                    && bgBitmap.getWidth() > 0 && bgBitmap.getHeight() > 0) {
                float bw = bgBitmap.getWidth(), bh = bgBitmap.getHeight();
                float cover = Math.max(w / bw, h / bh) * (bgZoomPct / 100f);
                float sw = Math.min(bw, w / cover), sh = Math.min(bh, h / cover);
                float sx = Math.max(0f, (bw - sw) * bgFx);
                float sy = Math.max(0f, (bh - sh) * bgFy);
                photoSrc.set((int) sx, (int) sy, (int) (sx + sw), (int) (sy + sh));
                photoDst.set(0f, 0f, w, h);
                paint.setShader(null);
                paint.setStyle(Paint.Style.FILL);
                c.drawBitmap(bgBitmap, photoSrc, photoDst, paint);
                paint.setColor(Color.argb(Math.round(bgDimPct * 2.55f), 0, 0, 0));
                c.drawRect(0f, 0f, w, h, paint);
                RadialGradient vignette = new RadialGradient(w * 0.5f, h * 0.5f,
                        Math.max(w, h) * 0.66f, 0x00000000,
                        blend(bg(), 0xFF000000, 0.62f), Shader.TileMode.CLAMP);
                paint.setShader(vignette);
                c.drawRect(0f, 0f, w, h, paint);
                paint.setShader(null);
            } else {
                LinearGradient deck = new LinearGradient(0f, 0f, 0f, h,
                        bg(), bgBottom(), Shader.TileMode.CLAMP);
                paint.setShader(deck);
                paint.setStyle(Paint.Style.FILL);
                c.drawRect(0f, 0f, w, h, paint);
                RadialGradient glow = new RadialGradient(w * 0.5f, h * 0.30f,
                        Math.max(w, h) * 0.74f, blend(accent(), bg(), 0.72f), 0x00000000,
                        Shader.TileMode.CLAMP);
                paint.setShader(glow);
                c.drawRect(0f, 0f, w, h, paint);
                paint.setShader(null);
            }

            /* Real 3D stick wells, one art set per controller style. */
            drawStickBase(c, ls[0], ls[1], ls[2]);
            drawStickBase(c, rs[0], rs[1], rs[2]);

            /* No top line and no brand text: the deck stays clean. */

            int[][] ctl = {
                { C_UP, C_RIGHT, C_DOWN, C_LEFT, C_X, C_Y, C_A, C_B },
                { C_L, C_R, C_ZL, C_ZR, C_MINUS, C_PLUS, C_HOME, C_CAPTURE, C_L3, C_R3 }
            };
            Bitmap[] bmp = {
                bmpUp, bmpRight, bmpDown, bmpLeft,
                faceBmp(0), faceBmp(1), faceBmp(2), faceBmp(3),
                sysBmp(0), sysBmp(1), sysBmp(2), sysBmp(3),
                sysBmp(4), sysBmp(5), sysBmp(6), sysBmp(7),
                bmpL3, bmpR3
            };
            for (int group = 0; group < ctl.length; group++) {
                for (int i = 0; i < ctl[group].length; i++) {
                    float[] p = pos(ctl[group][i]);
                    glyph(c, p[0], p[1], p[2], bmp[group == 0 ? i : i + 8], false);
                }
            }

            /* MENU button: raised 3D gradient disc with a darker lip and
               white bars (same drawing as R-Controlatron pad.rs). */
            float mr = menuR;
            float mcx = menuX, mcy = menuY;
            float mdepth = Math.max(mr * 0.18f, mm * 0.008f);
            paint.setShader(null);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x66000000);
            c.drawCircle(mcx, mcy + mdepth * 1.35f, mr * 1.04f, paint);
            paint.setColor(blend(accent(), 0xFF000000, 0.40f));
            c.drawCircle(mcx, mcy + mdepth, mr, paint);
            float faceCy = mcy - mdepth * 0.15f;
            RadialGradient mface = new RadialGradient(
                    mcx - mr * 0.38f, faceCy - mr * 0.48f, mr * 1.55f,
                    new int[] { blend(accent(), 0xFFFFFFFF, 0.42f), accent(),
                            blend(accent(), 0xFF000000, 0.22f) },
                    new float[] { 0f, 0.55f, 1f }, Shader.TileMode.CLAMP);
            paint.setShader(mface);
            c.drawCircle(mcx, faceCy, mr * 0.93f, paint);
            paint.setShader(null);
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(Math.max(2f, mr * 0.17f));
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStyle(Paint.Style.STROKE);
            float lw = mr * 0.90f;
            for (int i = -1; i <= 1; i++) {
                float yy = faceCy + i * mr * 0.34f;
                c.drawLine(mcx - lw / 2f, yy, mcx + lw / 2f, yy, paint);
            }
            paint.setStrokeCap(Paint.Cap.BUTT);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(blend(textColor(), bg(), 0.20f));
            paint.setTextSize(mm * 0.013f);
            paint.setTextAlign(Paint.Align.CENTER);
            c.drawText(focusMode
                    ? T.tr(Strings.lang, "TAP TO EXIT", "اضغط للخروج")
                    : T.tr(Strings.lang, "MENU", "القائمة"),
                    menuX, menuY + menuR + mm * 0.024f, paint);
        }

        /** Only a pressed control is redrawn on top of the cached layer. */
        private void overlay(Canvas c, int control, Bitmap bmp, boolean on) {
            if (!on) return;
            float[] p = pos(control);
            glyph(c, p[0], p[1], p[2], bmp, true);
        }

        private void drawPad(Canvas c) {
            float w = getWidth(), h = getHeight(), mm = m();
            if (w <= 0 || h <= 0) return;

            int iw = (int) w, ih = (int) h;
            if (staticLayer == null || staticLayer.getWidth() != iw || staticLayer.getHeight() != ih) {
                /* ARGB_8888 keeps the radial glow and brand text clean on
                   modern phones; Android 9+ has ample memory for one layer. */
                staticLayer = Bitmap.createBitmap(iw, ih, Bitmap.Config.RGB_565);
                staticCanvas = new Canvas(staticLayer);
                staticDirty = true;
            }
            if (staticDirty) {
                staticLayer.eraseColor(bg());
                drawStaticPad();
                staticDirty = false;
            }
            c.drawBitmap(staticLayer, 0f, 0f, blit);

            float[] ls = pos(C_LSTICK), rs = pos(C_RSTICK);
            if (floatingStick) {
                for (int s = 0; s < 2; s++) {
                    float[] p = s == 0 ? ls : rs;
                    if (stOwner[s] >= 0) {
                        /* Mobile base appears under the thumb; the knob stays
                           inside it and stops cleanly at the edge. */
                        drawStickBase(c, stBaseX[s], stBaseY[s], p[2]);
                        knob(c, stKnobX[s], stKnobY[s], p[2] * 0.60f);
                    } else {
                        knob(c, p[0], p[1], p[2] * 0.60f);
                    }
                }
            } else {
                float vlx = invertX ? -lx : lx, vly = invertY ? -ly : ly;
                float vrx = invertX ? -rx : rx, vry = invertY ? -ry : ry;
                float travelL = ls[2] * (stickFree ? 0.55f + stickFreePct * 0.008f : 0.55f);
                float travelR = rs[2] * (stickFree ? 0.55f + stickFreePct * 0.008f : 0.55f);
                knob(c, ls[0] + vlx * travelL, ls[1] + vly * travelL, ls[2] * 0.60f);
                knob(c, rs[0] + vrx * travelR, rs[1] + vry * travelR, rs[2] * 0.60f);
            }

            overlay(c, C_UP, bmpUp, dpadUp);
            overlay(c, C_RIGHT, bmpRight, dpadRight);
            overlay(c, C_DOWN, bmpDown, dpadDown);
            overlay(c, C_LEFT, bmpLeft, dpadLeft);

            overlay(c, C_X, faceBmp(0), isDown(B_X));
            overlay(c, C_Y, faceBmp(1), isDown(B_Y));
            overlay(c, C_A, faceBmp(2), isDown(B_A));
            overlay(c, C_B, faceBmp(3), isDown(B_B));

            overlay(c, C_L, sysBmp(0), isDown(B_L));
            overlay(c, C_R, sysBmp(1), isDown(B_R));
            overlay(c, C_ZL, sysBmp(2), isDown(B_ZL));
            overlay(c, C_ZR, sysBmp(3), isDown(B_ZR));

            overlay(c, C_MINUS, sysBmp(4), isDown(B_MINUS));
            overlay(c, C_PLUS, sysBmp(5), isDown(B_PLUS));
            overlay(c, C_HOME, sysBmp(6), isDown(B_HOME));
            overlay(c, C_CAPTURE, sysBmp(7), isDown(B_CAPTURE));

            overlay(c, C_L3, bmpL3, isDown(B_L3));
            overlay(c, C_R3, bmpR3, isDown(B_R3));

            /* v3.0: the little status dot on the menu button is gone.
               Connection state is shown in the drawer header instead. */

            /* The on-screen millisecond card is gone. Latency still appears in
               the menu statistics, so nothing is lost. */

            if (layoutEdit) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(1f, mm * 0.0012f));
                paint.setColor(blend(accent(), bg(), 0.86f));
                for (float gx = 0f; gx <= w + 1f; gx += w * 0.025f) c.drawLine(gx, 0, gx, h, paint);
                for (float gy = 0f; gy <= h + 1f; gy += h * 0.04f) c.drawLine(0, gy, w, gy, paint);
                if (selectedControl > 0 && selectedControl <= C_CAPTURE) {
                    float[] g = pos(selectedControl);
                    paint.setColor(blend(accent(), 0xFFFFFFFF, 0.30f));
                    c.drawLine(g[0], 0, g[0], h, paint);
                    c.drawLine(0, g[1], w, g[1], paint);
                }
            }

            if (layoutEdit && selectedControl > 0 && selectedControl <= C_CAPTURE) {
                float[] sp = pos(selectedControl);
                stroke.setColor(accent());
                stroke.setStrokeWidth(Math.max(2f, mm * 0.006f));
                c.drawCircle(sp[0], sp[1], sp[2] + mm * 0.012f, stroke);
            }
        }



    }

    /* =====================================================================
       Rust-design panel UI (port of R-Controlatron ui.rs): drawer menu,
       4-tab settings, help/crash/tutorial cards, toast and snooze pill.
       Drawn on a Canvas with the same colours, sizes, fonts and 3D widgets
       as the Rust app, so both apps look the same.
       ===================================================================== */

    private PanelView panelView;
    private boolean showSplash = true;

    private class PanelView extends View {
        /* screens */
        private static final int SCR_NONE = 0, SCR_MENU = 1, SCR_SETTINGS = 2;
        /* overlays */
        private static final int OV_NONE = 0, OV_CRASH = 1, OV_HELP = 2, OV_TUTORIAL = 3;
        /* widget kinds */
        private static final int W_RECT = 0, W_TEXT = 1, W_CIRCLE = 2, W_BTN = 3, W_XICON = 4,
                W_CHEV = 5, W_GRAD = 6, W_LINE = 7, W_SWITCH = 8, W_SLIDER = 9, W_CHECK = 10,
                W_ICON = 11;
        /* text align */
        private static final int AL_L = 0, AL_C = 1, AL_R = 2;
        /* icons */
        private static final int IC_PAD = 0, IC_LOOK = 1, IC_FEEL = 2, IC_SYSTEM = 3,
                IC_SETTINGS = 4, IC_PAIR = 5, IC_UPDATE = 6, IC_VIBRATE = 7, IC_MOON = 8,
                IC_HELP = 9;
        /* slider fields */
        private static final int SF_UI = 0, SF_STICK_SCALE = 1, SF_BUTTON = 2, SF_MENU = 3,
                SF_RANGE = 4, SF_FREE = 5, SF_DEAD = 6, SF_HAP_PCT = 7, SF_HAP_MS = 8,
                SF_TURBO = 9, SF_IDLE = 10;
        /* actions */
        private static final int A_CLOSE_MENU = 1, A_GO_MENU = 2, A_OPEN_SETTINGS = 3,
                A_SET_TAB = 4, A_THEME = 5, A_BUTTON_STYLE = 6, A_TOGGLE_3D = 7,
                A_STICK_STYLE = 8, A_LANGUAGE = 9, A_PRESET = 10, A_SAVE_PROFILE = 11,
                A_LOAD_PROFILE = 12, A_RENAME_PROFILE = 13, A_DELETE_PROFILE = 14,
                A_CONNECT_BT = 15, A_SHARE_CRASH = 16, A_SHARE_DIAG = 17, A_TOGGLE_TURBO = 18,
                A_TOGGLE_IDLE_SNOOZE = 19, A_SHOW_TUTORIAL = 20, A_RESET_STATS = 21,
                A_TEST_HAPTIC = 22, A_TOGGLE_FLOATING = 23, A_TOGGLE_INVERT_X = 24,
                A_TOGGLE_INVERT_Y = 25, A_RESET_ALL = 26, A_PAIRING = 27,
                A_GRANT_PERMISSION = 28, A_OPEN_HELP = 29, A_CLOSE_HELP = 30, A_UPDATE_NOW = 31,
                A_CURVE = 32, A_REPORT_RATE = 33, A_TOGGLE_HAPTICS = 34,
                A_TOGGLE_SWAP_FACE = 35, A_TOGGLE_SWAP_STICKS = 36, A_TOGGLE_SWAP_TRIGGERS = 37,
                A_TOGGLE_KEEP_ON = 38, A_TOGGLE_MENU_LEFT = 39, A_TOGGLE_SPLASH = 40,
                A_OPEN_LAYOUT = 41, A_TUTORIAL_NEXT = 45, A_TUTORIAL_SKIP = 46;
        /* leads on nav rows */
        private static final int LEAD_NONE = 0, LEAD_BADGE = 1, LEAD_SPINNER = 2, LEAD_ICON = 3;

        private final class Wd {
            int kind;
            float x, y, w, h, r, size, width, depth, ratio;
            int col1, col2, col3;
            int align, dir, icon;
            boolean bold, on;
            String s;
        }

        private final class Hot {
            float x, y, w, h;
            int kind; /* 0 click, 1 slider */
            int action, arg, field;
            float tx, ty, tw, th;
            String sarg;
            boolean has(float px, float py) {
                return px >= x && px <= x + w && py >= y && py <= y + h;
            }
        }

        private final class BtnFace {
            float x, y, w, h, radius, depth;
            int face, edge;
            ArrayList<Wd> parts = new ArrayList<>();
        }

        private final class Press {
            int btn;
            float x, y, w, h;
            long start;
            float from, to, dur;
            boolean overshoot;
            float dx, dy;
            float value() {
                float t = Math.min(1f, Math.max(0f, (System.nanoTime() - start) / 1e6f / Math.max(0.001f, dur)));
                float e;
                if (overshoot) {
                    float c1 = 1.70158f, c3 = c1 + 1f, u = t - 1f;
                    e = 1f + c3 * u * u * u + c1 * u * u;
                } else {
                    float u = 1f - t;
                    e = 1f - u * u * u;
                }
                return from + (to - from) * e;
            }
        }

        private final class Drag {
            int pid;
            float startY, startScroll;
            boolean moved;
            float lastY;
            long lastT;
            float vel;
        }

        /* state */
        private int scr = SCR_NONE, tab = 1, overlay = OV_NONE, tutorialStep = 0;
        private float anim = 0f, animDur = 0f;
        private long animStart = 0L;
        private float menuScroll = 0f;
        private final float[] scroll = new float[4];
        private float scrollMax = 0f;
        private int activePtr = -1;
        private Drag scrollDrag;
        private Hot downHit;
        private int downPid = -1;
        private String downSarg;
        private Press press;
        private int sliderField = -1, sliderPid = -1;
        private float sliderX, sliderW;
        private float fling = 0f;
        private long flingLast = 0L;
        private String toastMsg;
        private long toastAt = 0L;
        private float W, H, dp;
        private boolean dirty = true;

        /* built content */
        private String cacheKey = "";
        private ArrayList<Wd> cws = new ArrayList<>();
        private ArrayList<Hot> chits = new ArrayList<>();
        private ArrayList<BtnFace> cbtns = new ArrayList<>();
        private int[] cHitBtns = new int[0];
        private float cContentH, cScrollMax, cAreaX, cAreaY, cAreaW, cAreaH;
        private float cSpinX, cSpinY, cSpinR;
        private boolean cSpinner;
        private ArrayList<Hot> hits = new ArrayList<>();
        private float scrollMaxNow = 0f, contentAreaX = 0f, contentAreaY = 0f,
                contentAreaW = 0f, contentAreaH = 0f;

        /* paints and fonts */
        private final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ip = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF irect = new RectF();
        private final Bitmap[] d2bmp = new Bitmap[10];
        private final int[] d2Res = { R.drawable.d2_pad, R.drawable.d2_look,
                R.drawable.d2_feel, R.drawable.d2_system, R.drawable.d2_settings,
                R.drawable.d2_pair, R.drawable.d2_update, R.drawable.d2_vibrate,
                R.drawable.d2_moon, R.drawable.d2_help };
        private Typeface tfReg, tfBold;
        private int tfLang = -1;

        PanelView(Context c) {
            super(c);
            setFocusable(true);
            setClickable(true);
            showSplash = prefs.getBoolean("splash", true);
        }

        private void ensureFonts() {
            int lang = Strings.lang;
            if (tfLang == lang && tfReg != null && tfBold != null) return;
            tfLang = lang;
            try {
                if (lang == 0) {
                    tfReg = getResources().getFont(R.font.tajawal_regular);
                    tfBold = getResources().getFont(R.font.tajawal_bold);
                } else if (lang == 2) {
                    tfReg = getResources().getFont(R.font.notosanssc_regular);
                    tfBold = getResources().getFont(R.font.notosanssc_bold);
                } else {
                    tfReg = Typeface.createFromAsset(getAssets(), "Roboto-Medium.ttf");
                    tfBold = Typeface.createFromAsset(getAssets(), "Roboto-Black.ttf");
                }
            } catch (Throwable t) {
                tfReg = Typeface.create("sans-serif-medium", Typeface.NORMAL);
                tfBold = Typeface.create("sans-serif-black", Typeface.BOLD);
            }
        }

        private float txtW(String s, float size, boolean bold) {
            if (s == null) return 0f;
            tp.setTypeface(bold ? tfBold : tfReg);
            tp.setTextSize(size);
            tp.setTextAlign(Paint.Align.LEFT);
            return tp.measureText(s);
        }

        private void drawText(Canvas c, String s, float x, float y, float size, int color, int align, boolean bold) {
            if (s == null || s.length() == 0) return;
            tp.setTypeface(bold ? tfBold : tfReg);
            tp.setTextSize(size);
            tp.setColor(color);
            tp.setTextAlign(align == AL_C ? Paint.Align.CENTER : align == AL_R ? Paint.Align.RIGHT : Paint.Align.LEFT);
            c.drawText(s, x, y, tp);
        }

        /* ---- palette (same formulas as Rust config.rs Palette) ------------ */
        private double lum(int c) {
            return 0.299 * ((c >> 16) & 255) + 0.587 * ((c >> 8) & 255) + 0.114 * (c & 255);
        }
        private boolean lightPanel() { return lum(themeCachePanel) > 145.0; }
        private int surface() {
            return lightPanel() ? blend(themeCachePanel, 0xFFFFFFFF, 0.72f)
                    : blend(themeCachePanel, 0xFFFFFFFF, 0.085f);
        }
        private int quietText() { return blend(themeCacheText, themeCacheBg, 0.17f); }
        private int labelText() { return blend(themeCacheText, themeCacheBg, 0.08f); }
        private int accentBright() { return blend(themeCacheAccent, 0xFFFFFFFF, 0.16f); }
        private int onAccent() { return lum(themeCacheAccent) > 150.0 ? 0xFF10141C : 0xFFFFFFFF; }
        private int dividerColor() { return lightPanel() ? 0x1A000000 : 0x1AFFFFFF; }
        private int accentFace() { return themeCacheAccent; }
        private int accentEdge() { return blend(themeCacheAccent, 0xFF000000, 0.38f); }
        private int neutralFace() {
            return lightPanel() ? blend(themeCachePanel, 0xFF000000, 0.06f)
                    : blend(themeCachePanel, 0xFFFFFFFF, 0.16f);
        }
        private int neutralEdge() {
            return lightPanel() ? blend(themeCachePanel, 0xFF000000, 0.22f)
                    : blend(themeCachePanel, 0xFF000000, 0.42f);
        }
        private int idleTabFace() {
            return lightPanel() ? blend(themeCachePanel, 0xFF000000, 0.03f)
                    : blend(themeCachePanel, 0xFFFFFFFF, 0.10f);
        }
        private int idleTabEdge() {
            return lightPanel() ? blend(themeCachePanel, 0xFF000000, 0.20f)
                    : blend(themeCachePanel, 0xFF000000, 0.40f);
        }

        /* ---- shape helpers ----------------------------------------------- */
        private void fillRound(Canvas c, float x, float y, float w, float h, float r, int color) {
            if (w <= 0f || h <= 0f) return;
            float rr = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
            fp.setShader(null);
            fp.setStyle(Paint.Style.FILL);
            fp.setColor(color);
            c.drawRoundRect(x, y, x + w, y + h, rr, rr, fp);
        }

        private void fillRound4(Canvas c, float x, float y, float w, float h,
                                float tl, float tr, float br, float bl, int color) {
            if (w <= 0f || h <= 0f) return;
            float maxr = Math.max(0f, Math.min(w, h) / 2f);
            tl = Math.max(0f, Math.min(tl, maxr)); tr = Math.max(0f, Math.min(tr, maxr));
            br = Math.max(0f, Math.min(br, maxr)); bl = Math.max(0f, Math.min(bl, maxr));
            Path p = new Path();
            RectF rc = new RectF(x, y, x + w, y + h);
            p.addRoundRect(rc, new float[] { tl, tl, tr, tr, br, br, bl, bl }, Path.Direction.CW);
            fp.setShader(null);
            fp.setStyle(Paint.Style.FILL);
            fp.setColor(color);
            c.drawPath(p, fp);
        }

        private void strokeRound(Canvas c, float x, float y, float w, float h, float r, int color, float width) {
            if (w <= 0f || h <= 0f) return;
            float rr = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(Paint.Cap.BUTT);
            sp.setStrokeWidth(width);
            sp.setColor(color);
            c.drawRoundRect(x, y, x + w, y + h, rr, rr, sp);
        }

        private void fillCircle(Canvas c, float cx, float cy, float r, int color) {
            fp.setShader(null);
            fp.setStyle(Paint.Style.FILL);
            fp.setColor(color);
            c.drawCircle(cx, cy, r, fp);
        }

        private void strokeCircle(Canvas c, float cx, float cy, float r, int color, float width) {
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(Paint.Cap.BUTT);
            sp.setStrokeWidth(width);
            sp.setColor(color);
            c.drawCircle(cx, cy, r, sp);
        }

        private void strokeLine(Canvas c, float x1, float y1, float x2, float y2, int color, float width) {
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(Paint.Cap.BUTT);
            sp.setStrokeWidth(width);
            sp.setColor(color);
            c.drawLine(x1, y1, x2, y2, sp);
        }

        private void strokeArc(Canvas c, float cx, float cy, float r, float a0, float sweep,
                               int color, float width, boolean round) {
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(round ? Paint.Cap.ROUND : Paint.Cap.BUTT);
            sp.setStrokeJoin(Paint.Join.ROUND);
            sp.setStrokeWidth(width);
            sp.setColor(color);
            RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(o, (float) Math.toDegrees(a0), (float) Math.toDegrees(sweep), false, sp);
        }

        private void fillRoundGrad(Canvas c, float x, float y, float w, float h,
                                   float tl, float tr, float br, float bl, int top, int bottom) {
            if (w <= 0f || h <= 0f) return;
            float maxr = Math.max(0f, Math.min(w, h) / 2f);
            tl = Math.max(0f, Math.min(tl, maxr)); tr = Math.max(0f, Math.min(tr, maxr));
            br = Math.max(0f, Math.min(br, maxr)); bl = Math.max(0f, Math.min(bl, maxr));
            Path p = new Path();
            p.addRoundRect(new RectF(x, y, x + w, y + h),
                    new float[] { tl, tl, tr, tr, br, br, bl, bl }, Path.Direction.CW);
            fp.setShader(new LinearGradient(x, y, x, y + h, new int[] { top, bottom },
                    new float[] { 0f, 1f }, Shader.TileMode.CLAMP));
            fp.setStyle(Paint.Style.FILL);
            c.drawPath(p, fp);
            fp.setShader(null);
        }

        /* Gradient face of a 3D button. */
        private void drawBtnFace(Canvas c, float x, float y, float w, float h, float r, int face) {
            if (w <= 0f || h <= 0f) return;
            float rr = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
            LinearGradient g = new LinearGradient(x, y, x, y + h,
                    new int[] { blend(face, 0xFFFFFFFF, 0.14f), face, blend(face, 0xFF000000, 0.08f) },
                    new float[] { 0f, 0.45f, 1f }, Shader.TileMode.CLAMP);
            fp.setShader(g);
            fp.setStyle(Paint.Style.FILL);
            c.drawRoundRect(x, y, x + w, y + h, rr, rr, fp);
            fp.setShader(null);
        }

        private void drawBtn3d(Canvas c, float x, float y, float w, float h, float r, int face, int edge, float depth) {
            float rr = Math.min(r, Math.min(w, h) / 2f);
            fillRound(c, x, y + depth, w, h, rr, edge);
            drawBtnFace(c, x, y, w, h, rr, face);
        }
        /* ---- vector icons (same shapes as Rust draw_icon) ---------------- */
        private void strokePath(Canvas c, Path p, int color, float width) {
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeCap(Paint.Cap.ROUND);
            sp.setStrokeJoin(Paint.Join.ROUND);
            sp.setStrokeWidth(width);
            sp.setColor(color);
            c.drawPath(p, sp);
        }

        private Bitmap d2Bitmap(int kind) {
            if (kind < 0 || kind >= d2Res.length) return null;
            Bitmap b = d2bmp[kind];
            if (b == null) {
                try {
                    b = BitmapFactory.decodeResource(getResources(), d2Res[kind]);
                    d2bmp[kind] = b;
                } catch (Throwable ignored) { return null; }
            }
            return b;
        }

        private void drawIcon(Canvas c, int kind, float cx, float cy, float size, int color, float width) {
            /* D2 icon set artwork (res/drawable-nodpi/d2_*.png), same in both apps. */
            Bitmap d2 = d2Bitmap(kind);
            if (d2 != null) {
                float half = size * 0.56f;
                irect.set(cx - half, cy - half, cx + half, cy + half);
                c.drawBitmap(d2, null, irect, ip);
                return;
            }
            float s = size * 0.5f;
            if (kind == IC_PAD) {
                strokeRound(c, cx - s, cy - s * 0.66f, s * 2f, s * 1.34f, s * 0.55f, color, width);
                Path p = new Path();
                p.moveTo(cx - s * 0.46f, cy); p.lineTo(cx - s * 0.14f, cy);
                p.moveTo(cx - s * 0.30f, cy - s * 0.16f); p.lineTo(cx - s * 0.30f, cy + s * 0.16f);
                strokePath(c, p, color, width);
                fillCircle(c, cx + s * 0.24f, cy - s * 0.10f, width * 0.85f, color);
                fillCircle(c, cx + s * 0.44f, cy + s * 0.10f, width * 0.85f, color);
            } else if (kind == IC_LOOK) {
                strokeCircle(c, cx, cy, s * 0.82f, color, width);
                fillCircle(c, cx, cy, s * 0.26f, color);
                fillCircle(c, cx - s * 0.36f, cy - s * 0.36f, width * 0.8f, color);
                fillCircle(c, cx + s * 0.42f, cy - s * 0.30f, width * 0.8f, color);
            } else if (kind == IC_FEEL) {
                Path p = new Path();
                float[] ks = { -0.36f, 0f, 0.36f };
                for (int i = 0; i < 3; i++) {
                    p.moveTo(cx - s * 0.78f, cy + s * ks[i]);
                    p.lineTo(cx + s * 0.78f, cy + s * ks[i]);
                }
                strokePath(c, p, color, width);
                float[] xo = { -0.22f, 0.28f, -0.06f };
                for (int i = 0; i < 3; i++) fillCircle(c, cx + s * xo[i], cy + s * ks[i], s * 0.16f, color);
            } else if (kind == IC_SYSTEM || kind == IC_SETTINGS) {
                Path p = new Path();
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4.0;
                    p.moveTo(cx + (float) Math.cos(a) * s * 0.42f, cy + (float) Math.sin(a) * s * 0.42f);
                    p.lineTo(cx + (float) Math.cos(a) * s * 0.80f, cy + (float) Math.sin(a) * s * 0.80f);
                }
                strokePath(c, p, color, width);
                strokeCircle(c, cx, cy, s * 0.34f, color, width);
                fillCircle(c, cx, cy, s * 0.12f, color);
            } else if (kind == IC_PAIR) {
                Path p = new Path();
                p.moveTo(cx, cy - s * 0.86f);
                p.lineTo(cx, cy + s * 0.86f);
                p.moveTo(cx, cy - s * 0.86f);
                p.lineTo(cx + s * 0.50f, cy - s * 0.42f);
                p.lineTo(cx - s * 0.34f, cy);
                p.lineTo(cx + s * 0.50f, cy + s * 0.42f);
                p.lineTo(cx, cy + s * 0.86f);
                strokePath(c, p, color, width);
            } else if (kind == IC_UPDATE) {
                Path p = new Path();
                p.moveTo(cx, cy - s * 0.86f);
                p.lineTo(cx, cy + s * 0.34f);
                p.moveTo(cx - s * 0.42f, cy - s * 0.10f);
                p.lineTo(cx, cy + s * 0.34f);
                p.lineTo(cx + s * 0.42f, cy - s * 0.10f);
                p.moveTo(cx - s * 0.78f, cy + s * 0.72f);
                p.lineTo(cx + s * 0.78f, cy + s * 0.72f);
                strokePath(c, p, color, width);
            } else if (kind == IC_VIBRATE) {
                strokeRound(c, cx - s * 0.26f, cy - s * 0.62f, s * 0.52f, s * 1.24f, s * 0.16f, color, width);
                strokeArc(c, cx, cy, s * 0.58f, -0.9f, 1.8f, color, width, true);
                strokeArc(c, cx, cy, s * 0.58f, (float) Math.PI - 0.9f, 1.8f, color, width, true);
            } else if (kind == IC_MOON) {
                strokeArc(c, cx, cy, s * 0.54f, 0.55f, 5.18f, color, width * 1.55f, true);
                strokeArc(c, cx, cy, s * 0.86f, 0.2f, 0.8f, color, width * 0.8f, true);
            } else if (kind == IC_HELP) {
                strokeCircle(c, cx, cy, s * 0.84f, color, width);
                Path p = new Path();
                p.moveTo(cx, cy - s * 0.12f);
                p.lineTo(cx, cy + s * 0.34f);
                strokePath(c, p, color, width);
                fillCircle(c, cx, cy - s * 0.40f, width * 0.95f, color);
            }
        }

        private void drawSpinner(Canvas c, float cx, float cy, float r, float d) {
            int track = lightPanel() ? 0x22000000 : 0x33FFFFFF;
            strokeCircle(c, cx, cy, r, track, Math.max(2f, 2.6f * d));
            double t = System.currentTimeMillis() / 1000.0;
            float a0 = (float) ((t * 4.6) % (Math.PI * 2.0));
            strokeArc(c, cx, cy, r, a0, (float) (Math.PI * 2.0 * 0.70), themeCacheAccent,
                    Math.max(2.2f, 2.8f * d), true);
        }

        private Path roundPath(float x, float y, float w, float h, float r) {
            Path p = new Path();
            float rr = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
            p.addRoundRect(new RectF(x, y, x + w, y + h), rr, rr, Path.Direction.CW);
            return p;
        }

        /* ---- widget drawing (same as Rust draw_widget) -------------------- */
        private void drawWidget(Canvas c, Wd w, float dx, float dy) {
            float x = w.x + dx, y = w.y + dy;
            switch (w.kind) {
                case W_RECT: {
                    if (w.col1 != 0) fillRound(c, x, y, w.w, w.h, w.r, w.col1);
                    if (w.col2 != 0 && w.width > 0f) strokeRound(c, x, y, w.w, w.h, w.r, w.col2, w.width);
                    break;
                }
                case W_TEXT:
                    drawText(c, w.s, x, y, w.size, w.col1, w.align, w.bold);
                    break;
                case W_CIRCLE: {
                    if (w.col1 != 0) fillCircle(c, x, y, w.r, w.col1);
                    if (w.col2 != 0 && w.width > 0f) strokeCircle(c, x, y, w.r, w.col2, w.width);
                    break;
                }
                case W_BTN:
                    drawBtn3d(c, x, y, w.w, w.h, w.r, w.col1, w.col2, w.depth);
                    break;
                case W_CHEV: {
                    float s = w.size / 2f;
                    float d = w.dir >= 0 ? 1f : -1f;
                    Path p = new Path();
                    p.moveTo(x - s * d, y - s);
                    p.lineTo(x + s * d, y);
                    p.lineTo(x - s * d, y + s);
                    strokePath(c, p, w.col1, w.width);
                    break;
                }
                case W_XICON: {
                    float s = w.size / 2f;
                    Path p = new Path();
                    p.moveTo(x - s, y - s); p.lineTo(x + s, y + s);
                    p.moveTo(x - s, y + s); p.lineTo(x + s, y - s);
                    strokePath(c, p, w.col1, w.width);
                    break;
                }
                case W_GRAD: {
                    Paint.Style oldStyle = fp.getStyle();
                    fp.setStyle(Paint.Style.FILL);
                    fp.setShader(new LinearGradient(x - w.r, y - w.r, x + w.r, y + w.r,
                            new int[] { w.col1, w.col2 }, new float[] { 0f, 1f }, Shader.TileMode.CLAMP));
                    c.drawCircle(x, y, w.r, fp);
                    fp.setShader(null);
                    fp.setStyle(oldStyle);
                    if (w.width > 0f) strokeCircle(c, x, y, w.r, w.col3, w.width);
                    break;
                }
                case W_LINE:
                    strokeLine(c, x, y, x + w.w, y + w.h, w.col1, w.width);
                    break;
                case W_SWITCH: {
                    float sw = w.w, sh = w.h;
                    float rad = sh / 2f;
                    if (w.on) {
                        fillRound(c, x, y, sw, sh, rad, w.col1);
                    } else {
                        fillRound(c, x, y, sw, sh, rad, blend(w.col2, 0xFFFFFFFF, 0.16f));
                    }
                    float tr = sh / 2f - 3.2f * dp;
                    float tcx = w.on ? x + sw - sh / 2f : x + sh / 2f;
                    float tcy = y + sh / 2f;
                    if (w.on) {
                        fillCircle(c, tcx, tcy + 1f * dp, tr + 0.8f * dp, 0x33000000);
                        fillCircle(c, tcx, tcy, tr, 0xFFFFFFFF);
                    } else {
                        fillCircle(c, tcx, tcy, tr, blend(w.col3, w.col2, 0.45f));
                    }
                    break;
                }
                case W_SLIDER: {
                    float r = w.h / 2f;
                    fillRound(c, x, y, w.w, w.h, r, blend(w.col2, 0xFFFFFFFF, 0.20f));
                    float thumbR = w.h * 2.25f;
                    float ratio = w.ratio;
                    float tcx = isRtlLang() ? x + w.w * (1f - ratio) : x + w.w * ratio;
                    float px0 = isRtlLang() ? tcx : x;
                    float px1 = isRtlLang() ? x + w.w : tcx;
                    if (px1 > px0) fillRound(c, px0, y, px1 - px0, w.h, r, w.col1);
                    float tcy = y + w.h / 2f;
                    fillCircle(c, tcx, tcy + thumbR * 0.22f, thumbR, 0x44000000);
                    fillCircle(c, tcx, tcy, thumbR, 0xFFFFFFFF);
                    strokeCircle(c, tcx, tcy, thumbR - 1f * dp, w.col1, Math.max(2f * dp, w.h * 0.20f));
                    fillCircle(c, tcx, tcy, thumbR * 0.28f, w.col1);
                    break;
                }
                case W_CHECK: {
                    float s = w.size;
                    Path p = new Path();
                    p.moveTo(x - s * 0.42f, y + s * 0.02f);
                    p.lineTo(x - s * 0.10f, y + s * 0.32f);
                    p.lineTo(x + s * 0.44f, y - s * 0.30f);
                    strokePath(c, p, w.col1, s * 0.16f);
                    break;
                }
                case W_ICON:
                    drawIcon(c, w.icon, x, y, w.size, w.col1, w.width);
                    break;
                default:
                    break;
            }
        }
        /* ---- layout builder (port of Rust struct B) ------------------------ */
        private class B {
            float x, cw, d, y;
            boolean rtl;
            int lang;
            ArrayList<Wd> ws = new ArrayList<>();
            ArrayList<Hot> hits = new ArrayList<>();
            boolean spinner;
            float spinX, spinY, spinR;

            float dp(float v) { return v * d; }
            String t(String en, String ar) { return T.tr(lang, en, ar); }
            String themeName(int i) { return T.themeName(lang, Math.min(i, 7)); }
            String buttonStyleName(int i) { return T.buttonStyleName(lang, Math.min(i, 2)); }

            void textAt(float px, float py, float size, int color, String s, int align, boolean bold) {
                Wd w = new Wd();
                w.kind = W_TEXT; w.x = px; w.y = py; w.size = size; w.col1 = color;
                w.s = s == null ? "" : s; w.align = align; w.bold = bold;
                ws.add(w);
            }
            void rectW(float px, float py, float pw, float ph, float r, int fill) {
                Wd w = new Wd();
                w.kind = W_RECT; w.x = px; w.y = py; w.w = pw; w.h = ph; w.r = r; w.col1 = fill;
                ws.add(w);
            }
            void circleW(float cx, float cy, float r, int fill, int border, float bw) {
                Wd w = new Wd();
                w.kind = W_CIRCLE; w.x = cx; w.y = cy; w.r = r; w.col1 = fill; w.col2 = border; w.width = bw;
                ws.add(w);
            }
            void btn3dW(float px, float py, float pw, float ph, float r, int face, int edge, float depth) {
                Wd w = new Wd();
                w.kind = W_BTN; w.x = px; w.y = py; w.w = pw; w.h = ph; w.r = r;
                w.col1 = face; w.col2 = edge; w.depth = depth;
                ws.add(w);
            }
            void lineW(float x1, float y1, float x2, float y2, int color, float width) {
                Wd w = new Wd();
                w.kind = W_LINE; w.x = x1; w.y = y1; w.w = x2 - x1; w.h = y2 - y1; w.col1 = color; w.width = width;
                ws.add(w);
            }
            void iconW(int kind, float cx, float cy, float size, int color, float width) {
                Wd w = new Wd();
                w.kind = W_ICON; w.icon = kind; w.x = cx; w.y = cy; w.size = size; w.col1 = color; w.width = width;
                ws.add(w);
            }
            void chevW(float cx, float cy, float size, int color, float width, int dir) {
                Wd w = new Wd();
                w.kind = W_CHEV; w.x = cx; w.y = cy; w.size = size; w.col1 = color; w.width = width; w.dir = dir;
                ws.add(w);
            }
            void xiconW(float cx, float cy, float size, int color, float width) {
                Wd w = new Wd();
                w.kind = W_XICON; w.x = cx; w.y = cy; w.size = size; w.col1 = color; w.width = width;
                ws.add(w);
            }
            void gradW(float cx, float cy, float r, int c1, int c2, int ring, float ringW) {
                Wd w = new Wd();
                w.kind = W_GRAD; w.x = cx; w.y = cy; w.r = r; w.col1 = c1; w.col2 = c2; w.col3 = ring; w.width = ringW;
                ws.add(w);
            }
            void switchW(float px, float py, float pw, float ph, boolean on, int accent, int panel, int text) {
                Wd w = new Wd();
                w.kind = W_SWITCH; w.x = px; w.y = py; w.w = pw; w.h = ph; w.on = on;
                w.col1 = accent; w.col2 = panel; w.col3 = text;
                ws.add(w);
            }
            void sliderW(float px, float py, float pw, float ph, float ratio, int accent, int panel) {
                Wd w = new Wd();
                w.kind = W_SLIDER; w.x = px; w.y = py; w.w = pw; w.h = ph; w.ratio = ratio;
                w.col1 = accent; w.col2 = panel;
                ws.add(w);
            }
            void checkW(float cx, float cy, float size, int color) {
                Wd w = new Wd();
                w.kind = W_CHECK; w.x = cx; w.y = cy; w.size = size; w.col1 = color;
                ws.add(w);
            }
            void hot(float px, float py, float pw, float ph, int action, int arg) {
                Hot h = new Hot();
                h.kind = 0; h.x = px; h.y = py; h.w = pw; h.h = ph; h.action = action; h.arg = arg;
                hits.add(h);
            }
            void hotClick(float px, float py, float pw, float ph, int action, int arg, String sarg) {
                Hot h = new Hot();
                h.kind = 0; h.x = px; h.y = py; h.w = pw; h.h = ph; h.action = action; h.arg = arg; h.sarg = sarg;
                hits.add(h);
            }

            int cardStart() { return ws.size(); }
            void cardEnd(int start, float top) {
                float h = y - top;
                if (h <= 0f) return;
                Wd w = new Wd();
                w.kind = W_RECT; w.x = x; w.y = top; w.w = cw; w.h = h; w.r = dp(16f); w.col1 = surface();
                ws.add(Math.min(start, ws.size()), w);
            }

            void section(String title) {
                y += dp(16f);
                float size = dp(12.5f);
                float cy = y + size * 0.45f + dp(1f);
                float dotR = dp(3f);
                if (rtl) {
                    circleW(x + cw - dp(4f), cy, dotR, themeCacheAccent, 0, 0f);
                    textAt(x + cw - dp(15f), cy + size * 0.36f, size, labelText(), title, AL_R, true);
                } else {
                    circleW(x + dp(4f), cy, dotR, themeCacheAccent, 0, 0f);
                    textAt(x + dp(15f), cy + size * 0.36f, size, labelText(), title, AL_L, true);
                }
                y += size + dp(11f);
            }

            void hint(String s) {
                float size = dp(11.5f);
                float maxw = cw - dp(6f);
                int color = quietText();
                ArrayList<String> lines = wrapText(s, size, rtl, lang == 2, maxw);
                for (int i = 0; i < lines.size(); i++) {
                    float base = y + size * 0.92f;
                    if (rtl) textAt(x + cw - dp(3f), base, size, color, lines.get(i), AL_R, false);
                    else textAt(x + dp(3f), base, size, color, lines.get(i), AL_L, false);
                    y += size * 1.55f;
                }
                y += dp(8f);
            }

            void navRow(String label, String value, int action, int arg, boolean chevron, int lead, int iconKind) {
                float h = dp(54f);
                float depth = dp(2.5f);
                float top = y;
                float fx = x + dp(6f), fy = top + dp(4f), fw = cw - dp(12f), fh = h - dp(8f) - depth;
                btn3dW(fx, fy, fw, fh, dp(13f), neutralFace(), neutralEdge(), depth);
                float left = fx + dp(14f);
                float right = fx + fw - dp(14f);
                float cy = fy + fh / 2f;
                float size = dp(15f);
                float base = cy + size * 0.35f;
                int labelColor = labelText();
                int valueColor = themeCacheAccent;
                float chevW = chevron ? dp(16f) : 0f;
                float chevHalf = dp(4.5f);
                int chevCol = blend(themeCacheText, themeCacheBg, 0.45f);
                float chevWidth = dp(2f);
                float leadW = lead != LEAD_NONE ? dp(26f) : 0f;
                if (lead != LEAD_NONE) {
                    float lcx = rtl ? right - dp(9f) : left + dp(9f);
                    if (lead == LEAD_BADGE) {
                        float r = dp(10f);
                        circleW(lcx, cy, r, 0xFFFFC21A, blend(0xFFFFC21A, 0xFF000000, 0.28f), dp(1.2f));
                        float es = dp(13.5f);
                        textAt(lcx, cy + es * 0.36f, es, 0xFF1B1200, "!", AL_C, true);
                    } else if (lead == LEAD_SPINNER) {
                        spinner = true; spinX = lcx; spinY = cy; spinR = dp(9.5f);
                    } else {
                        iconW(iconKind, lcx, cy, dp(17f), labelColor, dp(1.9f));
                    }
                }
                if (rtl) {
                    textAt(right - leadW, base, size, labelColor, label, AL_R, false);
                    if (chevron) chevW(left + chevHalf, cy, dp(7.5f), chevCol, chevWidth, -1);
                    textAt(left + chevW, base, dp(14f), valueColor, value, AL_L, false);
                } else {
                    textAt(left + leadW, base, size, labelColor, label, AL_L, false);
                    if (chevron) chevW(right - chevHalf, cy, dp(7.5f), chevCol, chevWidth, 1);
                    textAt(right - chevW, base, dp(14f), valueColor, value, AL_R, false);
                }
                hot(x, top, cw, h, action, arg);
                y += h;
            }

            void infoRow(String label, String value, boolean first) {
                float h = dp(50f);
                float top = y;
                float left = x + dp(16f), right = x + cw - dp(16f);
                if (!first) lineW(left, top, right, top, dividerColor(), 1.5f);
                float size = dp(15f);
                float base = top + h / 2f + size * 0.35f;
                if (rtl) {
                    textAt(right, base, size, labelText(), label, AL_R, false);
                    textAt(left, base, dp(14f), quietText(), value, AL_L, false);
                } else {
                    textAt(left, base, size, labelText(), label, AL_L, false);
                    textAt(right, base, dp(14f), quietText(), value, AL_R, false);
                }
                y += h;
            }

            void toggleRow(String label, boolean on, int action, int arg) {
                float h = dp(54f);
                float depth = dp(2.5f);
                float top = y;
                float fx = x + dp(6f), fy = top + dp(4f), fw = cw - dp(12f), fh = h - dp(8f) - depth;
                btn3dW(fx, fy, fw, fh, dp(13f), neutralFace(), neutralEdge(), depth);
                float left = fx + dp(14f), right = fx + fw - dp(14f);
                float cy = fy + fh / 2f;
                float size = dp(15f);
                float base = cy + size * 0.35f;
                float sw = dp(50f), sh = dp(29f);
                float sy = cy - sh / 2f;
                float sx = rtl ? left : right - sw;
                if (rtl) textAt(right, base, size, labelText(), label, AL_R, false);
                else textAt(left, base, size, labelText(), label, AL_L, false);
                switchW(sx, sy, sw, sh, on, themeCacheAccent, themeCachePanel, themeCacheText);
                hot(x, top, cw, h, action, arg);
                y += h;
            }

            void choiceRow(String label, String[] opts, int[] acts, int[] args, boolean[] sel, boolean first) {
                float h = dp(66f);
                float depth = dp(4f);
                float top = y;
                float left = x + dp(16f), right = x + cw - dp(16f);
                if (!first) lineW(left, top, right, top, dividerColor(), 1.5f);
                float size = dp(15f);
                float base = top + h / 2f + size * 0.35f;
                int labelColor = labelText();
                if (rtl) textAt(right, base, size, labelColor, label, AL_R, false);
                else textAt(left, base, size, labelColor, label, AL_L, false);
                float osize = dp(12f);
                float pillH = dp(32f);
                float pad = dp(10f);
                float gap = dp(6f);
                int n = opts.length;
                float[] widths = new float[n];
                float total = 0f;
                for (int i = 0; i < n; i++) {
                    widths[i] = txtW(opts[i], osize, sel[i]) + pad * 2f;
                    total += widths[i];
                }
                total += gap * Math.max(0, n - 1);
                if (total > right - left) { y += h; return; }
                float py = top + (h - pillH - depth) / 2f;
                float baseY = py + pillH / 2f + osize * 0.35f;
                float rad = pillH / 2f;
                if (rtl) {
                    float cur = left + total;
                    for (int i = 0; i < n; i++) {
                        float w = widths[i];
                        float px = cur - w;
                        cur -= w + gap;
                        drawPill(px, py, w, pillH, rad, depth, opts[i], osize, baseY, sel[i], labelColor);
                        Hot hot = new Hot();
                        hot.kind = 0; hot.x = px; hot.y = top; hot.w = w; hot.h = h;
                        hot.action = acts[i]; hot.arg = args[i];
                        hits.add(hot);
                    }
                } else {
                    float cur = right - total;
                    for (int i = 0; i < n; i++) {
                        float w = widths[i];
                        float px = cur;
                        cur += w + gap;
                        drawPill(px, py, w, pillH, rad, depth, opts[i], osize, baseY, sel[i], labelColor);
                        Hot hot = new Hot();
                        hot.kind = 0; hot.x = px; hot.y = top; hot.w = w; hot.h = h;
                        hot.action = acts[i]; hot.arg = args[i];
                        hits.add(hot);
                    }
                }
                y += h;
            }

            void drawPill(float px, float py, float w, float pillH, float rad, float depth,
                          String s, float osize, float baseY, boolean on, int labelColor) {
                if (on) {
                    btn3dW(px, py, w, pillH, rad, accentFace(), accentEdge(), depth);
                    textAt(px + w / 2f, baseY, osize, onAccent(), s, AL_C, true);
                } else {
                    btn3dW(px, py, w, pillH, rad, neutralFace(), neutralEdge(), depth);
                    textAt(px + w / 2f, baseY, osize, labelColor, s, AL_C, false);
                }
            }

            void sliderRow(String label, int field, String suffix, boolean first) {
                float h = dp(78f);
                float top = y;
                float left = x + dp(16f), right = x + cw - dp(16f);
                if (!first) lineW(left, top, right, top, dividerColor(), 1.5f);
                int[] spec = sliderSpec(field);
                int min = spec[0], max = spec[1], step = spec[2];
                int value = Math.max(min, Math.min(max, sliderValue(field)));
                float ratio = (float) (value - min) / (float) Math.max(1, max - min);
                float size = dp(15f);
                float base = top + dp(28f);
                int labelColor = labelText();
                String suf = suffix;
                if (suffix.equals(" ms")) suf = T.msSuffix(lang);
                else if (suffix.equals(" min")) suf = T.minSuffix(lang);
                String valueStr = value + suf;
                float vsize = dp(13.5f);
                if (rtl) {
                    textAt(right, base, size, labelColor, label, AL_R, false);
                    textAt(left, base, vsize, themeCacheAccent, valueStr, AL_L, true);
                } else {
                    textAt(left, base, size, labelColor, label, AL_L, false);
                    textAt(right, base, vsize, themeCacheAccent, valueStr, AL_R, true);
                }
                float tx = left, ty = top + dp(46f), tw = right - left, th = dp(4f);
                sliderW(tx, ty, tw, th, ratio, themeCacheAccent, themeCachePanel);
                Hot hot = new Hot();
                hot.kind = 1; hot.x = left - dp(10f); hot.y = top + dp(8f);
                hot.w = right - left + dp(20f); hot.h = h - dp(10f);
                hot.field = field; hot.tx = tx; hot.ty = ty; hot.tw = tw; hot.th = th;
                hot.action = 0; hot.arg = 0;
                hits.add(hot);
                y += h;
            }
            void themeRows() {
                int start = cardStart();
                float top = y;
                float rowH = dp(52f);
                int accent = themeCacheAccent;
                int textCol = themeCacheText;
                int panel = themeCachePanel;
                for (int i = 0; i < 8; i++) {
                    boolean on = themeIndex == i;
                    float ty = y;
                    float left = x + dp(10f);
                    float right = x + cw - dp(10f);
                    if (i > 0) lineW(left + dp(6f), ty, right - dp(6f), ty, dividerColor(), 1.5f);
                    if (on) {
                        float hlR = dp(12f);
                        rectW(left, ty + dp(3f), right - left, rowH - dp(6f), hlR, blend(accent, panel, 0.88f));
                    }
                    float r = dp(13f);
                    float cx = rtl ? right - dp(10f) - r : left + dp(10f) + r;
                    float cy = ty + rowH / 2f;
                    String name = themeName(i);
                    float nameSize = dp(14.5f);
                    gradW(cx, cy, r,
                            blend(THEME_BG[i], THEME_ACCENT[i], 0.18f), THEME_ACCENT[i],
                            blend(THEME_ACCENT[i], 0xFFFFFFFF, 0.35f), dp(3f));
                    int dotCol = lightSurface(THEME_BG[i]) ? THEME_BG[i] : 0xFFFFFFFF;
                    circleW(cx, cy, r * 0.30f, dotCol, 0, 0f);
                    int color = blend(textCol, themeCacheBg, on ? 0f : 0.12f);
                    if (rtl) {
                        textAt(cx - r - dp(12f), cy + nameSize * 0.35f, nameSize, color, name, AL_R, on);
                        if (on) checkW(left + dp(18f), cy, dp(16f), accent);
                    } else {
                        textAt(cx + r + dp(12f), cy + nameSize * 0.35f, nameSize, color, name, AL_L, on);
                        if (on) checkW(right - dp(18f), cy, dp(16f), accent);
                    }
                    hot(x, ty, cw, rowH, A_THEME, i);
                    y += rowH;
                }
                cardEnd(start, top);
            }

            void presetGrid() {
                int start = cardStart();
                float top = y;
                float pad = dp(12f);
                float gap = dp(12f);
                float depth = dp(4f);
                float cellW = (cw - 2f * pad - gap) / 2f;
                float cellH = dp(42f);
                String[] labels = {
                        t("Default", "افتراضي"), t("FPS", "FPS"), t("Racing", "سباق"),
                        t("Casual", "عادي"), t("Fighting", "قتال"), t("Retro", "ريترو"),
                        t("MOBA", "موبا"), t("Platformer", "منصات")
                };
                int rows = (labels.length + 1) / 2;
                float size = dp(14f);
                float rad = cellH / 2f;
                for (int i = 0; i < labels.length; i++) {
                    int row = i / 2, col = i % 2;
                    float px = x + pad + col * (cellW + gap);
                    float py = top + pad + row * (cellH + depth + gap);
                    btn3dW(px, py, cellW, cellH, rad, neutralFace(), neutralEdge(), depth);
                    textAt(px + cellW / 2f, py + cellH / 2f + size * 0.35f, size, labelText(), labels[i], AL_C, true);
                    Hot h = new Hot();
                    h.kind = 0; h.x = px - dp(2f); h.y = py - dp(2f);
                    h.w = cellW + dp(4f); h.h = cellH + depth + dp(4f);
                    h.action = A_PRESET; h.arg = i;
                    hits.add(h);
                }
                y = top + pad + rows * (cellH + depth + gap) - gap + pad;
                cardEnd(start, top);
            }

            void profileRows() {
                int start = cardStart();
                float top = y;
                float pad = dp(12f);
                float gap = dp(8f);
                float depth = dp(4f);
                float rowH = dp(52f);
                float pillH = dp(34f);
                float pillPad = dp(13f);
                float size = dp(14f);
                float osize = dp(12.5f);
                String saveLbl = t("Save", "حفظ");
                String loadLbl = t("Load", "تحميل");
                String delLbl = t("Del", "حذف");
                float sw = txtW(saveLbl, osize, true) + pillPad * 2f;
                float lw = txtW(loadLbl, osize, true) + pillPad * 2f;
                float dw = txtW(delLbl, osize, true) + pillPad * 2f;
                float left = x + pad, right = x + cw - pad;
                for (int i = 0; i < 5; i++) {
                    float py0 = top + pad + i * (rowH + gap);
                    if (i > 0) lineW(left, py0 - gap / 2f, right, py0 - gap / 2f, dividerColor(), 1.5f);
                    float base = py0 + rowH / 2f + size * 0.35f;
                    String lbl = profileLabel(i);
                    float maxLblW = (right - left) - sw - lw - dw - gap * 3f - dp(10f);
                    lbl = fitLabel(lbl, size, maxLblW);
                    float saveX, loadX, delX;
                    if (rtl) {
                        saveX = left; loadX = left + sw + gap; delX = left + sw + gap + lw + gap;
                        textAt(right, base, size, labelText(), lbl, AL_R, false);
                    } else {
                        saveX = right - sw;
                        loadX = right - sw - gap - lw;
                        delX = right - sw - gap - lw - gap - dw;
                        textAt(left, base, size, labelText(), lbl, AL_L, false);
                    }
                    float py = py0 + (rowH - pillH - depth) / 2f;
                    float baseY = py + pillH / 2f + osize * 0.35f;
                    float rad = pillH / 2f;
                    btn3dW(saveX, py, sw, pillH, rad, accentFace(), accentEdge(), depth);
                    textAt(saveX + sw / 2f, baseY, osize, onAccent(), saveLbl, AL_C, true);
                    btn3dW(loadX, py, lw, pillH, rad, neutralFace(), neutralEdge(), depth);
                    textAt(loadX + lw / 2f, baseY, osize, labelText(), loadLbl, AL_C, true);
                    btn3dW(delX, py, dw, pillH, rad, neutralFace(), neutralEdge(), depth);
                    textAt(delX + dw / 2f, baseY, osize, labelText(), delLbl, AL_C, true);
                    hot(saveX, py0, sw, rowH, A_SAVE_PROFILE, i);
                    hot(loadX, py0, lw, rowH, A_LOAD_PROFILE, i);
                    hot(delX, py0, dw, rowH, A_DELETE_PROFILE, i);
                    float lblX = rtl ? right - sw - lw - dw - gap * 3f - dp(10f) : left;
                    hot(lblX, py0, Math.max(dp(20f), maxLblW), rowH, A_RENAME_PROFILE, i);
                }
                y = top + pad + 5f * rowH + 4f * gap + pad;
                cardEnd(start, top);
            }

            void languageGrid() {
                int start = cardStart();
                float top = y;
                float pad = dp(12f);
                float gap = dp(8f);
                int cols = 3;
                float cellW = (cw - 2f * pad - gap * (cols - 1f)) / cols;
                float cellH = dp(42f);
                float depth = dp(3f);
                float faceH = cellH - depth;
                int rows = (T.LANG_NAMES.length + cols - 1) / cols;
                float size = dp(13.5f);
                float rad = faceH / 2f;
                int cur = Strings.lang;
                for (int i = 0; i < T.LANG_NAMES.length; i++) {
                    int row = i / cols;
                    int col = rtl ? cols - 1 - (i % cols) : i % cols;
                    float px = x + pad + col * (cellW + gap);
                    float py = top + pad + row * (cellH + gap);
                    boolean on = i == cur;
                    if (on) btn3dW(px, py, cellW, faceH, rad, accentFace(), accentEdge(), depth);
                    else btn3dW(px, py, cellW, faceH, rad, neutralFace(), neutralEdge(), depth);
                    int color = on ? onAccent() : labelText();
                    textAt(px + cellW / 2f, py + faceH / 2f + size * 0.35f, size, color,
                            T.LANG_NAMES[i], AL_C, on);
                    Hot h = new Hot();
                    h.kind = 0; h.x = px - dp(2f); h.y = py - dp(2f);
                    h.w = cellW + dp(4f); h.h = cellH + dp(4f);
                    h.action = A_LANGUAGE; h.arg = i;
                    hits.add(h);
                }
                y = top + pad + rows * (cellH + gap) - gap + pad;
                cardEnd(start, top);
            }

            void actionButton(String label, int action, int arg, boolean primary) {
                actionButtonIcon(label, action, arg, primary, -1, false);
            }

            void actionButtonIcon(String label, int action, int arg, boolean primary, int iconKind, boolean badge) {
                float h = dp(50f);
                float depth = dp(5f);
                float rx = x, ry = y + dp(2f), rw = cw, rh = h;
                float rad = h / 2f;
                if (primary) btn3dW(rx, ry, rw, rh, rad, accentFace(), accentEdge(), depth);
                else btn3dW(rx, ry, rw, rh, rad, neutralFace(), neutralEdge(), depth);
                int color = primary ? onAccent() : labelText();
                float size = primary ? dp(15f) : dp(14.5f);
                float cy = ry + h / 2f;
                if (iconKind >= 0) {
                    float iw = dp(18f), gap = dp(9f);
                    float tw = txtW(label, size, true);
                    float total = iw + gap + tw;
                    float start = rx + (rw - total) / 2f;
                    iconW(iconKind, start + iw / 2f, cy, iw, color, dp(1.9f));
                    textAt(start + iw + gap, cy + size * 0.35f, size, color, label, AL_L, true);
                } else {
                    textAt(rx + rw / 2f, cy + size * 0.35f, size, color, label, AL_C, true);
                }
                if (badge) {
                    float cx = rtl ? rx + dp(22f) : rx + rw - dp(22f);
                    circleW(cx, cy, dp(10.5f), 0xFFFFC21A, blend(0xFFFFC21A, 0xFF000000, 0.28f), dp(1.2f));
                    float es = dp(14f);
                    textAt(cx, cy + es * 0.36f, es, 0xFF1B1200, "!", AL_C, true);
                }
                Hot hot = new Hot();
                hot.kind = 0; hot.x = rx - dp(2f); hot.y = ry - dp(2f);
                hot.w = rw + dp(4f); hot.h = h + depth + dp(4f);
                hot.action = action; hot.arg = arg;
                hits.add(hot);
                y += h + depth + dp(14f);
            }
        }
        private boolean isRtlLang() { return Strings.lang == 0; }

        private boolean lightSurface(int c) { return lum(c) > 145.0; }

        private ArrayList<String> wrapText(String s, float size, boolean rtl, boolean zh, float maxw) {
            ArrayList<String> lines = new ArrayList<>();
            if (s == null) return lines;
            if (zh) {
                StringBuilder cur = new StringBuilder();
                for (int i = 0; i < s.length(); i++) {
                    char ch = s.charAt(i);
                    String trial = cur.toString() + ch;
                    if (cur.length() > 0 && txtW(trial, size, false) > maxw) {
                        if ("，。、；：！？）】》”’".indexOf(ch) >= 0) {
                            cur.append(ch);
                            lines.add(cur.toString());
                            cur.setLength(0);
                        } else {
                            lines.add(cur.toString());
                            cur.setLength(0);
                            cur.append(ch);
                        }
                    } else {
                        cur.append(ch);
                    }
                }
                if (cur.length() > 0) lines.add(cur.toString());
                return lines;
            }
            String[] words = s.trim().split("\\s+");
            StringBuilder cur = new StringBuilder();
            for (int i = 0; i < words.length; i++) {
                String word = words[i];
                if (word.length() == 0) continue;
                String trial = cur.length() == 0 ? word : cur.toString() + " " + word;
                if (cur.length() > 0 && txtW(trial, size, false) > maxw) {
                    lines.add(cur.toString());
                    cur.setLength(0);
                    cur.append(word);
                } else {
                    cur.setLength(0);
                    cur.append(trial);
                }
            }
            if (cur.length() > 0) lines.add(cur.toString());
            return lines;
        }

        private String fitLabel(String s, float size, float maxw) {
            if (s == null) s = "";
            if (maxw <= 0f || txtW(s, size, false) <= maxw) return s;
            String ell = "…";
            String t = s;
            while (t.length() > 1) {
                t = t.substring(0, t.length() - 1);
                String trial = t.trim() + ell;
                if (txtW(trial, size, false) <= maxw) return trial;
            }
            return ell;
        }

        /* ---- menu content (port of Rust build_menu) ----------------------- */
        private void buildMenu(B b) {
            float headerH = b.dp(46f);
            float top = b.y;
            float titleSize = b.dp(23f);
            float closeD = b.dp(42f);
            float closeDepth = b.dp(3f);
            float closeCx = b.rtl ? b.x + closeD / 2f : b.x + b.cw - closeD / 2f;
            float closeCy = top + headerH / 2f;
            if (b.rtl) b.textAt(b.x + b.cw, closeCy + titleSize * 0.35f, titleSize, themeCacheText,
                    b.t("MENU", "القائمة"), AL_R, true);
            else b.textAt(b.x, closeCy + titleSize * 0.35f, titleSize, themeCacheText,
                    b.t("MENU", "القائمة"), AL_L, true);
            float crx = closeCx - closeD / 2f, cry = closeCy - closeD / 2f;
            b.btn3dW(crx, cry, closeD, closeD, closeD / 2f, neutralFace(), neutralEdge(), closeDepth);
            b.xiconW(closeCx, closeCy, closeD * 0.34f, labelText(), b.dp(2.4f));
            Hot ch = new Hot();
            ch.kind = 0; ch.action = A_CLOSE_MENU;
            ch.x = crx - b.dp(3f); ch.y = cry - b.dp(3f);
            ch.w = closeD + b.dp(6f); ch.h = closeD + closeDepth + b.dp(6f);
            b.hits.add(ch);
            b.y += headerH + b.dp(12f);

            int cstate = connState();
            String hname = connectedHostName();
            int start = b.cardStart();
            float cardTop = b.y;
            float pad = b.dp(14f);
            float left = b.x + pad, right = b.x + b.cw - pad;
            float statusSize = b.dp(13.5f);
            float dotR = b.dp(4f);
            float row1Cy = cardTop + b.dp(16f) + pad;
            String statusText;
            int dotColor;
            switch (cstate) {
                case 4: statusText = b.t("Connected - gamepad ready", "متصل - اليد جاهزة"); dotColor = 0xFF34D399; break;
                case 3: statusText = b.t("Ready - pair from the PC", "جاهز - اقترن من الكمبيوتر"); dotColor = themeCacheAccent; break;
                case 0: case 1: case 2:
                    statusText = b.t("Starting Bluetooth...", "جارٍ تشغيل البلوتوث..."); dotColor = themeCacheAccent; break;
                case 5: statusText = b.t("Disconnected - reconnecting", "انقطع الاتصال - جارٍ إعادة المحاولة"); dotColor = 0xFFFFB020; break;
                case 6: statusText = b.t("Bluetooth is off", "البلوتوث مغلق"); dotColor = 0xFFFFB020; break;
                case 7: statusText = b.t("Allow Nearby devices permission", "اسمح بإذن الأجهزة القريبة"); dotColor = 0xFFFFB020; break;
                case 8: statusText = b.t("No Bluetooth on this phone", "لا يوجد بلوتوث في هذا الهاتف"); dotColor = 0xFFFF5C6C; break;
                default: statusText = b.t("Bluetooth error - retrying", "خطأ في البلوتوث - إعادة المحاولة"); dotColor = 0xFFFF5C6C; break;
            }
            if (b.rtl) {
                b.circleW(right - dotR, row1Cy, dotR, dotColor, 0, 0f);
                b.textAt(right - dotR * 2f - b.dp(8f), row1Cy + statusSize * 0.35f, statusSize,
                        labelText(), statusText, AL_R, true);
            } else {
                b.circleW(left + dotR, row1Cy, dotR, dotColor, 0, 0f);
                b.textAt(left + dotR * 2f + b.dp(8f), row1Cy + statusSize * 0.35f, statusSize,
                        labelText(), statusText, AL_L, true);
            }
            float infoSize = b.dp(12f);
            int quiet = quietText();
            String line1;
            if (cstate == 4) line1 = b.t("Bluetooth HID link is active", "اتصال البلوتوث نشط");
            else if (cstate == 3) line1 = b.t("Open Bluetooth on the PC and pair", "افتح البلوتوث في الكمبيوتر واقترن");
            else if (cstate == 7) line1 = b.t("Bluetooth permissions are needed", "أذونات البلوتوث مطلوبة");
            else line1 = b.t("Connection is automatic after pairing", "الاتصال تلقائي بعد الاقتران");
            ArrayList<String> lines = new ArrayList<>();
            lines.add(line1);
            if (cstate == 4 && hname.length() > 0) lines.add("PC: " + hname);
            float ly = row1Cy + b.dp(24f) + infoSize;
            for (int i = 0; i < lines.size(); i++) {
                if (b.rtl) b.textAt(right, ly, infoSize, quiet, lines.get(i), AL_R, false);
                else b.textAt(left, ly, infoSize, quiet, lines.get(i), AL_L, false);
                ly += infoSize * 1.6f;
            }
            b.y = ly - infoSize * 1.6f + infoSize * 0.4f + pad;
            b.cardEnd(start, cardTop);
            b.y += b.dp(14f);

            if (cstate == 7) {
                b.actionButton(b.t("Allow Bluetooth permission", "اسمح بإذن البلوتوث"), A_GRANT_PERMISSION, 0, true);
            }
            boolean hasUpdate = UpdateBridge.state() == UpdateBridge.ST_AVAILABLE;
            b.actionButtonIcon(b.t("SETTINGS", "الإعدادات"), A_OPEN_SETTINGS, 1, true, IC_SETTINGS, hasUpdate);
            b.actionButtonIcon(b.t("PAIR A PC", "اقترن بجهاز كمبيوتر"), A_PAIRING, 0, false, IC_PAIR, false);
            b.actionButtonIcon(b.t("PC has no Bluetooth?", "الكمبيوتر لا يوجد به بلوتوث؟"), A_OPEN_HELP, 0, false, IC_HELP, false);

            ArrayList<String[]> bts = bondedList();
            if (!bts.isEmpty()) {
                b.section(b.t("Paired PCs", "الأجهزة المقترنة"));
                int cstart = b.cardStart();
                float ctop = b.y;
                for (int i = 0; i < bts.size(); i++) {
                    String addr = bts.get(i)[0];
                    String name = bts.get(i)[1] == null ? "" : bts.get(i)[1].trim();
                    String shown = name.length() == 0 ? addr : name;
                    float maxw = b.cw - b.dp(130f);
                    String lbl = fitLabel(shown, b.dp(14f), Math.max(b.dp(60f), maxw));
                    String val = (cstate == 4 && hname.equals(name)) ? b.t("Connected", "متصل")
                            : b.t("Connect", "اتصال");
                    b.navRow(lbl, val, A_CONNECT_BT, 0, false, LEAD_NONE, 0);
                    b.hits.get(b.hits.size() - 1).sarg = addr;
                }
                b.cardEnd(cstart, ctop);
                b.y += b.dp(10f);
            }
            b.y += b.dp(14f);
            float footSize = b.dp(11f);
            b.textAt(b.x + b.cw / 2f, b.y + footSize, footSize,
                    blend(themeCacheText, themeCacheBg, 0.50f), "Controlatron 9.21-Java", AL_C, false);
            b.y += footSize * 2f + b.dp(6f);
        }

        /* ---- settings content (port of Rust build_settings) --------------- */
        private void buildSettings(B b, int tab) {
            if (tab == 0) {
                b.section(b.t("Game presets", "إعدادات اللعب الجاهزة"));
                b.presetGrid();
                b.y += b.dp(6f);
                b.section(b.t("Size", "الحجم"));
                int start = b.cardStart();
                float top = b.y;
                b.sliderRow(b.t("Pad scale", "حجم اللوحة"), SF_UI, "%", true);
                b.sliderRow(b.t("Stick size", "حجم العصا"), SF_STICK_SCALE, "%", false);
                b.sliderRow(b.t("Button size", "حجم الأزرار"), SF_BUTTON, "%", false);
                b.sliderRow(b.t("Menu button size", "حجم زر القائمة"), SF_MENU, "%", false);
                b.cardEnd(start, top);
                b.y += b.dp(6f);
                b.actionButton(b.t("Edit layout", "تعديل أماكن الأزرار"), A_OPEN_LAYOUT, 0, false);
                b.hint(b.t("Drag a button to move it. Select a button, then use - and + to change its size.",
                        "اسحب الزر لتحريكه. اختر زراً ثم استعمل - و + لتغيير حجمه."));
            } else if (tab == 1) {
                b.section(b.t("Theme", "السمة"));
                b.themeRows();
                b.y += b.dp(6f);
                b.section(b.t("Stick style", "شكل العصا"));
                int start = b.cardStart();
                float top = b.y;
                String autoLbl = b.t("Auto", "تلقائي");
                int curStick = stickStyleOverride;
                String[] stickOpts = { autoLbl, b.buttonStyleName(0), b.buttonStyleName(1), b.buttonStyleName(2) };
                int[] stickActs = { A_STICK_STYLE, A_STICK_STYLE, A_STICK_STYLE, A_STICK_STYLE };
                int[] stickArgs = { -1, 0, 1, 2 };
                boolean[] stickSel = { curStick < 0, curStick == 0, curStick == 1, curStick == 2 };
                b.choiceRow(b.t("Style", "الشكل"), stickOpts, stickActs, stickArgs, stickSel, true);
                int bs = buttonStyle;
                String[] faceOpts = { b.buttonStyleName(0), b.buttonStyleName(1), b.buttonStyleName(2) };
                int[] faceActs = { A_BUTTON_STYLE, A_BUTTON_STYLE, A_BUTTON_STYLE };
                int[] faceArgs = { 0, 1, 2 };
                boolean[] faceSel = { bs == 0, bs == 1, bs == 2 };
                b.choiceRow(b.t("Button style", "شكل الأزرار"), faceOpts, faceActs, faceArgs, faceSel, false);
                b.toggleRow(b.t("3D buttons (experimental)", "أزرار ثلاثية الأبعاد (تجريبي)"), buttons3d, A_TOGGLE_3D, 0);
                b.cardEnd(start, top);
                if (buttons3d) {
                    b.hint(b.t("Experimental - not finished yet. The 3D look is a preview; some shapes are still simple.",
                            "تجريبي - غير مكتمل بعد. المظهر ثلاثي الأبعاد معاينة؛ بعض الأشكال ما زالت بسيطة."));
                }
            } else if (tab == 2) {
                b.section(b.t("Stick", "العصا"));
                int start = b.cardStart();
                float top = b.y;
                boolean floating = floatingStick;
                b.choiceRow(b.t("Stick mode", "نمط العصا"),
                        new String[] { b.t("Mobile", "متحرك"), b.t("Fixed", "ثابت") },
                        new int[] { A_TOGGLE_FLOATING, A_TOGGLE_FLOATING },
                        new int[] { 0, 0 },
                        new boolean[] { floating, !floating }, true);
                b.sliderRow(b.t("Stick travel", "مدى العصا"), SF_RANGE, "%", false);
                b.sliderRow(b.t("Knob travel", "حركة المقبض"), SF_FREE, "%", false);
                b.sliderRow(b.t("Deadzone", "المنطقة الميتة"), SF_DEAD, "%", false);
                b.toggleRow(b.t("Invert X", "اعكس المحور الأفقي"), invertX, A_TOGGLE_INVERT_X, 0);
                b.toggleRow(b.t("Invert Y", "اعكس المحور العمودي"), invertY, A_TOGGLE_INVERT_Y, 0);
                b.cardEnd(start, top);
                b.y += b.dp(4f);

                b.section(b.t("Haptics", "الاهتزاز"));
                start = b.cardStart();
                top = b.y;
                b.toggleRow(b.t("Touch haptics", "اهتزاز اللمس"), hapticsOn, A_TOGGLE_HAPTICS, 0);
                b.sliderRow(b.t("Haptic strength", "قوة الاهتزاز"), SF_HAP_PCT, "%", false);
                b.sliderRow(b.t("Haptic length", "مدة الاهتزاز"), SF_HAP_MS, " ms", false);
                b.cardEnd(start, top);
                b.y += b.dp(6f);
                b.actionButtonIcon(b.t("Test vibration", "اختبار الاهتزاز"), A_TEST_HAPTIC, 0, false, IC_VIBRATE, false);

                b.section(b.t("Buttons", "الأزرار"));
                start = b.cardStart();
                top = b.y;
                b.toggleRow(b.t("Swap A/B and X/Y", "بدّل A/B و X/Y"), swapFace, A_TOGGLE_SWAP_FACE, 0);
                b.toggleRow(b.t("Swap left and right sticks", "بدّل العصا اليسرى واليمنى"), swapSticks, A_TOGGLE_SWAP_STICKS, 0);
                b.toggleRow(b.t("Swap L/R and ZL/ZR", "بدّل L/R و ZL/ZR"), swapTriggers, A_TOGGLE_SWAP_TRIGGERS, 0);
                b.toggleRow(b.t("Menu button on the left", "زر القائمة على اليسار"), menuLeft, A_TOGGLE_MENU_LEFT, 0);
                String[] turboEn = { "Turbo A", "Turbo B", "Turbo X", "Turbo Y" };
                String[] turboAr = { "توربو A", "توربو B", "توربو X", "توربو Y" };
                for (int bit = 0; bit < 4; bit++) {
                    boolean on = (turboMask & (1 << bit)) != 0;
                    b.toggleRow(b.t(turboEn[bit], turboAr[bit]), on, A_TOGGLE_TURBO, bit);
                }
                b.sliderRow(b.t("Turbo speed", "سرعة التوربو"), SF_TURBO, " Hz", false);
                b.cardEnd(start, top);
                b.y += b.dp(4f);

                b.section(b.t("Performance", "الأداء"));
                start = b.cardStart();
                top = b.y;
                String[] curveNames = { b.t("Linear", "خطي"), b.t("Precision", "دقيق"),
                        b.t("Responsive", "سريع"), b.t("Turbo", "توربو") };
                int curCurve = Math.max(0, Math.min(3, curve));
                boolean[] curveSel = { curCurve == 0, curCurve == 1, curCurve == 2, curCurve == 3 };
                b.choiceRow(b.t("Response curve", "منحنى الاستجابة"), curveNames,
                        new int[] { A_CURVE, A_CURVE, A_CURVE, A_CURVE },
                        new int[] { 0, 1, 2, 3 }, curveSel, true);
                int curRate = Math.max(0, Math.min(2, reportRateIndex));
                b.choiceRow(b.t("Report rate", "معدل الإرسال"),
                        new String[] { "125 Hz", "250 Hz", "500 Hz" },
                        new int[] { A_REPORT_RATE, A_REPORT_RATE, A_REPORT_RATE },
                        new int[] { 0, 1, 2 },
                        new boolean[] { curRate == 0, curRate == 1, curRate == 2 }, false);
                b.cardEnd(start, top);
            } else {
                // System tab: language, update, diagnostics, startup, profiles, about, reset.
                int cstate = connState();
                String hname = connectedHostName();
                b.section(b.t("Language", "اللغة"));
                b.languageGrid();

                b.section(b.t("Update", "التحديث"));
                int start = b.cardStart();
                float top = b.y;
                boolean clickable = true, chevron = true, hintOn = false;
                String updLbl, updVal;
                int st = UpdateBridge.state();
                int prog = UpdateBridge.progress();
                String upVer = UpdateBridge.version();
                String upAsset = UpdateBridge.asset();
                String upNotes = UpdateBridge.notes();
                if (st == UpdateBridge.ST_CHECKING) {
                    updLbl = b.t("Checking for updates", "جارٍ التحقق من التحديثات"); updVal = "…";
                    clickable = false; chevron = false;
                } else if (st == UpdateBridge.ST_UP_TO_DATE) {
                    updLbl = b.t("Check for updates", "التحقق من التحديثات"); updVal = b.t("Up to date", "محدّث");
                } else if (st == UpdateBridge.ST_AVAILABLE) {
                    updLbl = b.t("Update available", "يتوفر تحديث");
                    updVal = (upAsset == null || upAsset.isEmpty()) ? upVer : (upVer + " · " + upAsset);
                    hintOn = true;
                } else if (st == UpdateBridge.ST_DOWNLOADING) {
                    updLbl = b.t("Downloading update", "جارٍ تنزيل التحديث");
                    updVal = Math.max(0, Math.min(100, prog)) + "%";
                    clickable = false; chevron = false; hintOn = true;
                } else if (st == UpdateBridge.ST_INSTALLING) {
                    updLbl = b.t("Installing update", "جارٍ تثبيت التحديث"); updVal = "…";
                    clickable = false; chevron = false; hintOn = true;
                } else if (st == UpdateBridge.ST_FAILED) {
                    updLbl = b.t("Update failed", "فشل التحديث"); updVal = b.t("Tap to retry", "اضغط لإعادة المحاولة");
                } else if (st == UpdateBridge.ST_NEED_PERMISSION) {
                    updLbl = b.t("Allow app installs", "اسمح بتثبيت التطبيقات"); updVal = b.t("Tap to open", "اضغط للفتح");
                } else if (st == UpdateBridge.ST_NEED_OVERLAY) {
                    updLbl = b.t("Allow display over other apps", "اسمح بالعرض فوق التطبيقات الأخرى");
                    updVal = b.t("Tap to open", "اضغط للفتح");
                } else if (st == UpdateBridge.ST_NEED_UNINSTALL) {
                    updLbl = b.t("Update needs a fresh install", "التحديث يحتاج تثبيتًا جديدًا");
                    updVal = b.t("Tap to remove old app", "اضغط لإزالة التطبيق القديم");
                    hintOn = true;
                } else {
                    updLbl = b.t("Checking for updates", "جارٍ التحقق من التحديثات"); updVal = "…";
                    clickable = false; chevron = false;
                }
                int updAct = clickable ? A_UPDATE_NOW : A_SET_TAB;
                int updArg = clickable ? 0 : 3;
                int lead = LEAD_ICON, leadIcon = IC_UPDATE;
                if (st == UpdateBridge.ST_AVAILABLE) lead = LEAD_BADGE;
                else if (st == UpdateBridge.ST_CHECKING || st == UpdateBridge.ST_DOWNLOADING
                        || st == UpdateBridge.ST_INSTALLING) lead = LEAD_SPINNER;
                b.navRow(updLbl, updVal, updAct, updArg, chevron, lead, leadIcon);
                b.cardEnd(start, top);
                if (hintOn) {
                    if (st == UpdateBridge.ST_NEED_UNINSTALL) {
                        b.hint(b.t("The new update is saved in Downloads. Android cannot install it over the old version because the signing key changed. Tap the row, confirm removal, then open Downloads and install the new APK.",
                                "حُفظ التحديث الجديد في مجلد التنزيلات. لا يستطيع أندرويد تثبيته فوق النسخة القديمة لأن مفتاح التوقيع تغيّر. اضغط الصف، وأكّد الإزالة، ثم افتح التنزيلات وثبّت ملف APK الجديد."));
                    } else if (st == UpdateBridge.ST_AVAILABLE) {
                        String notes = upNotes == null ? "" : upNotes.trim();
                        if (notes.length() > 0) {
                            String n = notes.length() > 700 ? notes.substring(0, 700) + "…" : notes;
                            StringBuilder flat = new StringBuilder();
                            String[] ls = n.split("\n");
                            for (int i = 0; i < ls.length; i++) {
                                String l = ls[i].trim();
                                while (l.startsWith("#")) l = l.substring(1).trim();
                                if (l.length() == 0) continue;
                                if (flat.length() > 0) flat.append(' ');
                                flat.append(l);
                            }
                            b.hint(flat.toString());
                        }
                        b.hint(b.t("The app downloads the APK that matches this build: universal, arm64 or armv7.",
                                "ينزّل التطبيق ملف APK المطابق لهذه النسخة: شامل أو arm64 أو armv7."));
                    } else {
                        b.hint(b.t("Android asks you to confirm the install. Controlatron reopens after the update.",
                                "يطلب أندرويد تأكيد التثبيت. يعيد Controlatron فتحه بعد التحديث."));
                    }
                } else if (st == UpdateBridge.ST_NEED_OVERLAY) {
                    b.hint(b.t("Needed so Controlatron can reopen itself after the update.",
                            "مطلوب لكي يعيد Controlatron فتح نفسه بعد التحديث."));
                } else if (st == UpdateBridge.ST_FAILED) {
                    b.hint(b.t("Could not check or download the update. Check the internet connection and tap again.",
                            "تعذّر التحقق أو تنزيل التحديث. تحقق من اتصال الإنترنت واضغط مرة أخرى."));
                }

                b.section(b.t("Diagnostics", "التشخيص"));
                start = b.cardStart();
                top = b.y;
                String linkTxt;
                switch (cstate) {
                    case 4: linkTxt = b.t("Connected", "متصل"); break;
                    case 3: linkTxt = b.t("Ready", "جاهز"); break;
                    case 5: linkTxt = b.t("Reconnecting", "إعادة المحاولة"); break;
                    case 6: linkTxt = b.t("Bluetooth off", "البلوتوث مغلق"); break;
                    case 7: linkTxt = b.t("Permission needed", "إذن مطلوب"); break;
                    case 0: case 1: case 2: linkTxt = b.t("Starting", "جارٍ التشغيل"); break;
                    default: linkTxt = b.t("Bluetooth error - retrying", "خطأ في البلوتوث - إعادة المحاولة"); break;
                }
                b.infoRow(b.t("Link", "الاتصال"), linkTxt, true);
                String pcVal = (cstate == 4 && hname.length() > 0) ? hname : b.t("No PC connected", "لا يوجد كمبيوتر متصل");
                b.infoRow(b.t("PC", "الكمبيوتر"), pcVal, false);
                long tsec = 0;
                if (cstate == 4 && connectedAt > 0) tsec = Math.max(0L, (System.currentTimeMillis() - connectedAt) / 1000L);
                String linkTime;
                if (cstate == 4 && tsec > 0) {
                    linkTime = tsec >= 3600 ? String.format("%d:%02d:%02d", tsec / 3600, (tsec % 3600) / 60, tsec % 60)
                            : String.format("%02d:%02d", tsec / 60, tsec % 60);
                } else linkTime = "—";
                b.infoRow(b.t("Link time", "مدة الاتصال"), linkTime, false);
                int latMs = (int) Math.max(0L, latencyNs / 1_000_000L);
                b.infoRow(b.t("Latency", "زمن الاستجابة"), latMs + " ms", false);
                b.infoRow(b.t("Mode", "الوضع"), b.t("Gamepad", "يد اللعب"), false);
                int rateHz = reportRateIndex == 0 ? 125 : reportRateIndex == 1 ? 250 : 500;
                b.infoRow(b.t("Report rate", "معدل الإرسال"), rateHz + " Hz", false);
                b.infoRow(b.t("Reports sent", "التقارير المرسلة"), String.valueOf(reportsSent), false);
                b.infoRow(b.t("Send failures", "فشل الإرسال"), String.valueOf(reportsFailed), false);
                b.infoRow(b.t("Reconnects", "إعادة الاتصال"), String.valueOf(reconnects), false);
                b.cardEnd(start, top);
                b.y += b.dp(6f);
                b.actionButton(b.t("Share diagnostics", "مشاركة التشخيص"), A_SHARE_DIAG, 0, false);
                b.actionButton(b.t("Reset counters", "تصفير العدادات"), A_RESET_STATS, 0, false);

                b.section(b.t("Startup", "بدء التشغيل"));
                start = b.cardStart();
                top = b.y;
                b.toggleRow(b.t("Show splash screen", "إظهار شاشة البداية"), showSplash, A_TOGGLE_SPLASH, 0);
                b.toggleRow(b.t("Keep screen on", "إبقاء الشاشة مضاءة"), keepScreenOn, A_TOGGLE_KEEP_ON, 0);
                b.toggleRow(b.t("Snooze when idle", "الوضع الخفيف عند الخمول"), idleSnooze, A_TOGGLE_IDLE_SNOOZE, 0);
                b.sliderRow(b.t("Snooze after", "الخمول بعد"), SF_IDLE, " min", false);
                b.cardEnd(start, top);
                b.y += b.dp(4f);
                b.hint(b.t("Snooze stops input reports when you do not touch the pad for a while, to save battery. Tap the screen to wake.",
                        "الوضع الخفيف يوقف إرسال تقارير الإدخال عند عدم لمس اللوحة لمدة، لتوفير البطارية. اضغط على الشاشة للإيقاظ."));
                b.hint(b.t("Snooze also lets the screen turn off, to save battery.",
                        "الوضع الخفيف يسمح أيضاً بإطفاء الشاشة لتوفير البطارية."));
                b.y += b.dp(6f);
                b.actionButton(b.t("Show tutorial again", "إظهار الشرح مرة أخرى"), A_SHOW_TUTORIAL, 0, false);

                b.section(b.t("Profiles", "الملفات الشخصية"));
                b.profileRows();
                b.hint(b.t("A slot saved while a PC is connected remembers that PC and loads when it connects. Tap a name to rename it, or Del to remove the slot.",
                        "الخانة التي تحفظها أثناء اتصال كمبيوتر تتذكر ذلك الكمبيوتر وتُحمَّل عند اتصاله. اضغط على الاسم لإعادة تسميته، أو حذف لإزالة الخانة."));

                b.section(b.t("About", "حول التطبيق"));
                start = b.cardStart();
                top = b.y;
                b.infoRow(b.t("App", "التطبيق"), "Controlatron", true);
                b.infoRow(b.t("Developer", "المطوّر"), "Mouhamed Dhia Chemkhi", false);
                b.infoRow(b.t("Publisher", "الناشر"), "Xoventic", false);
                b.infoRow(b.t("Version", "الإصدار"), "9.21-Java", false);
                b.cardEnd(start, top);

                b.section(b.t("Reset", "إعادة الضبط"));
                b.actionButton(b.t("Reset all settings", "إعادة ضبط كل الإعدادات"), A_RESET_ALL, 0, false);
            }
        }
        /* ---- content cache (same keys/geometry as Rust ui.rs) -------------- */
        private String buildKey() {
            StringBuilder k = new StringBuilder();
            k.append(scr).append('|').append(tab).append('|');
            k.append(themeIndex).append('|').append(buttonStyle).append('|').append(buttons3d).append('|');
            k.append(stickStyleOverride).append('|').append(Strings.lang).append('|');
            k.append(floatingStick).append(',').append(stickFree).append(',').append(stickFreePct).append(',');
            k.append(stickRangePct).append(',').append(invertX).append(',').append(invertY).append(',');
            k.append(deadzonePct).append(',').append(curve).append(',').append(reportRateIndex).append(',');
            k.append(hapticsOn).append(',').append(hapticPct).append(',').append(hapticMs).append(',');
            k.append(swapFace).append(',').append(swapSticks).append(',').append(swapTriggers).append(',');
            k.append(keepScreenOn).append(',').append(menuLeft).append(',').append(showSplash).append(',');
            k.append(uiScalePct).append(',').append(stickScalePct).append(',').append(buttonPct).append(',');
            k.append(menuScalePct).append(',').append(turboMask).append(',').append(turboHz).append(',');
            k.append(idleSnooze).append(',').append(idleMinutes).append('|');
            k.append(connState()).append('|').append(connectedHostName()).append('|');
            k.append(reportsSent).append(',').append(reportsFailed).append(',').append(reconnects).append(',');
            k.append((int) (latencyNs / 1_000_000L)).append(',');
            k.append((connectedAt > 0 && host != null) ? (System.currentTimeMillis() - connectedAt) / 1000L : 0L).append('|');
            k.append(UpdateBridge.state()).append(',').append(UpdateBridge.progress()).append(',');
            k.append(UpdateBridge.version()).append(',').append(UpdateBridge.asset()).append(',');
            k.append(UpdateBridge.notes()).append('|');
            k.append((int) W).append('x').append((int) H).append('|');
            ArrayList<String> profiles = new ArrayList<>();
            JSONArray pa = readProfiles();
            for (int i = 0; i < 5; i++) {
                JSONObject o = pa.optJSONObject(i);
                profiles.add(o == null ? "" : o.optString("name", ""));
            }
            k.append(profiles.toString()).append('|');
            ArrayList<String[]> bts = bondedList();
            for (int i = 0; i < bts.size(); i++) k.append(bts.get(i)[0]).append(':').append(bts.get(i)[1]).append(';');
            return k.toString();
        }

        private void ensureContent() {
            refreshThemeCache();
            String key = buildKey();
            if (!dirty && key.equals(cacheKey)) return;
            cacheKey = key;
            dirty = false;
            B b = new B();
            b.d = dp;
            b.rtl = isRtlLang();
            b.lang = Strings.lang;
            b.spinner = false;
            float mm = Math.min(W, H);
            if (scr == SCR_MENU) {
                float dw = Math.min(Math.max(W * 0.44f, 320f * dp), W * 0.50f);
                float pad = 16f * dp;
                cAreaX = 0f;
                cAreaY = 12f * dp;
                cAreaW = dw - 2f * pad;
                cAreaH = H - cAreaY - 18f * dp;
                b.x = 0f; b.cw = cAreaW; b.y = 0f;
                buildMenu(b);
                cContentH = Math.max(1f, (float) Math.ceil(b.y));
                cScrollMax = Math.max(0f, cContentH - cAreaH);
            } else {
                float colW = Math.min(W, 620f * dp);
                float colX = (W - colW) / 2f;
                float padX = colX + 16f * dp;
                float cw = colW - 32f * dp;
                b.x = padX; b.cw = cw; b.y = 14f * dp;
                // Back pill.
                float pillH = 38f * dp, pillDepth = 3f * dp, pillFaceH = pillH - pillDepth;
                String backTxt = T.tr(b.lang, "Back", "رجوع");
                float backSize = 13.5f * dp, backArrow = 12f * dp;
                float backTw = txtW(backTxt, backSize, false);
                float backW = backTw + backArrow + 34f * dp;
                float pillX = b.rtl ? padX + cw - backW : padX;
                float pillY = b.y;
                b.btn3dW(pillX, pillY, backW, pillFaceH, pillFaceH / 2f, neutralFace(), neutralEdge(), pillDepth);
                float groupW = backArrow + backTw;
                float groupX = pillX + (backW - groupW) / 2f;
                float pillCy = pillY + pillFaceH / 2f;
                float chevCx, textX;
                if (b.rtl) { chevCx = groupX + backTw + backArrow / 2f; textX = groupX; }
                else { chevCx = groupX + backArrow / 2f; textX = groupX + backArrow; }
                b.chevW(chevCx, pillCy, 8f * dp, labelText(), 2f * dp, b.rtl ? 1 : -1);
                b.textAt(textX, pillCy + backSize * 0.35f, backSize, labelText(), backTxt, AL_L, false);
                Hot hb = new Hot();
                hb.kind = 0; hb.action = A_GO_MENU;
                hb.x = pillX - 4f * dp; hb.y = pillY - 4f * dp;
                hb.w = backW + 8f * dp; hb.h = pillH + 8f * dp;
                b.hits.add(hb);
                // Title.
                float titleSize = 26f * dp;
                float titleBase = pillY + pillH + 36f * dp;
                String titleTxt = T.tr(b.lang, "Settings", "الإعدادات");
                if (b.rtl) b.textAt(padX + cw, titleBase, titleSize, themeCacheText, titleTxt, AL_R, true);
                else b.textAt(padX, titleBase, titleSize, themeCacheText, titleTxt, AL_L, true);
                // Breadcrumb.
                float subSize = 11.5f * dp;
                float subBase = titleBase + 22f * dp;
                int subCol = quietText();
                String themeName = T.themeName(b.lang, Math.min(themeIndex, 7));
                if (b.rtl) {
                    String[] pieces = { "Controlatron", " / السمة", " " + themeName };
                    float px = padX + cw;
                    for (int i = 0; i < pieces.length; i++) {
                        float pw = txtW(pieces[i], subSize, false);
                        b.textAt(px - pw, subBase, subSize, subCol, pieces[i], AL_L, false);
                        px -= pw;
                    }
                } else {
                    b.textAt(padX, subBase, subSize, subCol, "Controlatron  /  " + themeName, AL_L, false);
                }
                // Tabs.
                float tabsY = subBase + 13f * dp;
                float tabsH = 46f * dp;
                b.rectW(padX, tabsY, cw, tabsH, tabsH / 2f, blend(themeCachePanel, 0xFFFFFFFF, 0.06f));
                String[] tabLabels = {
                        T.tr(b.lang, "Pad", "اليد"), T.tr(b.lang, "Look", "المظهر"),
                        T.tr(b.lang, "Feel", "الإحساس"), T.tr(b.lang, "System", "النظام")
                };
                float slotW = cw / 4f, tabSize = 13.5f * dp, tabDepth = 2.5f * dp, tabInset = 3f * dp;
                float tabFaceH = tabsH - 2f * tabInset - tabDepth;
                int[] tabIcons = { IC_PAD, IC_LOOK, IC_FEEL, IC_SYSTEM };
                for (int i = 0; i < 4; i++) {
                    int slot = b.rtl ? 3 - i : i;
                    float sx = padX + slot * slotW;
                    boolean on = tab == i;
                    float fx = sx + tabInset, fy = tabsY + tabInset, fw = slotW - 2f * tabInset;
                    if (on) {
                        b.btn3dW(fx, fy, fw, tabFaceH, tabFaceH / 2f, accentFace(), accentEdge(), tabDepth);
                    } else {
                        b.btn3dW(fx, fy, fw, tabFaceH, tabFaceH / 2f, idleTabFace(), idleTabEdge(), tabDepth * 0.6f);
                    }
                    int color = on ? onAccent() : labelText();
                    float faceCy = tabsY + tabInset + tabFaceH / 2f;
                    float baseY = faceCy + tabSize * 0.35f;
                    float isz = 14f * dp, igap = 6f * dp;
                    float tw = txtW(tabLabels[i], tabSize, on);
                    float stx = sx + (slotW - (isz + igap + tw)) / 2f;
                    b.iconW(tabIcons[i], stx + isz / 2f, faceCy, isz, color, 1.7f * dp);
                    b.textAt(stx + isz + igap, baseY, tabSize, color, tabLabels[i], AL_L, on);
                    Hot ht = new Hot();
                    ht.kind = 0; ht.x = sx; ht.y = tabsY; ht.w = slotW; ht.h = tabsH;
                    ht.action = A_SET_TAB; ht.arg = i;
                    b.hits.add(ht);
                }
                b.y = tabsY + tabsH + 12f * dp;
                buildSettings(b, tab);
                cContentH = Math.max(1f, (float) Math.ceil(b.y + 18f * dp));
                cScrollMax = Math.max(0f, cContentH - H);
                cAreaX = 0f; cAreaY = 0f; cAreaW = W; cAreaH = H;
            }
            cws = b.ws;
            chits = b.hits;
            cSpinner = b.spinner;
            cSpinX = b.spinX;
            cSpinY = b.spinY;
            cSpinR = b.spinR;
            cbtns = collectBtns(cws);
            cHitBtns = collectHitBtns(cbtns, chits);
        }

        private ArrayList<BtnFace> collectBtns(ArrayList<Wd> ws) {
            ArrayList<BtnFace> out = new ArrayList<>();
            for (int i = 0; i < ws.size(); i++) {
                Wd w = ws.get(i);
                if (w.kind != W_BTN) continue;
                BtnFace bf = new BtnFace();
                bf.x = w.x; bf.y = w.y; bf.w = w.w; bf.h = w.h;
                bf.radius = w.r; bf.face = w.col1; bf.edge = w.col2; bf.depth = w.depth;
                for (int j = i + 1; j < ws.size(); j++) {
                    Wd w2 = ws.get(j);
                    if (w2.kind == W_BTN || w2.kind == W_RECT || w2.kind == W_LINE || w2.kind == W_SLIDER) break;
                    boolean in = false;
                    if (w2.kind == W_SWITCH) {
                        float cx = w2.x + w2.w / 2f, cy = w2.y + w2.h / 2f;
                        in = cx >= w.x && cx <= w.x + w.w && cy >= w.y && cy <= w.y + w.h + bf.depth;
                    } else if (w2.kind == W_TEXT) {
                        in = w2.x >= w.x && w2.x <= w.x + w.w && w2.y >= w.y
                                && w2.y <= w.y + w.h + bf.depth + w2.size * 0.6f;
                    } else if (w2.kind == W_XICON || w2.kind == W_CHEV || w2.kind == W_CIRCLE || w2.kind == W_ICON) {
                        in = w2.x >= w.x && w2.x <= w.x + w.w && w2.y >= w.y && w2.y <= w.y + w.h + bf.depth;
                    }
                    if (in) bf.parts.add(w2);
                }
                out.add(bf);
            }
            return out;
        }

        private int[] collectHitBtns(ArrayList<BtnFace> btns, ArrayList<Hot> hs) {
            int[] out = new int[hs.size()];
            for (int i = 0; i < hs.size(); i++) {
                out[i] = -1;
                Hot h = hs.get(i);
                float cx = h.x + h.w / 2f, cy = h.y + h.h / 2f;
                for (int j = 0; j < btns.size(); j++) {
                    BtnFace b = btns.get(j);
                    if (cx >= b.x - 2f && cx <= b.x + b.w + 2f && cy >= b.y - 2f && cy <= b.y + b.h + b.depth + 2f) {
                        out[i] = j;
                        break;
                    }
                }
            }
            return out;
        }

        /* ---- hit areas and geometry --------------------------------------- */
        private void updateGeometry() {
            if (W <= 0f || H <= 0f) { W = getWidth(); H = getHeight(); dp = Math.min(W, H) / 411.43f; }
            if (scr == SCR_MENU) {
                float dw = Math.min(Math.max(W * 0.44f, 320f * dp), W * 0.50f);
                float pad = 16f * dp;
                contentAreaX = dw; /* scrim left of drawer */
                contentAreaY = 0f; contentAreaW = W - dw; contentAreaH = H;
            } else {
                contentAreaX = 0f; contentAreaY = 0f; contentAreaW = W; contentAreaH = H;
            }
        }

        private void rebuildHits() {
            hits.clear();
            ensureContent();
            updateGeometry();
            if (scr == SCR_MENU) {
                Hot scrim = new Hot();
                scrim.kind = 0; scrim.action = A_CLOSE_MENU; scrim.x = 0; scrim.y = 0; scrim.w = W; scrim.h = H;
                hits.add(scrim);
                scrollMaxNow = cScrollMax;
                menuScroll = Math.max(0f, Math.min(cScrollMax, menuScroll));
                float dw = Math.min(Math.max(W * 0.44f, 320f * dp), W * 0.50f);
                float dx = isRtlLang() ? W - dw : 0f;
                float pad = 16f * dp;
                float ox = dx + pad, oy = 12f * dp - menuScroll;
                contentAreaX = ox; contentAreaY = 12f * dp;
                contentAreaW = dw - 2f * pad; contentAreaH = H - 12f * dp - 18f * dp;
                for (int i = 0; i < chits.size(); i++) hits.add(shiftHot(chits.get(i), ox, oy));
            } else if (scr == SCR_SETTINGS) {
                scrollMaxNow = cScrollMax;
                scroll[tab] = Math.max(0f, Math.min(cScrollMax, scroll[tab]));
                float oy = -scroll[tab];
                for (int i = 0; i < chits.size(); i++) hits.add(shiftHot(chits.get(i), 0f, oy));
            }
        }

        private Hot shiftHot(Hot h, float ox, float oy) {
            Hot n = new Hot();
            n.kind = h.kind; n.action = h.action; n.arg = h.arg; n.field = h.field; n.sarg = h.sarg;
            n.x = h.x + ox; n.y = h.y + oy; n.w = h.w; n.h = h.h;
            n.tx = h.tx + ox; n.ty = h.ty + oy; n.tw = h.tw; n.th = h.th;
            return n;
        }

        private Hot hitAt(float x, float y) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                if (hits.get(i).has(x, y)) return hits.get(i);
            }
            return null;
        }

        /* ---- drawing: menu / settings / press / toast --------------------- */
        private void drawPress(Canvas c, float ox, float oy, float clipX, float clipY, float clipW, float clipH) {
            if (press == null) return;
            Press p = press;
            float t = Math.min(1f, Math.max(0f, (System.nanoTime() - p.start) / 1e6f / Math.max(0.001f, p.dur)));
            boolean done = t >= 1f;
            float v = p.value();
            if (done && p.to <= 0f) { press = null; return; }
            if (Math.abs(v) <= 0.002f) return;
            BtnFace btn = null;
            if (p.btn >= 0 && p.btn < cbtns.size()) {
                BtnFace b = cbtns.get(p.btn);
                if (Math.abs(b.x - p.x) < 1f && Math.abs(b.y - p.y) < 1f
                        && Math.abs(b.w - p.w) < 1f && Math.abs(b.h - p.h) < 1f) btn = b;
            }
            if (btn == null) { press = null; return; }
            float rx = btn.x + ox, ry = btn.y + oy, rw = btn.w, rh = btn.h;
            float rad = Math.min(btn.radius, Math.min(rw, rh) / 2f);
            float vv = Math.max(-0.18f, Math.min(1.15f, v));
            float offX = btn.depth * p.dx * 0.70f * vv;
            float offY = btn.depth * (p.dy * 0.70f + 0.22f) * vv;
            c.save();
            c.clipRect(clipX, clipY, clipX + clipW, clipY + clipH);
            float glowA = Math.max(0f, Math.min(1f, Math.max(0f, v) * 0.45f));
            if ((int) (glowA * 255f) > 2) {
                int gc = blend(btn.face, 0xFFFFFFFF, 0.55f);
                int ga = (gc & 0x00FFFFFF) | (((int) (glowA * 255f)) << 24);
                strokeRound(c, rx - 2f, ry - 2f, rw + 4f, rh + btn.depth + 4f, rad + 2f, ga, 2f);
            }
            fillRound(c, rx, ry, rw, rh + btn.depth, rad, btn.edge);
            int face = blend(btn.face, 0xFF000000, 0.10f * Math.max(0f, v));
            float fx = rx + offX, fy = ry + offY;
            drawBtnFace(c, fx, fy, rw, rh, rad, face);
            if (Math.max(0f, v) > 0.05f) {
                fillRound(c, fx + rad * 0.6f, fy + 1.2f, Math.max(1f, rw - rad * 1.2f), 1.4f, 0.7f, 0x26FFFFFF);
            }
            for (int i = 0; i < btn.parts.size(); i++) {
                drawWidget(c, btn.parts.get(i), ox + offX, oy + offY);
            }
            c.restore();
        }

        private void drawMenu(Canvas c, float ease) {
            boolean rtl = isRtlLang();
            float mm = Math.min(W, H);
            int a0 = (int) (0xE0 * ease), a1 = (int) (0xB4 * ease);
            Paint p = new Paint();
            p.setShader(new LinearGradient(0f, 0f, W, H, (a0 << 24), (a1 << 24), Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, W, H, p);
            float dw = Math.min(Math.max(W * 0.44f, 320f * dp), W * 0.50f);
            float dx = rtl ? W - dw * ease : -(dw * (1f - ease));
            float r = mm * 0.030f;
            float tl = rtl ? r : 0f, tr = rtl ? 0f : r, br = rtl ? 0f : r, bl = rtl ? r : 0f;
            int top = blend(themeCachePanel, 0xFFFFFFFF, 0.06f);
            int bot = blend(themeCachePanel, 0xFF000000, 0.28f);
            float maxr = Math.max(0f, Math.min(dw, H) / 2f);
            Path pp = new Path();
            pp.addRoundRect(new RectF(dx, 0f, dx + dw, H),
                    new float[] { Math.min(tl, maxr), Math.min(tl, maxr), Math.min(tr, maxr), Math.min(tr, maxr),
                            Math.min(br, maxr), Math.min(br, maxr), Math.min(bl, maxr), Math.min(bl, maxr) },
                    Path.Direction.CW);
            Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
            gp.setShader(new LinearGradient(dx + dw, 0f, dx, H, top, bot, Shader.TileMode.CLAMP));
            c.drawPath(pp, gp);

            float pad = 16f * dp;
            float areaX = dx + pad;
            float areaW = dw - 2f * pad;
            float areaY = 12f * dp;
            float areaH = H - areaY - 18f * dp;
            float scroll = Math.max(0f, Math.min(cScrollMax, menuScroll));
            menuScroll = scroll;
            float oy = areaY - scroll;
            c.save();
            c.clipRect(areaX, areaY, areaX + areaW, areaY + areaH);
            for (int i = 0; i < cws.size(); i++) drawWidget(c, cws.get(i), areaX, oy);
            drawPress(c, areaX, oy, areaX, areaY, areaW, areaH);
            c.restore();
        }

        private void drawSettings(Canvas c, float ease) {
            Paint bp = new Paint();
            bp.setShader(new LinearGradient(W, 0f, 0f, H,
                    blend(themeCachePanel, 0xFFFFFFFF, 0.06f), blend(themeCachePanel, 0xFF000000, 0.28f),
                    Shader.TileMode.CLAMP));
            c.drawRect(0f, 0f, W, H, bp);
            float slide = (1f - ease) * 26f * dp;
            float sc = Math.max(0f, Math.min(cScrollMax, scroll[tab]));
            scroll[tab] = sc;
            float oy = slide - sc;
            int st = UpdateBridge.state();
            if (cSpinner && (st == UpdateBridge.ST_CHECKING || st == UpdateBridge.ST_DOWNLOADING
                    || st == UpdateBridge.ST_INSTALLING)) {
                drawSpinner(c, cSpinX, cSpinY + oy, cSpinR, dp);
            }
            for (int i = 0; i < cws.size(); i++) drawWidget(c, cws.get(i), 0f, oy);
            drawPress(c, 0f, oy, 0f, 0f, W, H);
        }

        private int withAlpha(int color, float alpha) {
            int a = (int) Math.round(((color >>> 24) & 0xFF) * alpha);
            if (a < 0) a = 0;
            if (a > 255) a = 255;
            return (color & 0x00FFFFFF) | (a << 24);
        }

        private void drawToast(Canvas c) {
            if (toastMsg == null) return;
            float elapsed = (System.currentTimeMillis() - toastAt) / 1000f;
            if (elapsed >= 1.6f) { toastMsg = null; return; }
            float alpha = elapsed > 1.25f ? Math.max(0f, Math.min(1f, (1.6f - elapsed) / 0.35f)) : 1f;
            boolean rtl = isRtlLang();
            float d = dp;
            float size = 14f * d;
            float tw = txtW(toastMsg, size, true);
            float padX = 18f * d;
            float bh = size + 20f * d;
            float bw = Math.min(tw + padX * 2f, W - 32f * d);
            float bx = (W - bw) / 2f;
            float by = H - bh - 26f * d;
            fillRound(c, bx, by, bw, bh, bh / 2f, withAlpha(blend(themeCachePanel, themeCacheAccent, 0.22f), alpha));
            drawText(c, toastMsg, bx + bw / 2f, by + bh / 2f + size * 0.35f, size,
                    withAlpha(themeCacheText, alpha), AL_C, true);
        }

        /* ---- overlay cards (crash / help / tutorial) ---------------------- */
        private void drawCard(Canvas c, String title, String body, boolean share) {
            boolean rtl = isRtlLang();
            boolean zh = Strings.lang == 2;
            float d = Math.min(W, H) / 411.43f;
            Paint p = new Paint();
            p.setColor(0xE6000000);
            c.drawRect(0f, 0f, W, H, p);
            float padX = 22f * d, padTop = 20f * d;
            float cardW = Math.min(380f * d, W * 0.86f);
            float maxTextW = cardW - 2f * padX;
            float titleSize = 21f * d, bodySize = 14f * d;
            float lineH = bodySize + 6f * d;
            ArrayList<String> lines = wrapText(body, bodySize, rtl, zh, maxTextW);
            float bodyH = lines.isEmpty() ? bodySize : lines.size() * lineH - 6f * d;
            float gap = 14f * d, buttonH = 46f * d, depth = 4f * d;
            float cardH = padTop + titleSize + gap + bodyH + gap + buttonH + padTop;
            float cardX = (W - cardW) / 2f;
            float cardY = (H - cardH) / 2f;
            float rad = 24f * d;
            Path path = roundPath(cardX, cardY, cardW, cardH, rad);
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            cp.setShader(new LinearGradient(cardX, cardY, cardX, cardY + cardH,
                    blend(themeCachePanel, 0xFFFFFFFF, 0.09f), blend(themeCachePanel, 0xFF000000, 0.16f),
                    Shader.TileMode.CLAMP));
            c.drawPath(path, cp);
            float anchorX = rtl ? cardX + cardW - padX : cardX + padX;
            int align = rtl ? AL_R : AL_L;
            float y = cardY + padTop;
            drawText(c, title, anchorX, y + titleSize * 0.9f, titleSize, themeCacheText, align, true);
            y += titleSize + gap;
            int bodyCol = labelText();
            for (int i = 0; i < lines.size(); i++) {
                drawText(c, lines.get(i), anchorX, y + bodySize + i * lineH, bodySize, bodyCol, align, false);
            }
            y += bodyH + gap;
            float fullW = cardW - 2f * padX;
            float br = 14f * d;
            int edge = lightPanel() ? blend(themeCachePanel, 0xFF000000, 0.22f) : blend(themeCachePanel, 0xFF000000, 0.42f);
            float lsize = 15f * d;
            hits.clear();
            Hot outside = new Hot();
            outside.kind = 0; outside.action = A_CLOSE_HELP; outside.x = 0; outside.y = 0;
            outside.w = W; outside.h = H;
            hits.add(outside);
            int lang = Strings.lang;
            if (share) {
                float gapB = 10f * d;
                float bw = (fullW - gapB) / 2f;
                float x1 = cardX + padX, x2 = cardX + padX + bw + gapB;
                String[] lbls = { T.tr(lang, "GOT IT", "فهمت"), T.tr(lang, "SEND LOG", "أرسل السجل") };
                int[] acts = { A_CLOSE_HELP, A_SHARE_CRASH };
                boolean[] primary = { false, true };
                for (int i = 0; i < 2; i++) {
                    float rx = i == 0 ? x1 : x2;
                    fillRound(c, rx, y + depth, bw, buttonH, br, edge);
                    if (primary[i]) drawBtnFace(c, rx, y, bw, buttonH, br, themeCacheAccent);
                    else drawBtnFace(c, rx, y, bw, buttonH, br, themeCachePanel);
                    int color = primary[i] ? onAccent() : labelText();
                    drawText(c, lbls[i], rx + bw / 2f, y + buttonH / 2f + lsize * 0.35f, lsize, color, AL_C, true);
                    Hot h = new Hot();
                    h.kind = 0; h.action = acts[i];
                    h.x = rx - 4f * d; h.y = y - 4f * d; h.w = bw + 8f * d; h.h = buttonH + 8f * d;
                    hits.add(h);
                }
            } else {
                float bx = cardX + padX;
                fillRound(c, bx, y + depth, fullW, buttonH, br, edge);
                drawBtnFace(c, bx, y, fullW, buttonH, br, themeCacheAccent);
                String lbl = T.tr(lang, "GOT IT", "فهمت");
                drawText(c, lbl, bx + fullW / 2f, y + buttonH / 2f + lsize * 0.35f, lsize, onAccent(), AL_C, true);
                Hot h = new Hot();
                h.kind = 0; h.action = A_CLOSE_HELP;
                h.x = bx - 4f * d; h.y = y - 4f * d; h.w = fullW + 8f * d; h.h = buttonH + 8f * d;
                hits.add(h);
            }
        }

        private void drawTutorial(Canvas c) {
            int lang = Strings.lang;
            boolean rtl = (lang == 0);
            boolean zh = lang == 2;
            int step = Math.max(0, Math.min(3, tutorialStep));
            float d = Math.min(W, H) / 411.43f;
            Paint p = new Paint();
            p.setColor(0xE6000000);
            c.drawRect(0f, 0f, W, H, p);
            String title = T.tutorialTitle(lang, step);
            String body = T.tutorialBody(lang, step);
            float padX = 20f * d, padTop = 18f * d, padBottom = 16f * d;
            float cardW = Math.min(380f * d, W * 0.86f);
            float maxTextW = cardW - 2f * padX;
            float countSize = 11f * d, titleSize = 24f * d, bodySize = 14f * d;
            float lineH = bodySize + 5f * d;
            ArrayList<String> lines = wrapText(body, bodySize, rtl, zh, maxTextW);
            float bodyH = lines.isEmpty() ? bodySize : lines.size() * lineH - 5f * d;
            float dotsH = 7f * d, btnDepth = 4f * d, buttonH = 50f * d;
            float cardH = padTop + countSize + 6f * d + titleSize + 10f * d + bodyH
                    + 16f * d + dotsH + 16f * d + buttonH + padBottom;
            float cardX = (W - cardW) / 2f;
            float cardY = (H - cardH) / 2f;
            Path path = roundPath(cardX, cardY, cardW, cardH, 26f * d);
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            cp.setShader(new LinearGradient(cardX, cardY, cardX, cardY + cardH,
                    blend(themeCachePanel, 0xFFFFFFFF, 0.09f), blend(themeCachePanel, 0xFF000000, 0.16f),
                    Shader.TileMode.CLAMP));
            c.drawPath(path, cp);
            float anchorX = rtl ? cardX + cardW - padX : cardX + padX;
            int align = rtl ? AL_R : AL_L;
            float y = cardY + padTop;
            drawText(c, (step + 1) + " / 4", anchorX, y + countSize, countSize, themeCacheAccent, align, true);
            y += countSize + 6f * d;
            drawText(c, title, anchorX, y + titleSize, titleSize, themeCacheText, align, true);
            y += titleSize + 10f * d;
            int quiet = quietText();
            for (int i = 0; i < lines.size(); i++) {
                drawText(c, lines.get(i), anchorX, y + bodySize + i * lineH, bodySize, quiet, align, false);
            }
            y += bodyH + 16f * d;
            float dx = rtl ? cardX + cardW - padX : cardX + padX;
            for (int i = 0; i < 4; i++) {
                float dw2 = i == step ? 18f * d : 7f * d;
                float x0 = rtl ? dx - dw2 : dx;
                int col = i == step ? themeCacheAccent : blend(themeCacheText, themeCacheBg, 0.72f);
                fillRound(c, x0, y, dw2, dotsH, 3.5f * d, col);
                dx += rtl ? -(dw2 + 5f * d) : (dw2 + 5f * d);
            }
            y += dotsH + 16f * d;
            float gap = 8f * d;
            float totalW = cardW - 2f * padX;
            float skipW = (totalW - gap) * 0.4f;
            float nextW = (totalW - gap) * 0.6f;
            float contentLeft = cardX + padX, contentRight = cardX + cardW - padX;
            float skipX = rtl ? contentRight - skipW : contentLeft;
            float nextX = rtl ? contentLeft : contentLeft + skipW + gap;
            float skipY = y, nextY = y;
            float srh = buttonH - btnDepth;
            float br = 14f * d;
            int skipEdge = lightPanel() ? blend(themeCachePanel, 0xFF000000, 0.22f) : blend(themeCachePanel, 0xFF000000, 0.42f);
            fillRound(c, skipX, skipY + btnDepth, skipW, srh, br, skipEdge);
            fillRound(c, skipX, skipY, skipW, srh, br, surface());
            fillRound(c, nextX, nextY + btnDepth, nextW, srh, br, accentEdge());
            fillRound(c, nextX, nextY, nextW, srh, br, themeCacheAccent);
            float skipSize = 14.5f * d, nextSize = 15f * d;
            drawText(c, T.tutorialSkip(lang), skipX + skipW / 2f, skipY + srh / 2f + skipSize * 0.35f,
                    skipSize, accentBright(), AL_C, true);
            drawText(c, T.tutorialNext(lang, step == 3), nextX + nextW / 2f, nextY + srh / 2f + nextSize * 0.35f,
                    nextSize, onAccent(), AL_C, true);
            hits.clear();
            Hot hs = new Hot();
            hs.kind = 0; hs.action = A_TUTORIAL_SKIP;
            hs.x = skipX - 4f * d; hs.y = skipY - 4f * d; hs.w = skipW + 8f * d; hs.h = srh + 8f * d;
            hits.add(hs);
            Hot hn = new Hot();
            hn.kind = 0; hn.action = A_TUTORIAL_NEXT;
            hn.x = nextX - 4f * d; hn.y = nextY - 4f * d; hn.w = nextW + 8f * d; hn.h = srh + 8f * d;
            hits.add(hn);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            ensureFonts();
            refreshThemeCache();
            W = getWidth();
            H = getHeight();
            if (W <= 0f || H <= 0f) return;
            dp = Math.min(W, H) / 411.43f;
            if (overlay == OV_CRASH) {
                drawCard(canvas,
                        T.tr(Strings.lang, "Recovered from a crash", "تم التعافي من خطأ"),
                        T.tr(Strings.lang,
                                "The last run closed because of an error. A log file was saved in the app folder. If it happens again, send that log to the developer.",
                                "أُغلق التشغيل السابق بسبب خطأ. حُفظ ملف سجل في مجلد التطبيق. إن تكرر الأمر فأرسل ذلك السجل إلى المطوّر."),
                        true);
                return;
            }
            if (overlay == OV_HELP) {
                drawCard(canvas,
                        T.tr(Strings.lang, "PC has no Bluetooth?", "الكمبيوتر لا يوجد به بلوتوث؟"),
                        T.tr(Strings.lang,
                                "Use a USB Bluetooth dongle. Windows has its driver built in, so the PC needs no software or app. Plug the dongle in, tap PAIR A PC, then on Windows open Settings > Bluetooth & devices > Add device and pick Controlatron.",
                                "استعمل دونغل بلوتوث USB. تعريفه موجود داخل ويندوز، فلا يحتاج الكمبيوتر أي برنامج أو تطبيق. أدخل الدونغل، واضغط اقترن بجهاز كمبيوتر، ثم في ويندوز افتح الإعدادات > Bluetooth والأجهزة > إضافة جهاز واختر Controlatron."),
                        false);
                return;
            }
            if (overlay == OV_TUTORIAL) {
                drawTutorial(canvas);
                return;
            }
            if (scr == SCR_NONE) { hits.clear(); return; }
            stepFling();
            if (animDur <= 0f) anim = 1f;
            else anim = Math.min(1f, Math.max(0f, (System.nanoTime() - animStart) / 1e6f / animDur));
            float ease = 1f - (float) Math.pow(1f - anim, 3.0);
            ensureContent();
            if (scr == SCR_MENU) drawMenu(canvas, ease);
            else drawSettings(canvas, ease);
            drawToast(canvas);
            rebuildHits();
            scheduleNextFrame();
        }

        private void scheduleNextFrame() {
            boolean busy = press != null || overlay != OV_NONE || scr == SCR_NONE
                    || Math.abs(fling) >= 1f || anim < 1f || toastMsg != null;
            int st = UpdateBridge.state();
            if (st == UpdateBridge.ST_CHECKING || st == UpdateBridge.ST_DOWNLOADING
                    || st == UpdateBridge.ST_INSTALLING) busy = true;
            if (busy) postInvalidateOnAnimation();
            else postInvalidateDelayed(500);
        }
        /* ---- touch handling (port of Rust Ui::on_touch) ------------------- */
        private void resetDrag() {
            activePtr = -1;
            downHit = null;
            downPid = -1;
            downSarg = null;
            sliderField = -1;
            sliderPid = -1;
            scrollDrag = null;
            fling = 0f;
            press = null;
        }

        private void setScroll(float v) {
            if (scr == SCR_MENU) menuScroll = v;
            else if (scr == SCR_SETTINGS) scroll[Math.min(3, tab)] = v;
        }

        private float getScroll() {
            if (scr == SCR_MENU) return menuScroll;
            if (scr == SCR_SETTINGS) return scroll[Math.min(3, tab)];
            return 0f;
        }

        private void stepFling() {
            if (fling == 0f || scrollDrag != null || sliderField >= 0 || scr == SCR_NONE) return;
            long now = System.nanoTime();
            float dt = Math.min(0.05f, Math.max(0f, (now - flingLast) / 1e9f));
            flingLast = now;
            if (dt <= 0f) return;
            float cur = getScroll();
            float raw = cur + fling * dt;
            float ns = Math.max(0f, Math.min(scrollMaxNow, raw));
            setScroll(ns);
            if (Math.abs(ns - raw) > 0.5f) { fling = 0f; return; }
            fling *= (float) Math.exp(-3.5f * dt);
            if (Math.abs(fling) < 20f) fling = 0f;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            ensureFonts();
            W = getWidth();
            H = getHeight();
            dp = Math.min(W, H) / 411.43f;
            int action = ev.getActionMasked();
            int idx = ev.getActionIndex();
            int pid = ev.getPointerId(idx);
            float x = ev.getX(idx), y = ev.getY(idx);
            if (overlay != OV_NONE) {
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                    if (activePtr == -1) {
                        activePtr = pid;
                        downHit = hitAt(x, y);
                        downPid = pid;
                        downSarg = downHit == null ? null : downHit.sarg;
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                        || action == MotionEvent.ACTION_CANCEL) {
                    if (downHit != null && downPid == pid) {
                        Hot h = downHit;
                        downHit = null; downPid = -1; activePtr = -1;
                        if (action != MotionEvent.ACTION_CANCEL && h.has(x, y)) doAction(h.action, h.arg, h.sarg);
                    } else {
                        activePtr = -1;
                    }
                    invalidate();
                }
                return true;
            }
            if (scr == SCR_NONE) return false;
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                rebuildHits();
                fling = 0f;
                if (activePtr != -1) return true;
                activePtr = pid;
                Hot h = hitAt(x, y);
                if (h != null && h.kind == 1) {
                    sliderField = h.field; sliderPid = pid; sliderX = h.tx; sliderW = h.tw;
                    sliderApplyX(x);
                } else if (h != null) {
                    int hi = hits.indexOf(h);
                    int btn = (hi >= 0 && hi < cHitBtns.length) ? cHitBtns[hi] : -1;
                    if (btn >= 0) beginPress(btn, x, y);
                    downHit = h; downPid = pid; downSarg = h.sarg;
                    if (x >= contentAreaX && x <= contentAreaX + contentAreaW
                            && y >= contentAreaY && y <= contentAreaY + contentAreaH) {
                        Drag d = new Drag();
                        d.pid = pid; d.startY = y; d.startScroll = getScroll();
                        d.lastY = y; d.lastT = System.nanoTime();
                        scrollDrag = d;
                    }
                } else if (x >= contentAreaX && x <= contentAreaX + contentAreaW
                        && y >= contentAreaY && y <= contentAreaY + contentAreaH) {
                    Drag d = new Drag();
                    d.pid = pid; d.startY = y; d.startScroll = getScroll();
                    d.lastY = y; d.lastT = System.nanoTime();
                    scrollDrag = d;
                }
            } else if (action == MotionEvent.ACTION_MOVE) {
                boolean cancelPress = false;
                if (sliderField >= 0 && sliderPid == pid) {
                    sliderApplyX(x);
                } else if (scrollDrag != null && scrollDrag.pid == pid) {
                    Drag d = scrollDrag;
                    long now = System.nanoTime();
                    float dt = (now - d.lastT) / 1e9f;
                    if (dt > 0.0005f) {
                        float inst = (d.lastY - y) / dt;
                        if (Math.abs(inst) < 12000f) d.vel = d.vel * 0.55f + inst * 0.45f;
                        d.lastY = y;
                        d.lastT = now;
                    }
                    float dy = d.startY - y;
                    float slop = 8f * Math.max(1f, dp);
                    if (Math.abs(dy) > slop) { d.moved = true; cancelPress = true; }
                    float ns = Math.max(0f, Math.min(scrollMaxNow, d.startScroll + dy));
                    setScroll(ns);
                }
                if (cancelPress) { downHit = null; downPid = -1; endPress(); }
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP
                    || action == MotionEvent.ACTION_CANCEL) {
                if (scrollDrag != null) {
                    Drag d = scrollDrag;
                    if (d.pid == pid) {
                        scrollDrag = null;
                        activePtr = -1;
                        if (d.moved) {
                            downHit = null; downPid = -1;
                            boolean fresh = (System.nanoTime() - d.lastT) < 90_000_000L;
                            float v = Math.max(-8000f, Math.min(8000f, d.vel));
                            fling = (fresh && Math.abs(v) >= 150f) ? v : 0f;
                            flingLast = System.nanoTime();
                            invalidate();
                            return true;
                        }
                    }
                }
                if (sliderField >= 0) {
                    if (sliderPid == pid) {
                        sliderField = -1; sliderPid = -1; activePtr = -1; downHit = null; downPid = -1;
                        saveConfig();
                        invalidate();
                        return true;
                    }
                }
                if (downHit != null && downPid == pid) {
                    Hot h = downHit;
                    downHit = null; downPid = -1; activePtr = -1;
                    if (action != MotionEvent.ACTION_CANCEL && h.has(x, y)) {
                        endPress();
                        doAction(h.action, h.arg, h.sarg);
                    } else {
                        endPress();
                    }
                } else {
                    activePtr = -1;
                    endPress();
                }
            }
            invalidate();
            return true;
        }

        private void beginPress(int btn, float x, float y) {
            if (btn < 0 || btn >= cbtns.size()) return;
            BtnFace b = cbtns.get(btn);
            float cx = b.x + b.w * 0.5f, cy = b.y + b.h * 0.5f;
            float dx = Math.max(-1f, Math.min(1f, (x - cx) / Math.max(1f, b.w * 0.5f)));
            float dy = Math.max(-1f, Math.min(1f, (y - cy) / Math.max(1f, b.h * 0.5f)));
            Press p = new Press();
            p.btn = btn; p.x = b.x; p.y = b.y; p.w = b.w; p.h = b.h;
            p.start = System.nanoTime(); p.from = 0f; p.to = 1f; p.dur = 90f;
            p.overshoot = false; p.dx = dx; p.dy = dy;
            press = p;
        }

        private void endPress() {
            if (press == null) return;
            Press p = press;
            if (p.to <= 0f) return;
            Press n = new Press();
            n.btn = p.btn; n.x = p.x; n.y = p.y; n.w = p.w; n.h = p.h;
            n.start = System.nanoTime();
            n.from = Math.max(0f, p.value());
            n.to = 0f; n.dur = 150f; n.overshoot = true; n.dx = p.dx; n.dy = p.dy;
            press = n;
        }

        /* ---- sliders ------------------------------------------------------ */
        private int[] sliderSpec(int field) {
            switch (field) {
                case SF_UI: return new int[] { 60, 160, 5 };
                case SF_STICK_SCALE: return new int[] { 60, 160, 5 };
                case SF_BUTTON: return new int[] { 60, 160, 5 };
                case SF_MENU: return new int[] { 60, 160, 5 };
                case SF_RANGE: return new int[] { 60, 150, 5 };
                case SF_FREE: return new int[] { 0, 40, 2 };
                case SF_DEAD: return new int[] { 0, 30, 1 };
                case SF_HAP_PCT: return new int[] { 20, 100, 10 };
                case SF_HAP_MS: return new int[] { 5, 60, 5 };
                case SF_TURBO: return new int[] { 2, 20, 1 };
                case SF_IDLE: return new int[] { 1, 60, 1 };
                default: return new int[] { 0, 100, 1 };
            }
        }

        private int sliderValue(int field) {
            switch (field) {
                case SF_UI: return uiScalePct;
                case SF_STICK_SCALE: return stickScalePct;
                case SF_BUTTON: return buttonPct;
                case SF_MENU: return menuScalePct;
                case SF_RANGE: return stickRangePct;
                case SF_FREE: return stickFreePct;
                case SF_DEAD: return deadzonePct;
                case SF_HAP_PCT: return hapticPct;
                case SF_HAP_MS: return hapticMs;
                case SF_TURBO: return turboHz;
                case SF_IDLE: return idleMinutes;
                default: return 0;
            }
        }

        private void sliderApply(int field, int v) {
            switch (field) {
                case SF_UI: uiScalePct = v; break;
                case SF_STICK_SCALE: stickScalePct = v; break;
                case SF_BUTTON: buttonPct = v; break;
                case SF_MENU: menuScalePct = v; break;
                case SF_RANGE: stickRangePct = v; break;
                case SF_FREE: stickFreePct = v; stickFree = v > 0; break;
                case SF_DEAD: deadzonePct = v; break;
                case SF_HAP_PCT: hapticPct = v; break;
                case SF_HAP_MS: hapticMs = v; break;
                case SF_TURBO: turboHz = v; break;
                case SF_IDLE: idleMinutes = v; break;
                default: break;
            }
        }

        private void sliderApplyX(float x) {
            if (sliderField < 0 || sliderW <= 0f) return;
            int[] spec = sliderSpec(sliderField);
            int min = spec[0], max = spec[1], step = spec[2];
            float ratio = Math.max(0f, Math.min(1f, (x - sliderX) / sliderW));
            if (isRtlLang()) ratio = 1f - ratio;
            float raw = min + ratio * (max - min);
            int snapped = min + Math.round((raw - min) / step) * step;
            snapped = Math.max(min, Math.min(max, snapped));
            if (sliderValue(sliderField) != snapped) {
                sliderApply(sliderField, snapped);
                cfgChanged();
            }
        }

        /* ---- config helpers ----------------------------------------------- */
        private void cfgChanged() {
            saveConfig();
            refreshThemeCache();
            refreshCurveLut();
            if (view != null) {
                view.recompute();
                view.markStaticDirty();
                view.invalidate();
            }
            dirty = true;
            invalidate();
        }

        private void applyRustPreset(int idx) {
            int dead, cv, range, freePct, rate; boolean floating;
            switch (idx) {
                case 1: dead = 5; cv = 1; range = 100; freePct = 18; floating = true; rate = 2; break;
                case 2: dead = 3; cv = 0; range = 120; freePct = 30; floating = false; rate = 2; break;
                case 3: dead = 12; cv = 2; range = 90; freePct = 25; floating = true; rate = 1; break;
                case 4: dead = 6; cv = 1; range = 95; freePct = 20; floating = false; rate = 2; break;
                case 5: dead = 10; cv = 0; range = 110; freePct = 26; floating = true; rate = 1; break;
                case 6: dead = 4; cv = 2; range = 105; freePct = 24; floating = true; rate = 2; break;
                case 7: dead = 7; cv = 1; range = 100; freePct = 20; floating = false; rate = 2; break;
                default: dead = 8; cv = 2; range = 100; freePct = 22; floating = true; rate = 2; break;
            }
            deadzonePct = dead;
            curve = cv;
            stickRangePct = range;
            stickFreePct = freePct;
            stickFree = true;
            floatingStick = floating;
            invertX = false;
            invertY = false;
            swapFace = false;
            swapSticks = false;
            swapTriggers = false;
            reportRateIndex = rate;
            cfgChanged();
        }

        /* ---- connection helpers ------------------------------------------- */
        private int connState() {
            if (host != null) return 4;
            if (Build.VERSION.SDK_INT >= 31 && !bluetoothPermissionsGranted()) return 7;
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null) return 8;
            try {
                if (!a.isEnabled()) return 6;
            } catch (Throwable ignored) { }
            String s = status == null ? "" : status.toLowerCase(java.util.Locale.US);
            if (s.contains("error") || s.contains("failed")) return 8;
            if (s.contains("reconnect") || s.contains("link lost") || s.contains("disconnected")) return 5;
            if (registered || s.contains("ready")) return 3;
            return 2;
        }

        private String connectedHostName() {
            if (host == null) return "";
            try {
                String n = safeName(host);
                return n == null ? "" : n;
            } catch (Throwable ignored) {
                return "";
            }
        }

        private ArrayList<String[]> bondedList() {
            ArrayList<String[]> out = new ArrayList<>();
            try {
                BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
                if (a == null) return out;
                if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(
                        android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return out;
                java.util.Set<BluetoothDevice> bonded = a.getBondedDevices();
                if (bonded == null) return out;
                for (BluetoothDevice d : bonded) {
                    if (d == null) continue;
                    String addr = d.getAddress();
                    String nm = "";
                    try { nm = d.getName(); } catch (Throwable ignored) { }
                    if (nm == null) nm = "";
                    out.add(new String[] { addr, nm });
                }
            } catch (Throwable ignored) { }
            return out;
        }

        private void connectBonded(String addr) {
            if (addr == null) return;
            try {
                BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
                if (a != null) {
                    for (BluetoothDevice d : a.getBondedDevices()) {
                        if (d != null && addr.equals(d.getAddress())) {
                            hostBonded(d);
                            break;
                        }
                    }
                }
            } catch (Throwable ignored) { }
            closeAll();
        }

        /* ---- profile slots (5 rows, mapped onto the Java profile list) ---- */
        private String profileLabel(int i) {
            JSONArray a = readProfiles();
            if (i < a.length()) {
                JSONObject o = a.optJSONObject(i);
                if (o != null) {
                    String n = o.optString("name", "");
                    if (n.length() > 0) return n;
                }
            }
            return T.tr(Strings.lang, "Slot", "خانة") + " " + (i + 1);
        }

        private void ensureSlots(JSONArray a, int idx) {
            while (a.length() <= idx && a.length() < 5) {
                String pad = uniqueProfileName(a, T.tr(Strings.lang, "Slot", "خانة") + " " + (a.length() + 1), -1);
                a.put(snapshotProfile(pad));
            }
        }

        private void saveSlot(int i) {
            int idx = Math.max(0, Math.min(4, i));
            JSONArray a = readProfiles();
            ensureSlots(a, idx);
            JSONObject old = a.optJSONObject(idx);
            String name = old == null ? "" : old.optString("name", "");
            if (name.length() == 0) name = T.tr(Strings.lang, "Slot", "خانة") + " " + (idx + 1);
            try { a.put(idx, snapshotProfile(name)); } catch (Throwable ignored) { }
            writeProfiles(a);
            activeProfile = name;
            selectedProfile = idx;
            saveConfig();
            dirty = true;
            toastMsg = T.toastSaved(Strings.lang, idx + 1);
            toastAt = System.currentTimeMillis();
        }

        private void loadSlot(int i) {
            int idx = Math.max(0, Math.min(4, i));
            JSONArray a = readProfiles();
            if (idx < a.length()) {
                loadProfileAt(idx);
                toastMsg = T.toastLoaded(Strings.lang, idx + 1);
            } else {
                toastMsg = T.toastEmpty(Strings.lang);
            }
            toastAt = System.currentTimeMillis();
            dirty = true;
        }

        private void deleteSlot(int i) {
            int idx = Math.max(0, Math.min(4, i));
            JSONArray a = readProfiles();
            if (idx < a.length()) {
                a.remove(idx);
                writeProfiles(a);
                if (selectedProfile >= a.length()) selectedProfile = Math.max(0, a.length() - 1);
                saveConfig();
            }
            dirty = true;
        }

        private void renameSlot(final int i) {
            final int idx = Math.max(0, Math.min(4, i));
            final JSONArray a = readProfiles();
            final EditText e = new EditText(MainActivity.this);
            e.setSingleLine(true);
            String cur = "";
            if (idx < a.length()) {
                JSONObject o = a.optJSONObject(idx);
                if (o != null) cur = o.optString("name", "");
            }
            e.setText(cur);
            new AlertDialog.Builder(MainActivity.this)
                    .setTitle(T.tr(Strings.lang, "Rename", "إعادة التسمية"))
                    .setView(e)
                    .setPositiveButton(T.tr(Strings.lang, "OK", "موافق"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            String name = e.getText().toString().trim();
                            if (name.length() == 0) return;
                            ensureSlots(a, idx);
                            JSONObject o = a.optJSONObject(idx);
                            if (o == null) o = snapshotProfile(name);
                            try { o.put("name", name); } catch (Throwable ignored) { }
                            try { a.put(idx, o); } catch (Throwable ignored) { }
                            writeProfiles(a);
                            if (idx == selectedProfile) activeProfile = name;
                            saveConfig();
                            dirty = true;
                            invalidate();
                        }
                    })
                    .setNegativeButton(T.tr(Strings.lang, "Cancel", "إلغاء"), null)
                    .show();
        }

        /* ---- open / close ------------------------------------------------- */
        private void showPanelOverlay() {
            if (MainActivity.this.overlay != null) {
                MainActivity.this.overlay.setVisibility(View.VISIBLE);
                MainActivity.this.overlay.setAlpha(1f);
            }
            invalidate();
        }

        private void hideIfEmpty() {
            if (scr == SCR_NONE && overlay == OV_NONE) {
                screen = SCREEN_PAD;
                if (MainActivity.this.overlay != null) {
                    MainActivity.this.overlay.setVisibility(View.GONE);
                }
            }
            invalidate();
        }

        void openMenu() {
            scr = SCR_MENU;
            overlay = OV_NONE;
            anim = 0f; animDur = 90f; animStart = System.nanoTime();
            resetDrag();
            dirty = true;
            screen = SCREEN_MENU;
            settingsPage = tab;
            showPanelOverlay();
        }

        private void goMenu() {
            scr = SCR_MENU;
            overlay = OV_NONE;
            anim = 1f; animDur = 0f;
            resetDrag();
            dirty = true;
            screen = SCREEN_MENU;
            settingsPage = tab;
            showPanelOverlay();
        }

        void openSettings(int t) {
            tab = Math.max(0, Math.min(3, t));
            scr = SCR_SETTINGS;
            overlay = OV_NONE;
            anim = 0f; animDur = 90f; animStart = System.nanoTime();
            resetDrag();
            dirty = true;
            screen = SCREEN_SETTINGS;
            settingsPage = tab;
            showPanelOverlay();
        }

        void closeAll() {
            saveConfig();
            scr = SCR_NONE;
            overlay = OV_NONE;
            anim = 0f; animDur = 0f;
            resetDrag();
            dirty = true;
            screen = SCREEN_PAD;
            if (MainActivity.this.overlay != null) {
                MainActivity.this.overlay.setVisibility(View.GONE);
            }
            invalidate();
        }

        void showCrashCard() {
            overlay = OV_CRASH;
            resetDrag();
            dirty = true;
            showPanelOverlay();
        }

        void openTutorial() {
            tutorialStep = 0;
            overlay = OV_TUTORIAL;
            resetDrag();
            dirty = true;
            showPanelOverlay();
        }

        boolean handleBack() {
            if (overlay == OV_CRASH || overlay == OV_HELP) {
                overlay = OV_NONE;
                resetDrag();
                dirty = true;
                hideIfEmpty();
                return true;
            }
            if (overlay == OV_TUTORIAL) {
                overlay = OV_NONE;
                prefs.edit().putBoolean("seen_intro", true).apply();
                resetDrag();
                dirty = true;
                hideIfEmpty();
                return true;
            }
            if (scr == SCR_SETTINGS) { goMenu(); return true; }
            if (scr == SCR_MENU) { closeAll(); return true; }
            return false;
        }

        /* ---- actions (port of Rust apply_action + Java wiring) ------------ */
        private void doAction(int a, int arg, String sarg) {
            switch (a) {
                case A_CLOSE_MENU: closeAll(); return;
                case A_GO_MENU: goMenu(); return;
                case A_OPEN_SETTINGS: openSettings(arg); return;
                case A_SET_TAB:
                    if (tab != Math.max(0, Math.min(3, arg))) {
                        tab = Math.max(0, Math.min(3, arg));
                        resetDrag();
                        dirty = true;
                    }
                    break;
                case A_THEME: themeIndex = Math.max(0, Math.min(7, arg)); cfgChanged(); break;
                case A_BUTTON_STYLE:
                    buttonStyle = Math.max(0, Math.min(2, arg));
                    cfgChanged();
                    if (identityFollowsPreset) republishIdentity();
                    break;
                case A_TOGGLE_3D: buttons3d = !buttons3d; cfgChanged(); break;
                case A_STICK_STYLE: stickStyleOverride = Math.max(-1, Math.min(2, arg)); cfgChanged(); break;
                case A_LANGUAGE:
                    if (arg >= 0 && arg < Strings.CODES.length && arg != Strings.lang) {
                        setLanguage(Strings.CODES[arg]);
                        return;
                    }
                    break;
                case A_PRESET: applyRustPreset(arg); break;
                case A_SAVE_PROFILE: saveSlot(arg); break;
                case A_LOAD_PROFILE: loadSlot(arg); break;
                case A_RENAME_PROFILE: renameSlot(arg); break;
                case A_DELETE_PROFILE: deleteSlot(arg); break;
                case A_CONNECT_BT: connectBonded(sarg); return;
                case A_SHARE_CRASH:
                    overlay = OV_NONE;
                    shareLastCrash();
                    resetDrag();
                    dirty = true;
                    hideIfEmpty();
                    return;
                case A_SHARE_DIAG: shareDiagnostics(); break;
                case A_TOGGLE_TURBO: turboMask ^= 1 << Math.max(0, Math.min(3, arg)); cfgChanged(); break;
                case A_TOGGLE_IDLE_SNOOZE:
                    idleSnooze = !idleSnooze;
                    if (!idleSnooze) wakeFromSnooze();
                    else lastActivityMs = SystemClock.uptimeMillis();
                    cfgChanged();
                    break;
                case A_SHOW_TUTORIAL:
                    prefs.edit().putBoolean("seen_intro", false).apply();
                    openTutorial();
                    return;
                case A_RESET_STATS: resetCounters(); dirty = true; break;
                case A_TEST_HAPTIC: tick(0.9f); break;
                case A_TOGGLE_FLOATING: floatingStick = !floatingStick; cfgChanged(); break;
                case A_TOGGLE_INVERT_X: invertX = !invertX; cfgChanged(); break;
                case A_TOGGLE_INVERT_Y: invertY = !invertY; cfgChanged(); break;
                case A_RESET_ALL:
                    resetEverything();
                    dirty = true;
                    openSettings(3);
                    return;
                case A_PAIRING: startPairingMode(); break;
                case A_GRANT_PERMISSION: permissionsDenied = false; requestPermissionsIfNeeded(); break;
                case A_OPEN_HELP:
                    overlay = OV_HELP;
                    resetDrag();
                    dirty = true;
                    showPanelOverlay();
                    return;
                case A_CLOSE_HELP:
                    overlay = OV_NONE;
                    resetDrag();
                    dirty = true;
                    hideIfEmpty();
                    return;
                case A_UPDATE_NOW: UpdateBridge.install(); break;
                case A_CURVE: curve = Math.max(0, Math.min(3, arg)); cfgChanged(); break;
                case A_REPORT_RATE: reportRateIndex = Math.max(0, Math.min(2, arg)); cfgChanged(); break;
                case A_TOGGLE_HAPTICS: hapticsOn = !hapticsOn; cfgChanged(); break;
                case A_TOGGLE_SWAP_FACE: swapFace = !swapFace; cfgChanged(); break;
                case A_TOGGLE_SWAP_STICKS: swapSticks = !swapSticks; cfgChanged(); break;
                case A_TOGGLE_SWAP_TRIGGERS: swapTriggers = !swapTriggers; cfgChanged(); break;
                case A_TOGGLE_KEEP_ON:
                    keepScreenOn = !keepScreenOn;
                    applyKeepScreenOn();
                    cfgChanged();
                    break;
                case A_TOGGLE_MENU_LEFT: menuLeft = !menuLeft; cfgChanged(); break;
                case A_TOGGLE_SPLASH:
                    showSplash = !showSplash;
                    prefs.edit().putBoolean("splash", showSplash).apply();
                    dirty = true;
                    break;
                case A_OPEN_LAYOUT: enterLayoutEdit(); return;
                case A_TUTORIAL_NEXT:
                    if (tutorialStep + 1 >= 4) {
                        overlay = OV_NONE;
                        prefs.edit().putBoolean("seen_intro", true).apply();
                        resetDrag();
                        dirty = true;
                        hideIfEmpty();
                    } else {
                        tutorialStep++;
                        dirty = true;
                    }
                    return;
                case A_TUTORIAL_SKIP:
                    overlay = OV_NONE;
                    prefs.edit().putBoolean("seen_intro", true).apply();
                    resetDrag();
                    dirty = true;
                    hideIfEmpty();
                    return;
                default: break;
            }
            dirty = true;
            invalidate();
        }

        /* ---- snooze overlay pill (same look as Rust draw_snooze) ---------- */
        private class SnoozeView extends View {
            SnoozeView(Context c) { super(c); setClickable(true); }
            @Override protected void onDraw(Canvas canvas) {
                ensureFonts();
                refreshThemeCache();
                float w = getWidth(), h = getHeight();
                float d = Math.min(w, h) / 411.43f;
                boolean rtl = isRtlLang();
                Paint p = new Paint();
                p.setColor(0x6E000000);
                canvas.drawRect(0f, 0f, w, h, p);
                String msg = T.tr(Strings.lang, "Snooze - tap to wake", "الوضع الخفيف - اضغط للإيقاظ");
                float size = 15f * d;
                float tw = txtW(msg, size, true);
                float iconW = 22f * d, gap = 10f * d, padX = 18f * d;
                float bw = Math.min(tw + iconW + gap + padX * 2f, w - 32f * d);
                float bh = 46f * d;
                float bx = (w - bw) / 2f;
                float by = h - bh - 30f * d;
                fillRound(canvas, bx, by, bw, bh, bh / 2f, blend(themeCachePanel, themeCacheAccent, 0.20f));
                strokeRound(canvas, bx, by, bw, bh, bh / 2f,
                        blend(themeCacheAccent, 0xFFFFFFFF, 0.35f), 1.5f * d);
                float icx = rtl ? bx + bw - padX - iconW / 2f : bx + padX + iconW / 2f;
                drawIcon(canvas, IC_MOON, icx, by + bh / 2f, iconW, accentBright(), 2f * d);
                float tx = rtl ? bx + bw - padX - iconW - gap : bx + padX + iconW + gap;
                drawText(canvas, msg, tx, by + bh / 2f + size * 0.35f, size, themeCacheText,
                        rtl ? AL_R : AL_L, true);
            }
        }
    }

}
