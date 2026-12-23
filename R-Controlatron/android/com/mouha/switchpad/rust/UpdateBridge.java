package com.mouha.switchpad.rust;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * In-app update from GitHub releases for the Rust app.
 *
 * The Rust settings screen polls state()/progress()/version()/asset().
 * A quiet check runs on start (at most once every few hours). When the user
 * taps the update row, the bridge downloads the APK that matches the build
 * installed on this phone (universal, arm64-only or armv7-only) and hands it
 * to Android's PackageInstaller. UpdateActivity then relaunches the app.
 * Android 15+ only lets the app reopen itself when it holds the "display
 * over other apps" permission, so the bridge asks for that before download.
 */
public final class UpdateBridge {

    /* These numbers must match src/update.rs. */
    public static final int ST_IDLE = 0;
    public static final int ST_CHECKING = 1;
    public static final int ST_UP_TO_DATE = 2;
    public static final int ST_AVAILABLE = 3;
    public static final int ST_DOWNLOADING = 4;
    public static final int ST_INSTALLING = 5;
    public static final int ST_FAILED = 6;
    public static final int ST_NEED_PERMISSION = 7;
    public static final int ST_NEED_OVERLAY = 8;
    public static final int ST_NEED_UNINSTALL = 9;

    static final String ACTION_INSTALL_RESULT =
            "com.mouha.switchpad.rust.INSTALL_RESULT";

    /* The repo holds both apps: Controlatron (Java) releases use tags
       like v9.15, R-Controlatron (Rust) releases end with -rust. The
       updater reads the release list and picks the newest -rust one. */
    private static final String RELEASE_API =
            "https://api.github.com/repos/mdc385/Controlatron/releases?per_page=20";
    private static final String USER_AGENT = "R-Controlatron-Updater";
    private static final int NET_BUF = 128 * 1024;

    /** Update data may only come from GitHub over HTTPS. */
    private static boolean allowedUrl(String url) {
        try {
            if (url == null) return false;
            URL u = new URL(url);
            if (!"https".equalsIgnoreCase(u.getProtocol())) return false;
            String h = u.getHost();
            if (h == null) return false;
            h = h.toLowerCase();
            return h.equals("github.com") || h.equals("api.github.com")
                    || h.endsWith(".githubusercontent.com");
        } catch (Throwable t) {
            return false;
        }
    }

    private static Activity activity;
    private static Handler handler;
    private static SharedPreferences prefs;
    private static volatile boolean working = false;

    private static volatile int state = ST_IDLE;
    private static volatile int progress = 0;
    private static volatile String version = "";
    private static volatile String asset = "";
    private static volatile String assetUrl = "";
    private static volatile String notes = "";
    private static volatile long assetSize = 0L;

    private UpdateBridge() { }

    /* ---- called from Rust (native thread) -------------------------------- */

    public static void init(Activity a) {
        if (activity != null || a == null) return;
        activity = a;
        handler = new Handler(Looper.getMainLooper());
        prefs = a.getSharedPreferences("controlatron_update", Context.MODE_PRIVATE);
        log("init");
    }

