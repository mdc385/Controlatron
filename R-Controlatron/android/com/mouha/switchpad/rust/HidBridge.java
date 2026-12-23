package com.mouha.switchpad.rust;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothHidDevice;
import android.bluetooth.BluetoothHidDeviceAppSdpSettings;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.locks.LockSupport;

/**
 * Bluetooth HID glue for the Rust app.
 *
 * The Rust side encodes the 7-byte report (same frozen layout as Java v8.1)
 * and calls send(). This class owns the Android framework objects:
 * BluetoothHidDevice registration, pairing/auto-connect, the rate-limited
 * sender thread, rumble output and connection state.
 */
public final class HidBridge {

    /* These numbers must match src/hid.rs. */
    private static final int STATE_STARTING = 0;
    private static final int STATE_OPENING = 1;
    private static final int STATE_REGISTERING = 2;
    private static final int STATE_READY = 3;
    private static final int STATE_CONNECTED = 4;
    private static final int STATE_DISCONNECTED = 5;
    private static final int STATE_BT_OFF = 6;
    private static final int STATE_PERMISSION = 7;
    private static final int STATE_NO_ADAPTER = 8;
    private static final int STATE_ERROR = 9;

    private static final int REPORT_ID = 1;
    private static final int REPORT_ID_MOUSE = 2;
    private static final int OUTPUT_REPORT_ID = 2;
    private static final int FEATURE_REPORT_ID = 3;
    private static final String FEATURE_MAGIC = "CTRLTRONv1RUMBLE";
    private static final int QCAP = 24;