    /** Quiet background check on start; never opens a dialog. */
    public static void start() {
        final Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() { autoCheck(); }
        });
    }

    /** Called when the app comes back to the front. */
    public static void refresh() {
        final Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (state == ST_NEED_UNINSTALL) return;
                if (state == ST_NEED_PERMISSION) {
                    if (canInstall()) startDownload();
                    return;
                }
                if (state == ST_NEED_OVERLAY) {
                    if (canOverlay()) startDownload();
                    return;
                }
                autoCheck();
            }
        });
    }

    /** User tapped the update row: install, retry, or check again. */
    public static void install() {
        final Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (working && state == ST_DOWNLOADING) return;
                if (state == ST_NEED_UNINSTALL) {
                    uninstallOld();
                    return;
                }
                if ((state == ST_AVAILABLE || state == ST_FAILED
                        || state == ST_NEED_PERMISSION || state == ST_NEED_OVERLAY)
                        && assetUrl.length() > 0) {
                    startDownload();
                    return;
                }
                startCheck();
            }
        });
    }

    public static int state() { return state; }
    public static int progress() { return progress; }
    public static String version() { return version; }
    public static String asset() { return asset; }
    public static String notes() { return notes; }

    /* ---- check ------------------------------------------------------------ */

    private static void autoCheck() {
        if (working) return;
        if (state == ST_DOWNLOADING || state == ST_INSTALLING || state == ST_AVAILABLE
                || state == ST_NEED_UNINSTALL) return;
        startCheck();
    }

    private static void startCheck() {
        if (working || activity == null) return;
        working = true;
        state = ST_CHECKING;
        new Thread(new Runnable() {
            @Override public void run() {
                try { checkOnNet(); }
                catch (Throwable t) { state = ST_FAILED; }
                finally { working = false; }
            }
        }, "controlatron-update-check").start();
    }

    private static void checkOnNet() {
        HttpURLConnection c = null;
        try {
            if (!allowedUrl(RELEASE_API)) { state = ST_FAILED; return; }
            URL u = new URL(RELEASE_API);
            c = (HttpURLConnection) u.openConnection();
            c.setUseCaches(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("Accept-Encoding", "identity");
            if (c.getResponseCode() != 200) {
                state = ST_FAILED;
                return;
            }
            if (!allowedUrl(c.getURL().toString())) {
                log("blocked update check redirect");
                state = ST_FAILED;
                return;
            }
            StringBuilder sb = new StringBuilder();
            InputStream in = c.getInputStream();
            try {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) sb.append(new String(b, 0, n, "UTF-8"));
            } finally { try { in.close(); } catch (Throwable ignored) { } }

            JSONObject root = null;
            String listBody = sb.toString().trim();
            if (listBody.startsWith("[")) {
                JSONArray list = new JSONArray(listBody);
                for (int i = 0; i < list.length(); i++) {
                    JSONObject rel = list.optJSONObject(i);
                    if (rel == null) continue;
                    if (rel.optBoolean("draft", false)) continue;
                    String t = rel.optString("tag_name", "");
                    if (t.toLowerCase().endsWith("-rust")) { root = rel; break; }
                }
            } else {
                root = new JSONObject(listBody);
            }
            if (root == null) { state = ST_FAILED; return; }
            String tag = root.optString("tag_name", "");
            String installed = installedVersion();
            if (tag.length() == 0) {
                state = ST_FAILED;
                return;
            }
            try { prefs.edit().putLong("last_check", System.currentTimeMillis()).apply(); }
            catch (Throwable ignored) { }

            String variant = detectVariant();
            log("check tag=" + tag + " installed=" + installed + " variant=" + variant);
            if (compareVersions(tag, installed) <= 0) {
                version = "";
                asset = "";
                assetUrl = "";
                assetSize = 0L;
                notes = "";
                state = ST_UP_TO_DATE;
                return;
            }

            JSONArray assets = root.optJSONArray("assets");
            String chosenName = "";
            String chosenUrl = "";
            long chosenSize = 0L;
            if (assets != null) {
                for (int pass = 0; pass < 2 && chosenUrl.length() == 0; pass++) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) continue;
                        String n = a.optString("name", "");
                        String url = a.optString("browser_download_url", "");
                        if (n.length() == 0 || url.length() == 0) continue;
                        if (!n.toLowerCase().endsWith(".apk")) continue;
                        boolean isArm64 = n.endsWith("-arm64.apk");
                        boolean isArmv7 = n.endsWith("-armv7.apk");
                        boolean match;
                        if (pass == 1) {
                            match = true;
                        } else if ("arm64".equals(variant)) {
                            match = isArm64;
                        } else if ("armv7".equals(variant)) {
                            match = isArmv7;
                        } else {
                            match = !isArm64 && !isArmv7;
                        }
                        if (!match) continue;
                        chosenName = n;
                        chosenUrl = url;
                        chosenSize = a.optLong("size", 0L);
                        break;
                    }
                }
            }
            if (chosenUrl.length() == 0) {
                state = ST_FAILED;
                return;
            }
            version = tag;
            asset = variant;
            assetUrl = chosenUrl;
            assetSize = chosenSize;
            String body = root.optString("body", "");
            if (body == null) body = "";
            body = body.replace("\r", "");
            if (body.length() > 4000) body = body.substring(0, 4000);
            notes = body;
            state = ST_AVAILABLE;
            log("available " + tag + " asset=" + chosenName + " size=" + chosenSize);
        } catch (Throwable t) {
            state = ST_FAILED;
        } finally {
            if (c != null) { try { c.disconnect(); } catch (Throwable ignored) { } }
        }
    }

    private static String installedVersion() {
        try {
            return activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    private static long[] parseVersion(String s) {
        long[] out = new long[3];
        if (s == null) return out;
        int i = 0;
        while (i < s.length() && !Character.isDigit(s.charAt(i))) i++;
        int part = 0;
        long cur = 0;
        boolean have = false;
        while (i < s.length() && part < 3) {
            char ch = s.charAt(i);
            if (Character.isDigit(ch)) {
                cur = cur * 10 + (ch - '0');
                have = true;
                i++;
            } else if (ch == '.') {
                out[part++] = have ? cur : 0;
                cur = 0;
                have = false;
                i++;
            } else {
                break;
            }
        }
        if (part < 3) out[part] = have ? cur : 0;
        return out;
    }

    /** 1 if a is newer than b, 0 if equal, -1 if older. */
    private static int compareVersions(String a, String b) {
        long[] x = parseVersion(a);
        long[] y = parseVersion(b);
        for (int i = 0; i < 3; i++) {
            if (x[i] != y[i]) return x[i] > y[i] ? 1 : -1;
        }
        return 0;
    }

    /** "universal", "arm64" or "armv7": the APK variant installed now. */
    private static String detectVariant() {
        boolean arm64 = false;
        boolean armv7 = false;
        try {
            ZipFile z = new ZipFile(activity.getApplicationInfo().sourceDir);
            try {
                Enumeration<? extends ZipEntry> en = z.entries();
                while (en.hasMoreElements()) {
                    String n = en.nextElement().getName();
                    if (n.startsWith("lib/arm64-v8a/")) arm64 = true;
                    else if (n.startsWith("lib/armeabi-v7a/")) armv7 = true;
                }
            } finally { try { z.close(); } catch (Throwable ignored) { } }
        } catch (Throwable ignored) { }
        if (arm64 && armv7) return "universal";
        if (arm64) return "arm64";
        if (armv7) return "armv7";
        try {
            if (Build.SUPPORTED_ABIS.length > 0 && Build.SUPPORTED_ABIS[0].contains("64")) {
                return "arm64";
            }
        } catch (Throwable ignored) { }
        return "armv7";
    }

    /* ---- download + install ------------------------------------------------ */

    private static boolean canInstall() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                return activity.getPackageManager().canRequestPackageInstalls();
            }
        } catch (Throwable ignored) { }
        return true;
    }

    private static boolean canOverlay() {
        try {
            return Settings.canDrawOverlays(activity);
        } catch (Throwable ignored) { }
        return false;
    }

    private static void startDownload() {
        if (activity == null || assetUrl.length() == 0) return;
        if (!canInstall()) {
            state = ST_NEED_PERMISSION;
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + activity.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(i);
            } catch (Throwable ignored) { }
            return;
        }
        if (!canOverlay()) {
            /* Android 15+ blocks the reopen after an update unless the app
               holds this permission. The app draws no overlay. */
            state = ST_NEED_OVERLAY;
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + activity.getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(i);
            } catch (Throwable ignored) { }
            return;
        }
        if (working) return;
        working = true;
        progress = 0;
        state = ST_DOWNLOADING;
        final String url = assetUrl;
        final long size = assetSize;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                try {
                    boolean handedOff = downloadAndInstall(url, size);
                    if (!handedOff) state = ST_FAILED;
                } catch (Throwable t) {
                    state = ST_FAILED;
                } finally {
                    working = false;
                }
            }
        }, "controlatron-update-download");
        t.setPriority(Thread.MAX_PRIORITY);
        t.start();
    }

    private static boolean downloadAndInstall(String url, long expected) {
        if (!allowedUrl(url)) {
            log("blocked download url");
            return false;
        }
        File file = new File(activity.getCacheDir(), "controlatron-update.apk");
        HttpURLConnection c = null;
        try {
            if (file.exists()) file.delete();
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(true);
            c.setUseCaches(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", USER_AGENT);
            c.setRequestProperty("Accept", "application/octet-stream");
            c.setRequestProperty("Accept-Encoding", "identity");
            if (c.getResponseCode() != 200) return false;
            if (!allowedUrl(c.getURL().toString())) {
                log("blocked download redirect");
                return false;
            }
            long total = expected > 0 ? expected : c.getContentLength();
            InputStream in = new java.io.BufferedInputStream(c.getInputStream(), NET_BUF);
            try {
                FileOutputStream out = new FileOutputStream(file);
                try {
                    byte[] buf = new byte[NET_BUF];
                    long done = 0;
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            int p = (int) Math.min(100L, done * 100L / total);
                            if (p != progress) progress = p;
                        }
                    }
                    out.flush();
                    try { out.getFD().sync(); } catch (Throwable ignored) { }
                } finally { try { out.close(); } catch (Throwable ignored) { } }
            } finally { try { in.close(); } catch (Throwable ignored) { } }
            long len = file.length();
            if (len <= 0 || (expected > 0 && len != expected)) {
                try { file.delete(); } catch (Throwable ignored) { }
                return false;
            }
            progress = 100;
            int check = checkApk(file);
            if (check == 0) {
                log("downloaded APK failed verification");
                try { file.delete(); } catch (Throwable ignored) { }
                return false;
            }
            if (check == 2) {
                /* The release key changed. Android cannot update over the old
                   version, so keep the APK in Downloads and offer removal. */
                log("new signing key in update; saving APK to Downloads");
                prepareNewKeyInstall();
                return true;
            }
            state = ST_INSTALLING;
            log("downloaded " + len + " bytes, installing");
            boolean ok = installApk(file);
            if (!ok) state = ST_FAILED;
            return ok;
        } catch (Throwable t) {
            return false;
        } finally {
            if (c != null) { try { c.disconnect(); } catch (Throwable ignored) { } }
        }
    }

    private static boolean installApk(File file) {
        try {
            PackageInstaller pi = activity.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            sp.setSize(file.length());
            int id = pi.createSession(sp);
            PackageInstaller.Session session = pi.openSession(id);
            try {
                OutputStream out = session.openWrite("base.apk", 0, file.length());
                try {
                    FileInputStream in = new FileInputStream(file);
                    try {
                        byte[] buf = new byte[NET_BUF];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        out.flush();
                    } finally { try { in.close(); } catch (Throwable ignored) { } }
                    session.fsync(out);
                } finally { try { out.close(); } catch (Throwable ignored) { } }

                Intent cb = new Intent(UpdateBridge.ACTION_INSTALL_RESULT);
                cb.setClass(activity, UpdateActivity.class);
                cb.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                int piFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
                PendingIntent pending;
                if (Build.VERSION.SDK_INT >= 34) {
                    /* Android 15+ needs the creator to opt in before the
                       installer may start our status activity from it. */
                    ActivityOptions opts = ActivityOptions.makeBasic();
                    opts.setPendingIntentCreatorBackgroundActivityStartMode(
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                    pending = PendingIntent.getActivity(activity, id, cb, piFlags, opts.toBundle());
                } else {
                    pending = PendingIntent.getActivity(activity, id, cb, piFlags);
                }
                session.commit(pending.getIntentSender());
                return true;
            } finally {
                try { session.close(); } catch (Throwable ignored) { }
            }
        } catch (Throwable t) {
            log("installApk failed: " + t);
            return false;
        }
    }

    /** 0 = bad APK (wrong package or no valid signer), 1 = same signer as
        this app, 2 = valid Controlatron APK signed with a different key. */
    private static int checkApk(File apk) {
        try {
            String mine = activity.getPackageName();
            PackageManager pm = activity.getPackageManager();
            PackageInfo a = pm.getPackageInfo(mine, PackageManager.GET_SIGNING_CERTIFICATES);
            PackageInfo b = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                    PackageManager.GET_SIGNING_CERTIFICATES);
            if (b == null || !mine.equals(b.packageName)) return 0;
            if (a.signingInfo == null || b.signingInfo == null) return 0;
            android.content.pm.Signature[] x = a.signingInfo.getApkContentsSigners();
            android.content.pm.Signature[] y = b.signingInfo.getApkContentsSigners();
            if (x == null || y == null || x.length == 0 || y.length == 0) return 0;
            return x[0].equals(y[0]) ? 1 : 2;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Saves the downloaded APK to public Downloads, where it stays after
        this app is removed, and switches to the remove-old-version state. */
    private static void prepareNewKeyInstall() {
        try {
            if (activity == null) { state = ST_FAILED; return; }
            File src = new File(activity.getCacheDir(), "controlatron-update.apk");
            if (!src.exists() || src.length() <= 0) { state = ST_FAILED; return; }
            String tag = version.length() > 0 ? version : "update";
            String name = "R-Controlatron-" + tag.replaceAll("[^A-Za-z0-9._-]", "_") + ".apk";
            if (Build.VERSION.SDK_INT < 29) {
                /* Android 9: write the APK directly to the public Downloads
                   folder (WRITE_EXTERNAL_STORAGE is granted at install). */
                try {
                    File dir = Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_DOWNLOADS);
                    if (dir != null && !dir.exists()) dir.mkdirs();
                    File dst = new File(dir, name);
                    InputStream in = new FileInputStream(src);
                    java.io.FileOutputStream out = new java.io.FileOutputStream(dst);
                    try {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                        out.flush();
                    } finally {
                        try { out.close(); } catch (Throwable ignored) { }
                        try { in.close(); } catch (Throwable ignored) { }
                    }
                    log("saved " + name + " to Downloads (legacy)");
                    state = ST_NEED_UNINSTALL;
                    return;
                } catch (Throwable t) {
                    log("legacy save failed: " + t);
                    state = ST_FAILED;
                    return;
                }
            }
            ContentResolver cr = activity.getContentResolver();
            /* Remove an older copy of the same file if one is there. */
            try {
                cr.delete(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        MediaStore.Downloads.DISPLAY_NAME + "=?",
                        new String[] { name });
            } catch (Throwable ignored) { }
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, name);
            v.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
            v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            v.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) { state = ST_FAILED; return; }
            InputStream in = new FileInputStream(src);
            OutputStream out = cr.openOutputStream(uri);
            if (out == null) {
                try { in.close(); } catch (Throwable ignored) { }
                state = ST_FAILED;
                return;
            }
            try {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
            } finally {
                try { out.close(); } catch (Throwable ignored) { }
                try { in.close(); } catch (Throwable ignored) { }
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.Downloads.IS_PENDING, 0);
            cr.update(uri, done, null, null);
            log("saved " + name + " to Downloads");
            state = ST_NEED_UNINSTALL;
        } catch (Throwable t) {
            log("prepareNewKeyInstall failed: " + t);
            state = ST_FAILED;
        }
    }

    /** Opens Android's uninstall dialog for this (old) app. After the user
        confirms, the new APK is still in Downloads to install it. */
    public static void uninstallOld() {
        Handler h = handler;
        if (h == null) return;
        h.post(new Runnable() {
            @Override public void run() {
                if (activity == null) return;
                Uri pkg = Uri.parse("package:" + activity.getPackageName());
                try {
                    Intent i = new Intent(Intent.ACTION_UNINSTALL_PACKAGE, pkg);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(i);
                } catch (Throwable t) {
                    try {
                        Intent i = new Intent(Intent.ACTION_DELETE, pkg);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        activity.startActivity(i);
                    } catch (Throwable ignored) { }
                }
            }
        });
    }

    /* ---- callbacks from UpdateActivity ------------------------------------ */

    static void onInstallFailed(String message, int status) {
        log("install failed: " + status + " " + message);
        if (status == PackageInstaller.STATUS_FAILURE_CONFLICT
                || (message != null && (message.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")
                        || message.contains("signatures do not match")))) {
            prepareNewKeyInstall();
            return;
        }
        state = ST_FAILED;
    }

    static void onInstallSuccess(Context ctx) {
        try {
            File f = new File(ctx.getCacheDir(), "controlatron-update.apk");
            if (f.exists()) f.delete();
        } catch (Throwable ignored) { }
        state = ST_INSTALLING;
    }

    static void log(String s) {
        try { android.util.Log.i("ControlatronRust", "UPDATE: " + s); }
        catch (Throwable ignored) { }
    }
}