    /* Report ID 1 and its 7-byte layout are frozen, same as Java v8.1. */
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
        /* Output report 2: rumble (left, right). */
        0x06, 0x00, (byte) 0xFF,
        0x09, 0x01,
        (byte) 0x85, OUTPUT_REPORT_ID,
        0x15, 0x00,
        0x26, (byte) 0xFF, 0x00,
        0x75, 0x08,
        (byte) 0x95, 0x02,
        (byte) 0x91, 0x02,
        /* Feature report 3: 16-byte identity / capability. */
        0x09, 0x02,
        (byte) 0x85, FEATURE_REPORT_ID,
        0x15, 0x00,
        0x26, (byte) 0xFF, 0x00,
        0x75, 0x08,
        (byte) 0x95, 0x10,
        (byte) 0xB1, 0x02,
        (byte) 0xC0,
        /* Mouse collection, input report 2: buttons, X, Y, wheel.
           Both collections live in one descriptor, so the PC never has to
           read a different HID descriptor when the app switches between
           gamepad and mouse. That stops Windows from keeping the mouse
           driver on a gamepad link (cursor moving by itself). */
        0x05, 0x01, 0x09, 0x02, (byte) 0xA1, 0x01,
        (byte) 0x85, REPORT_ID_MOUSE,
        0x09, 0x01, (byte) 0xA1, 0x00,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01,
        0x75, 0x01, (byte) 0x95, 0x03, (byte) 0x81, 0x02,
        0x75, 0x05, (byte) 0x95, 0x01, (byte) 0x81, 0x03,
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x15, (byte) 0x81, 0x25, 0x7F,
        0x75, 0x08, (byte) 0x95, 0x02, (byte) 0x81, 0x06,
        0x09, 0x38, 0x15, (byte) 0x81, 0x25, 0x7F,
        0x75, 0x08, (byte) 0x95, 0x01, (byte) 0x81, 0x06,
        (byte) 0xC0,
        (byte) 0xC0
    };


    private static Activity activity;
    private static Handler handler;
    private static SharedPreferences prefs;

    private static volatile BluetoothHidDevice hid;
    private static volatile BluetoothDevice host;
    private static volatile boolean registered;
    private static volatile boolean initStarted;
    private static volatile boolean autoConnectEnabled = true;
    private static volatile boolean destroyed;
    private static volatile int state = STATE_STARTING;
    private static volatile String hostName = "";
    private static volatile String padName = "Controlatron";
    private static volatile int buttonStyle = 0;
    /* 0 = gamepad, 1 = mouse. Changing it re-registers the HID device. */
    private static volatile int hidMode = 0;
    private static volatile int rateMs = 8;
    private static volatile int reportsSent = 0;
    private static volatile int reportsFailed = 0;
    private static volatile int reconnects = 0;
    private static volatile long latencyNs = 0;
    private static volatile long lastSendNs = 0;
    private static volatile long lastRumbleMs = 0;
    private static volatile boolean skipSavedHost = false;
    /* Device the user tapped in the paired-PC list; used after registration. */
    private static volatile String pendingAddr = "";
    /* Result of the rename dialog: null = none, "cancel" = cancelled. */
    private static volatile String promptResult = null;
    private static int connectFails = 0;
    private static boolean enableAsked = false;
    private static boolean permissionRequestInFlight = false;
    private static int permissionAttempts = 0;
    private static boolean discoverableAsked = false;
    private static boolean receiverRegistered = false;

    /* Sender state. */
    private static final byte[] out7 = new byte[7];
    private static final byte[] out4 = new byte[4];
    private static final Object sendLock = new Object();
    private static final int MAX_REPORT = 8;
    private static final byte[] pending = new byte[MAX_REPORT];
    private static final byte[] sending = new byte[MAX_REPORT];
    private static final byte[] lastSent = new byte[MAX_REPORT];
    private static final byte[][] eventQ = new byte[QCAP][MAX_REPORT];
    private static final int[] eventLen = new int[QCAP];
    private static int pendingLen = 0;
    private static int qHead = 0, qCount = 0;
    private static boolean pendingReady = false;
    private static boolean pendingUrgent = false;
    private static volatile BluetoothHidDevice sendHid;
    private static volatile BluetoothDevice sendHost;
    private static volatile boolean senderRunning = false;
    private static Thread senderThread;

    private static Runnable startRunnable;
    private static Runnable permissionRetryRunnable;
    private static Runnable reRegisterRunnable;
    private static Runnable reconnectRunnable;
    private static Runnable registerWatchdog;
    private static Runnable connectWatchdog;
    private static Runnable bondCheckRunnable;

    private HidBridge() { }

    /* ---- called from Rust (native thread) -------------------------------- */

    public static void init(Activity a) {
        if (activity != null) return;
        activity = a;
        handler = new Handler(Looper.getMainLooper());
        prefs = a.getSharedPreferences("controlatron_rust_hid", Context.MODE_PRIVATE);
        startRunnable = new Runnable() {
            @Override public void run() { startOnMain(); }
        };
        permissionRetryRunnable = new Runnable() {
            @Override public void run() {
                permissionRequestInFlight = false;
                startOnMain();
            }
        };
        reRegisterRunnable = new Runnable() {
            @Override public void run() {
                if (destroyed || registered) return;
                try { if (hid != null) hid.unregisterApp(); } catch (Throwable ignored) { }
                hid = null;
                host = null;
                sendHid = null;
                sendHost = null;
                registered = false;
                initStarted = false;
                if (state != STATE_BT_OFF && state != STATE_PERMISSION
                        && state != STATE_NO_ADAPTER) {
                    state = STATE_REGISTERING;
                }
                handler.postDelayed(startRunnable, 300);
            }
        };
        reconnectRunnable = new Runnable() {
            @Override public void run() {
                if (destroyed || host != null) return;
                if (registered) {
                    if (!autoConnect()) handler.postDelayed(this, 1000);
                } else {
                    scheduleReRegister();
                }
            }
        };
        bondCheckRunnable = new Runnable() {
            @Override public void run() {
                if (destroyed || host != null || !registered) return;
                autoConnect();
            }
        };
        installCrashLogger(a);
        log("init");
    }

    /** Writes an uncaught Java exception to files/crash_java.txt so the Rust
        side can tell the user on the next start that the app recovered. */
    private static void installCrashLogger(final Activity a) {
        try {
            final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override public void uncaughtException(Thread th, Throwable ex) {
                    try {
                        java.io.File f = new java.io.File(a.getFilesDir(), "crash_java.txt");
                        java.io.PrintWriter pw = new java.io.PrintWriter(f);
                        try {
                            pw.println("Thread: " + th.getName());
                            ex.printStackTrace(pw);
                        } finally {
                            pw.close();
                        }
                    } catch (Throwable ignored) { }
                    if (prev != null) prev.uncaughtException(th, ex);
                }
            });
        } catch (Throwable ignored) { }
    }

    public static void start() {
        Handler h = handler;
        if (h == null) return;
        h.post(startRunnable);
    }

    /** Called when the app comes back to the front: retry at once if the
        link is not registered yet (for example after granting a permission
        or turning Bluetooth on in system settings). */
    public static void refresh() {
        Handler h = handler;
        if (h == null || destroyed) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (destroyed) return;
                if (!registered) {
                    if (state == STATE_BT_OFF || state == STATE_PERMISSION
                            || state == STATE_NO_ADAPTER || hid == null) {
                        initStarted = false;
                        startOnMain();
                    }
                } else if (host == null) {
                    connectFails = 0;
                    autoConnect();
                }
            }
        });
    }

    /** Called from the menu button: ask for Nearby devices again, or open
        the app settings page when Android blocked the dialog. */
    public static void requestPermission() {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (activity == null || destroyed) return;
                if (hasPermissions()) {
                    permissionRequestInFlight = false;
                    permissionAttempts = 0;
                    initStarted = false;
                    startOnMain();
                    return;
                }
                boolean deniedBefore = false;
                try { deniedBefore = prefs != null && prefs.getBoolean("perm_denied", false); }
                catch (Throwable ignored) { }
                boolean canAsk = true;
                try {
                    canAsk = activity.shouldShowRequestPermissionRationale(
                            Manifest.permission.BLUETOOTH_CONNECT)
                            || activity.shouldShowRequestPermissionRationale(
                            Manifest.permission.BLUETOOTH_ADVERTISE);
                } catch (Throwable ignored) { }
                if (deniedBefore && !canAsk) {
                    openAppSettings();
                    return;
                }
                permissionAttempts = 0;
                permissionRequestInFlight = false;
                handler.removeCallbacks(permissionRetryRunnable);
                ensurePermissions();
                try { if (prefs != null) prefs.edit().putBoolean("perm_denied", true).apply(); }
                catch (Throwable ignored) { }
            }
        });
    }

    private static void openAppSettings() {
        try {
            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + activity.getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Throwable ignored) { }
    }

    /** Pairing mode: become discoverable and try known hosts again. */
    public static void pairing() {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                autoConnectEnabled = true;
                skipSavedHost = false;
                connectFails = 0;
                permissionAttempts = 0;
                permissionRequestInFlight = false;
                handler.removeCallbacks(permissionRetryRunnable);
                registerReceiverOnce();
                if (!ensurePermissions()) return;
                makeDiscoverableSilently();
                if (registered) autoConnect();
                else startOnMain();
            }
        });
    }

    /** Queue one input report (7 bytes gamepad or 4 bytes mouse). urgent
        bypasses the report rate limit. */
    public static void send(byte[] data, boolean urgent) {
        if (data == null) return;
        int len = Math.min(MAX_REPORT, data.length);
        if (len < 1) return;
        synchronized (sendLock) {
            if (len == 4) {
                /* Mouse report: keep only the newest one. Motion deltas and
                   wheel steps of a waiting report are added together, so
                   the PC never gets a queue of old mouse moves (lag). */
                if (pendingReady && pendingLen == 4) {
                    if (pending[0] == data[0]) {
                        int dx = (byte) pending[1] + (byte) data[1];
                        int dy = (byte) pending[2] + (byte) data[2];
                        int wh = (byte) pending[3] + (byte) data[3];
                        pending[1] = (byte) Math.max(-127, Math.min(127, dx));
                        pending[2] = (byte) Math.max(-127, Math.min(127, dy));
                        pending[3] = (byte) Math.max(-127, Math.min(127, wh));
                    } else {
                        /* Button change: keep the older state first so a
                           click (down then up) is never merged away. */
                        if (qCount == QCAP) {
                            qHead = (qHead + 1) % QCAP;
                        } else {
                            qCount++;
                        }
                        int qi = (qHead + qCount - 1) % QCAP;
                        System.arraycopy(pending, 0, eventQ[qi], 0, 4);
                        eventLen[qi] = 4;
                        System.arraycopy(data, 0, pending, 0, 4);
                    }
                } else {
                    System.arraycopy(data, 0, pending, 0, 4);
                    pendingLen = 4;
                    pendingReady = true;
                }
                pendingUrgent = true;
            } else if (urgent) {
                if (qCount == QCAP) {
                    qHead = (qHead + 1) % QCAP;
                } else {
                    qCount++;
                }
                int idx = (qHead + qCount - 1) % QCAP;
                System.arraycopy(data, 0, eventQ[idx], 0, len);
                eventLen[idx] = len;
            } else {
                System.arraycopy(data, 0, pending, 0, len);
                pendingLen = len;
                pendingReady = true;
                pendingUrgent = false;
            }
            sendLock.notifyAll();
        }
    }

    /** 0 = gamepad, 1 = mouse. The descriptor has both collections, so the
        PC keeps the same HID device. The link is disconnected and connected
        again: the PC leaves the controller session and starts a mouse one
        (or the reverse) with no descriptor change. */
    public static void setMode(int mode) {
        final int m = mode == 1 ? 1 : 0;
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (destroyed || m == hidMode) return;
                hidMode = m;
                synchronized (sendLock) {
                    qHead = 0;
                    qCount = 0;
                    pendingReady = false;
                    pendingLen = 0;
                    pendingUrgent = false;
                }
                lastSendNs = 0;
                autoConnectEnabled = true;
                skipSavedHost = false;
                connectFails = 0;
                BluetoothHidDevice hd = hid;
                BluetoothDevice cur = host;
                if (cur != null && hd != null) {
                    try {
                        if (prefs != null) prefs.edit().putString("host", cur.getAddress()).apply();
                    } catch (Throwable ignored) { }
                    try { hd.disconnect(cur); } catch (Throwable ignored) { }
                    /* The DISCONNECTED callback reconnects to the saved PC. */
                } else if (registered && host == null) {
                    autoConnect();
                }
            }
        });
    }

    public static void setStyle(int style) {
        final int st = Math.max(0, Math.min(2, style));
        if (st == buttonStyle) return;
        buttonStyle = st;
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (destroyed || hidMode != 0 || !registered) return;
                BluetoothHidDevice hd = hid;
                host = null;
                hostName = "";
                sendHid = null;
                sendHost = null;
                registered = false;
                initStarted = false;
                if (hd != null) {
                    try { hd.unregisterApp(); } catch (Throwable ignored) { }
                }
                if (state != STATE_BT_OFF && state != STATE_PERMISSION
                        && state != STATE_NO_ADAPTER) {
                    state = STATE_REGISTERING;
                }
                scheduleReRegister();
            }
        });
    }

    /** Bonded Bluetooth devices as "address\tname" lines. */
    public static String bondedDevices() {
        try {
            if (activity == null || !hasPermissions()) return "";
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null) return "";
            Set<BluetoothDevice> set = a.getBondedDevices();
            if (set == null) return "";
            StringBuilder sb = new StringBuilder();
            for (BluetoothDevice d : set) {
                String ad;
                try { ad = d.getAddress(); } catch (Throwable t) { continue; }
                if (ad == null || ad.length() == 0) continue;
                sb.append(ad).append('\t').append(safeName(d)).append('\n');
            }
            return sb.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Connects to one bonded device chosen in the in-app list. */
    public static void connectAddress(final String addr) {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (destroyed || addr == null || addr.length() == 0) return;
                if (!addr.matches("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")) return;
                if (!registered || hid == null) {
                    pendingAddr = addr;
                    initStarted = false;
                    startOnMain();
                    return;
                }
                try {
                    BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
                    if (a == null) return;
                    BluetoothDevice d = a.getRemoteDevice(addr);
                    try {
                        if (d.getBondState() != BluetoothDevice.BOND_BONDED) {
                            log("connect refused: device is not paired");
                            return;
                        }
                    } catch (Throwable ignored) { return; }
                    if (host != null && !host.equals(d)) {
                        try { hid.disconnect(host); } catch (Throwable ignored) { }
                    }
                    connectFails = 0;
                    skipSavedHost = false;
                    pendingAddr = "";
                    if (hid.connect(d)) armConnectWatchdog();
                } catch (Throwable ignored) { }
            }
        });
    }

    /** Opens Android's share sheet with the saved crash logs. */
    public static void shareCrashLog() {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                try {
                    if (activity == null) return;
                    StringBuilder sb = new StringBuilder();
                    java.io.File dir = activity.getFilesDir();
                    for (String n : new String[] { "last_crash.txt", "crash_java.txt" }) {
                        java.io.File f = new java.io.File(dir, n);
                        if (!f.exists()) continue;
                        StringBuilder one = new StringBuilder();
                        java.io.BufferedReader br = new java.io.BufferedReader(
                                new java.io.InputStreamReader(new java.io.FileInputStream(f), "UTF-8"));
                        try {
                            String line;
                            while ((line = br.readLine()) != null) one.append(line).append('\n');
                        } finally { try { br.close(); } catch (Throwable ignored) { } }
                        sb.append("== ").append(n).append(" ==\n").append(one).append('\n');
                    }
                    if (sb.length() == 0) sb.append("No crash log");
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_SUBJECT, "Controlatron crash log");
                    i.putExtra(Intent.EXTRA_TEXT, sb.toString());
                    Intent c = Intent.createChooser(i, "Share log");
                    c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(c);
                } catch (Throwable ignored) { }
            }
        });
    }

    /** Opens Android's share sheet with a plain text report (diagnostics). */
    public static void shareText(final String subject, final String text) {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                try {
                    if (activity == null) return;
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_SUBJECT, subject == null ? "" : subject);
                    i.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
                    Intent c = Intent.createChooser(i, "Share report");
                    c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(c);
                } catch (Throwable ignored) { }
            }
        });
    }

    /** Opens a small text dialog (used to rename a saved profile). */
    public static void promptText(final String title, final String initial) {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (activity == null || destroyed) return;
                try {
                    final android.widget.EditText edit = new android.widget.EditText(activity);
                    edit.setText(initial == null ? "" : initial);
                    edit.setSelection(edit.getText().length());
                    edit.setSingleLine(true);
                    int pad = (int) (16 * activity.getResources().getDisplayMetrics().density);
                    android.widget.FrameLayout box = new android.widget.FrameLayout(activity);
                    box.setPadding(pad, pad / 2, pad, 0);
                    box.addView(edit);
                    new android.app.AlertDialog.Builder(activity)
                        .setTitle(title)
                        .setView(box)
                        .setPositiveButton("OK", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                promptResult = edit.getText().toString();
                            }
                        })
                        .setNegativeButton("Cancel", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d, int w) {
                                promptResult = "cancel";
                            }
                        })
                        .setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
                            @Override public void onCancel(android.content.DialogInterface d) {
                                promptResult = "cancel";
                            }
                        })
                        .show();
                } catch (Throwable ignored) {
                    promptResult = "cancel";
                }
            }
        });
    }

    /** Result of the rename dialog since the last call, or null. */
    public static String takePrompt() {
        String r = promptResult;
        promptResult = null;
        return r;
    }

    /** Report interval in milliseconds: 8 = 125 Hz, 4 = 250 Hz, 2 = 500 Hz. */
    public static void setRate(int ms) {
        rateMs = Math.max(1, Math.min(16, ms));
    }

    /** Short haptic tick for a pad button press (same feel as Java buzz()). */
    public static void haptic(int ms, int amp) {
        vibrate(ms, amp);
    }

    /** Robust vibration: uses the touch usage channel so silent mode and
        "do not disturb" do not block it, ignores amplitude on motors that
        have no amplitude control, and falls back to a view haptic tick when
        the vibrator call fails. */
    private static void vibrate(int ms, int amp) {
        if (activity == null) return;
        int dur = Math.max(8, Math.min(80, ms));
        int a = Math.max(1, Math.min(255, amp));
        boolean done = false;
        try {
            Vibrator v = null;
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = (VibratorManager) activity.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
                if (vm != null) v = vm.getDefaultVibrator();
            } else {
                v = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
            }
            if (v != null && v.hasVibrator()) {
                int ea = v.hasAmplitudeControl() ? a : VibrationEffect.DEFAULT_AMPLITUDE;
                VibrationEffect effect = VibrationEffect.createOneShot(dur, ea);
                if (Build.VERSION.SDK_INT >= 30) {
                    VibrationAttributes attrs = new VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_TOUCH)
                            .build();
                    v.vibrate(effect, attrs);
                } else {
                    v.vibrate(effect);
                }
                done = true;
            }
        } catch (Throwable t) {
            log("vibrate failed: " + t);
        }
        if (!done) {
            try {
                activity.getWindow().getDecorView().performHapticFeedback(
                        android.view.HapticFeedbackConstants.VIRTUAL_KEY,
                        android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
            } catch (Throwable ignored) { }
        }
    }

    public static void shutdown() {
        Handler h = handler;
        destroyed = true;
        autoConnectEnabled = false;
        if (h != null) {
            h.removeCallbacksAndMessages(null);
            try {
                if (registered && h != null) {
                    h.post(new Runnable() {
                        @Override public void run() {
                            try {
                                if (hid != null) hid.unregisterApp();
                            } catch (Throwable ignored) { }
                            stopSender();
                        }
                    });
                }
            } catch (Throwable ignored) { }
        }
        stopSender();
    }

    public static int state() { return state; }
    public static String hostName() { return hostName; }
    public static int sent() { return reportsSent; }
    public static int failed() { return reportsFailed; }
    public static int latencyMs() { return (int) (latencyNs / 1000000L); }
    public static int reconnects() { return reconnects; }

    /** Zero the report counters shown in the Statistics card. */
    public static void resetStats() {
        reportsSent = 0;
        reportsFailed = 0;
        reconnects = 0;
    }

    /* ---- main-thread Bluetooth flow -------------------------------------- */

    private static boolean hasPermissions() {
        if (Build.VERSION.SDK_INT < 31) return true;
        return activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED
                && activity.checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private static boolean ensurePermissions() {
        if (Build.VERSION.SDK_INT < 31) return true;
        if (hasPermissions()) {
            try {
                if (prefs != null) prefs.edit().putBoolean("perm_denied", false).apply();
            } catch (Throwable ignored) { }
            return true;
        }
        state = STATE_PERMISSION;
        if (activity == null) return false;
        boolean askedNow = false;
        if (!permissionRequestInFlight && permissionAttempts < 2) {
            permissionRequestInFlight = true;
            permissionAttempts++;
            askedNow = true;
            ArrayList<String> missing = new ArrayList<>();
            if (activity.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                    != PackageManager.PERMISSION_GRANTED) {
                missing.add(Manifest.permission.BLUETOOTH_CONNECT);
            }
            if (activity.checkSelfPermission(Manifest.permission.BLUETOOTH_ADVERTISE)
                    != PackageManager.PERMISSION_GRANTED) {
                missing.add(Manifest.permission.BLUETOOTH_ADVERTISE);
            }
            try {
                activity.requestPermissions(missing.toArray(new String[0]), 7);
            } catch (Throwable ignored) { }
        }
        /* Retry slowly when waiting for the answer or for a grant from system
           settings. Never spam the dialog after two denials; PAIR A PC asks
           again on purpose. */
        if (askedNow) {
            handler.removeCallbacks(permissionRetryRunnable);
            handler.postDelayed(permissionRetryRunnable, 3000);
        } else if (!permissionRequestInFlight) {
            handler.removeCallbacks(permissionRetryRunnable);
            handler.postDelayed(permissionRetryRunnable, 8000);
        }
        return false;
    }

    private static void startOnMain() {
        if (destroyed || initStarted) return;
        if (!ensurePermissions()) return;
        BluetoothAdapter adapter = null;
        try { adapter = BluetoothAdapter.getDefaultAdapter(); } catch (Throwable ignored) { }
        if (adapter == null) {
            state = STATE_NO_ADAPTER;
            return;
        }
        boolean enabled = false;
        try { enabled = adapter.isEnabled(); } catch (Throwable ignored) { }
        if (!enabled) {
            state = STATE_BT_OFF;
            if (!enableAsked) {
                enableAsked = true;
                if (Build.VERSION.SDK_INT <= 30) {
                    try { adapter.enable(); } catch (Throwable ignored) { }
                }
                try {
                    Intent i = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(i);
                } catch (Throwable ignored) { }
            }
            handler.removeCallbacks(startRunnable);
            handler.postDelayed(startRunnable, 3000);
            return;
        }
        initStarted = true;
        state = STATE_OPENING;
        registerReceiverOnce();
        try {
            BluetoothAdapter a = adapter;
            BluetoothProfile.ServiceListener listener = new BluetoothProfile.ServiceListener() {
                @Override public void onServiceConnected(int profile, BluetoothProfile proxy) {
                    if (proxy instanceof BluetoothHidDevice) {
                        hid = (BluetoothHidDevice) proxy;
                        registerHid();
                    }
                }
                @Override public void onServiceDisconnected(int profile) {
                    if (destroyed) return;
                    hid = null;
                    host = null;
                    hostName = "";
                    sendHid = null;
                    sendHost = null;
                    registered = false;
                    initStarted = false;
                    if (state != STATE_BT_OFF && state != STATE_PERMISSION) {
                        state = STATE_DISCONNECTED;
                    }
                    scheduleReRegister();
                }
            };
            a.getProfileProxy(activity, listener, BluetoothProfile.HID_DEVICE);
        } catch (Throwable t) {
            initStarted = false;
            state = STATE_ERROR;
            handler.postDelayed(reRegisterRunnable, 800);
        }
    }

    private static String productName() {
        if (buttonStyle == 1) return "Xbox Wireless Controller";
        if (buttonStyle == 2) return "DualSense Wireless Controller";
        return "Nintendo Switch Pro Controller";
    }

    private static void registerHid() {
        final BluetoothHidDevice h = hid;
        if (h == null || destroyed) return;
        try {
            BluetoothHidDeviceAppSdpSettings sdp = new BluetoothHidDeviceAppSdpSettings(
                padName, productName(), "xoventic",
                BluetoothHidDevice.SUBCLASS2_GAMEPAD,
                DESCRIPTOR);
            Executor executor = new Executor() {
                @Override public void execute(Runnable command) { handler.post(command); }
            };
            state = STATE_REGISTERING;
            boolean ok = h.registerApp(sdp, null, null, executor, new BluetoothHidDevice.Callback() {
                @Override public void onAppStatusChanged(BluetoothDevice device, boolean isRegistered) {
                    if (destroyed) return;
                    registered = isRegistered;
                    if (isRegistered) {
                        state = STATE_READY;
                        if (registerWatchdog != null) handler.removeCallbacks(registerWatchdog);
                        try {
                            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
                            if (adapter != null) adapter.setName(padName);
                        } catch (Throwable ignored) { }
                        String pa = pendingAddr;
                        pendingAddr = "";
                        if (pa.length() > 0) connectAddress(pa);
                        else autoConnect();
                    } else if (!destroyed) {
                        state = STATE_REGISTERING;
                        scheduleReRegister();
                    }
                }
                @Override public void onConnectionStateChanged(BluetoothDevice device, int newState) {
                    if (destroyed) return;
                    if (newState == BluetoothProfile.STATE_CONNECTED) {
                        boolean bonded = false;
                        try {
                            bonded = device != null
                                    && device.getBondState() == BluetoothDevice.BOND_BONDED;
                        } catch (Throwable ignored) { }
                        if (!bonded) {
                            log("rejected unbonded device");
                            try {
                                if (hid != null && device != null) hid.disconnect(device);
                            } catch (Throwable ignored) { }
                            return;
                        }
                        host = device;
                        hostName = safeName(device);
                        sendHid = hid;
                        sendHost = device;
                        state = STATE_CONNECTED;
                        connectFails = 0;
                        skipSavedHost = false;
                        synchronized (sendLock) {
                            qHead = 0;
                            qCount = 0;
                            pendingReady = false;
                            pendingLen = 0;
                            pendingUrgent = false;
                        }
                        lastSendNs = 0;
                        startSender();
                        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
                        try {
                            prefs.edit().putString("host", device.getAddress()).apply();
                        } catch (Throwable ignored) { }
                        log("connected " + hostName);
                    } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                        if (device != null && host != null && !device.equals(host)) return;
                        host = null;
                        hostName = "";
                        sendHid = null;
                        sendHost = null;
                        state = STATE_DISCONNECTED;
                        autoConnectEnabled = true;
                        synchronized (sendLock) {
                            qHead = 0;
                            qCount = 0;
                            pendingReady = false;
                            pendingLen = 0;
                            pendingUrgent = false;
                        }
                        lastSendNs = 0;
                        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
                        reconnects++;
                        log("disconnected");
                        scheduleReconnect();
                    }
                }
                @Override public void onGetReport(BluetoothDevice device, byte type, byte id, int bufferSize) {
                    try {
                        BluetoothHidDevice hh = hid;
                        if (hh == null) return;
                        byte[] out = new byte[Math.max(1, Math.min(64, bufferSize))];
                        if (type == BluetoothHidDevice.REPORT_TYPE_FEATURE
                                && id == FEATURE_REPORT_ID) {
                            byte[] magic = FEATURE_MAGIC.getBytes("US-ASCII");
                            System.arraycopy(magic, 0, out, 0, Math.min(magic.length, out.length));
                        }
                        hh.replyReport(device, type, id, out);
                    } catch (Throwable ignored) { }
                }
                @Override public void onInterruptData(BluetoothDevice device, byte reportId, byte[] data) {
                    if (hidMode == 0 && reportId == OUTPUT_REPORT_ID) onPcRumble(data);
                }
                @Override public void onVirtualCableUnplug(BluetoothDevice device) {
                    host = null;
                    hostName = "";
                    sendHid = null;
                    sendHost = null;
                    state = STATE_DISCONNECTED;
                    reconnects++;
                    log("cable unplugged");
                    scheduleReconnect();
                }
            });
            if (!ok) {
                state = STATE_ERROR;
                scheduleReRegister();
            } else {
                if (registerWatchdog != null) handler.removeCallbacks(registerWatchdog);
                registerWatchdog = new Runnable() {
                    @Override public void run() {
                        if (registered || destroyed) return;
                        scheduleReRegister();
                    }
                };
                handler.postDelayed(registerWatchdog, 2500);
            }
        } catch (Throwable t) {
            state = STATE_ERROR;
            scheduleReRegister();
        }
    }

    private static void scheduleReRegister() {
        Handler h = handler;
        if (h == null || destroyed) return;
        if (state == STATE_BT_OFF || state == STATE_PERMISSION || state == STATE_NO_ADAPTER) {
            return;
        }
        h.removeCallbacks(reRegisterRunnable);
        h.postDelayed(reRegisterRunnable, 600);
    }

    private static void scheduleReconnect() {
        Handler h = handler;
        if (h == null || destroyed) return;
        h.removeCallbacks(reconnectRunnable);
        h.postDelayed(reconnectRunnable, 250);
    }

    private static void armConnectWatchdog() {
        if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
        connectWatchdog = new Runnable() {
            @Override public void run() {
                if (destroyed || host != null) return;
                connectFails++;
                if (connectFails == 2) {
                    skipSavedHost = true;
                    try { prefs.edit().remove("host").apply(); } catch (Throwable ignored) { }
                    autoConnect();
                    handler.postDelayed(this, 2000);
                } else if (connectFails == 4) {
                    reRegisterNow();
                } else if (connectFails > 4) {
                    /* Keep trying slowly; the user can still use PAIR A PC. */
                    autoConnect();
                    handler.postDelayed(this, 4000);
                } else {
                    autoConnect();
                    handler.postDelayed(this, 2000);
                }
            }
        };
        handler.postDelayed(connectWatchdog, 2500);
    }

    private static void reRegisterNow() {
        try { if (hid != null) hid.unregisterApp(); } catch (Throwable ignored) { }
        hid = null;
        host = null;
        sendHid = null;
        sendHost = null;
        registered = false;
        initStarted = false;
        state = STATE_REGISTERING;
        scheduleReRegister();
    }

    private static boolean autoConnect() {
        if (!autoConnectEnabled || hid == null || destroyed || host != null) return false;
        BluetoothAdapter adapter = null;
        try { adapter = BluetoothAdapter.getDefaultAdapter(); } catch (Throwable ignored) { }
        if (adapter == null) return false;
        String last = "";
        try { last = prefs.getString("host", ""); } catch (Throwable ignored) { }
        if (!skipSavedHost && last.length() > 0) {
            try {
                BluetoothDevice device = adapter.getRemoteDevice(last);
                if (hid.connect(device)) {
                    armConnectWatchdog();
                    return true;
                }
            } catch (Throwable ignored) { }
        }
        try {
            Set<BluetoothDevice> bonded = adapter.getBondedDevices();
            if (bonded == null) return false;
            List<BluetoothDevice> order = new ArrayList<>();
            for (BluetoothDevice device : bonded) {
                /* Only computers, phones and peripherals. Skip headsets. */
                try {
                    BluetoothClass cls = device.getBluetoothClass();
                    if (cls != null) {
                        int major = cls.getMajorDeviceClass();
                        boolean ok = major == BluetoothClass.Device.Major.COMPUTER
                                || major == BluetoothClass.Device.Major.PHONE
                                || major == BluetoothClass.Device.Major.PERIPHERAL;
                        if (!ok) continue;
                    }
                } catch (Throwable ignored) { }
                order.add(device);
            }
            for (BluetoothDevice device : order) {
                try {
                    if (hid.connect(device)) {
                        armConnectWatchdog();
                        return true;
                    }
                } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
        return false;
    }

    private static void makeDiscoverableSilently() {
        if (discoverableAsked) return;
        if (Build.VERSION.SDK_INT >= 31 && !hasPermissions()) {
            ensurePermissions();
            return;
        }
        discoverableAsked = true;
        BluetoothAdapter adapter = null;
        try { adapter = BluetoothAdapter.getDefaultAdapter(); } catch (Throwable ignored) { }
        if (adapter == null) return;
        try {
            java.lang.reflect.Method method =
                    adapter.getClass().getMethod("setScanMode", int.class, int.class);
            method.invoke(adapter, BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE, 300);
        } catch (Throwable ignored) {
            try {
                Intent i = new Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
                i.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(i);
            } catch (Throwable ignored2) { }
        }
    }

    private static void registerReceiverOnce() {
        if (receiverRegistered || activity == null) return;
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED);
            f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) {
                activity.registerReceiver(bondReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                activity.registerReceiver(bondReceiver, f);
            }
            receiverRegistered = true;
        } catch (Throwable ignored) { }
    }

    private static final android.content.BroadcastReceiver bondReceiver =
            new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (intent == null) return;
            try {
                if (BluetoothDevice.ACTION_BOND_STATE_CHANGED.equals(intent.getAction())) {
                    int bond = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1);
                    if (bond == BluetoothDevice.BOND_BONDED && host == null && handler != null) {
                        /* A PC just finished pairing: try to connect now. */
                        handler.removeCallbacks(bondCheckRunnable);
                        handler.postDelayed(bondCheckRunnable, 700);
                    }
                } else if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(intent.getAction())) {
                    final int st = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                    if (handler == null || destroyed) return;
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (destroyed) return;
                            if (st == BluetoothAdapter.STATE_ON) {
                                /* Bluetooth came back: register or reconnect now. */
                                enableAsked = false;
                                if (!registered) {
                                    initStarted = false;
                                    state = STATE_STARTING;
                                    startOnMain();
                                } else if (host == null) {
                                    connectFails = 0;
                                    autoConnect();
                                }
                            } else if (st == BluetoothAdapter.STATE_OFF
                                    || st == BluetoothAdapter.STATE_TURNING_OFF) {
                                host = null;
                                hostName = "";
                                sendHid = null;
                                sendHost = null;
                                state = STATE_BT_OFF;
                                if (connectWatchdog != null) handler.removeCallbacks(connectWatchdog);
                                if (reconnectRunnable != null) handler.removeCallbacks(reconnectRunnable);
                            }
                        }
                    });
                }
            } catch (Throwable ignored) { }
        }
    };

    /* ---- sender thread ---------------------------------------------------- */

    private static void startSender() {
        /* One persistent sender thread for the whole app run. Disconnects
           leave the host null; reconnects reuse the same thread, so two
           sender threads can never race on the same report buffers. */
        if (senderThread != null && senderThread.isAlive()) return;
        senderRunning = true;
        senderThread = new Thread(new Runnable() {
            @Override public void run() {
                int consecFail = 0;
                while (senderRunning) {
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
                        boolean urgent;
                        boolean mouseNext;
                        synchronized (sendLock) {
                            mouseNext = qCount == 0 && pendingReady && pendingLen == 4;
                            urgent = pendingUrgent || qCount > 0;
                        }
                        /* Mouse moves: at most about 200 reports per second;
                           newer moves wait in the pending slot and merge. */
                        long minNs = mouseNext ? 5000000L : rateMs * 1000000L;
                        long waitNs = (urgent && !mouseNext)
                                ? 0 : minNs - (System.nanoTime() - lastSendNs);
                        if (waitNs > 0) {
                            LockSupport.parkNanos(waitNs);
                            if (!senderRunning) return;
                        }
                        boolean have = false;
                        int sendLen = 0;
                        synchronized (sendLock) {
                            if (qCount > 0) {
                                System.arraycopy(eventQ[qHead], 0, sending, 0, eventLen[qHead]);
                                sendLen = eventLen[qHead];
                                qHead = (qHead + 1) % QCAP;
                                qCount--;
                                have = true;
                            } else if (pendingReady) {
                                System.arraycopy(pending, 0, sending, 0, pendingLen);
                                sendLen = pendingLen;
                                pendingReady = false;
                                pendingUrgent = false;
                                have = true;
                            }
                        }
                        if (!have) continue;
                        /* Never send a report for the other mode. */
                        if ((sendLen == 4 && hidMode != 1) || (sendLen == 7 && hidMode != 0)) {
                            continue;
                        }
                        boolean ok;
                        try {
                            byte[] out;
                            int rid = REPORT_ID;
                            if (sendLen == 7) {
                                System.arraycopy(sending, 0, out7, 0, 7);
                                out = out7;
                            } else if (sendLen == 4) {
                                System.arraycopy(sending, 0, out4, 0, 4);
                                out = out4;
                                rid = REPORT_ID_MOUSE;
                            } else {
                                out = new byte[sendLen];
                                System.arraycopy(sending, 0, out, 0, sendLen);
                            }
                            ok = h.sendReport(d, rid, out);
                        } catch (Throwable t) { ok = false; }
                        if (ok) {
                            consecFail = 0;
                            lastSendNs = System.nanoTime();
                            reportsSent++;
                            System.arraycopy(sending, 0, lastSent, 0, sendLen);
                        } else {
                            reportsFailed++;
                            synchronized (sendLock) {
                                if (!pendingReady) {
                                    System.arraycopy(sending, 0, pending, 0, sendLen);
                                    pendingLen = sendLen;
                                    pendingReady = true;
                                    pendingUrgent = urgent;
                                }
                            }
                            try { Thread.sleep(2); }
                            catch (InterruptedException ignored) { }
                            if (++consecFail >= 40) {
                                consecFail = 0;
                                final BluetoothDevice dead = d;
                                if (handler != null) {
                                    handler.post(new Runnable() {
                                        @Override public void run() {
                                            if (host == null || !host.equals(dead)) return;
                                            host = null;
                                            hostName = "";
                                            sendHid = null;
                                            sendHost = null;
                                            state = STATE_DISCONNECTED;
                                            scheduleReconnect();
                                        }
                                    });
                                }
                                try { Thread.sleep(250); }
                                catch (InterruptedException ignored) { }
                            }
                        }
                    } catch (Throwable ignored) {
                        try { Thread.sleep(2); }
                        catch (InterruptedException ignored2) { }
                    }
                }
            }
        }, "controlatron-hid-sender");
        senderThread.setPriority(Thread.MAX_PRIORITY);
        senderThread.start();
    }

    private static void stopSender() {
        senderRunning = false;
        synchronized (sendLock) { sendLock.notifyAll(); }
        Thread t = senderThread;
        if (t != null && t != Thread.currentThread()) {
            try { t.join(400); } catch (InterruptedException ignored) { }
        }
        senderThread = null;
    }

    /* ---- rumble output ---------------------------------------------------- */

    private static void onPcRumble(byte[] data) {
        if (data == null || activity == null) return;
        try {
            int off = (data.length >= 3 && (data[0] & 0xFF) == OUTPUT_REPORT_ID) ? 1 : 0;
            if (data.length - off < 2) return;
            int left = data[off] & 0xFF;
            int right = data[off + 1] & 0xFF;
            int amp = Math.max(left, right);
            if (amp <= 0) return;
            long now = SystemClock.uptimeMillis();
            if (now - lastRumbleMs < 55) return;
            lastRumbleMs = now;
            int duration = 55 + (amp * 55 / 255);
            vibrate(duration, amp);
        } catch (Throwable ignored) { }
    }

    private static String safeName(BluetoothDevice device) {
        if (device == null) return "PC";
        try {
            String n = device.getName();
            if (n != null && n.length() > 0) return n;
        } catch (Throwable ignored) { }
        try { return device.getAddress(); } catch (Throwable ignored) { return "PC"; }
    }

    private static void log(String s) {
        try { android.util.Log.i("ControlatronRust", "HID: " + s); } catch (Throwable ignored) { }
    }
}
