package com.mouha.switchpad;

/**
 * Thin JNI bridge to the Rust core (libcontrolatron_core.so).
 *
 * The library is optional: if a device/ABI has no native library, MainActivity
 * falls back to the pure-Java implementation. Nothing in the HID path depends
 * on JNI, so an unsupported ABI can never break the controller.
 */
final class NativeCore {
    static final boolean AVAILABLE;
    static final int VERSION;

    static {
        boolean ok = false;
        int version = 0;
        try {
            System.loadLibrary("controlatron_core");
            version = nativeVersion();
            ok = version > 0 && nativeSelfTest();
        } catch (Throwable ignored) {
            ok = false;
        }
        AVAILABLE = ok;
        VERSION = version;
    }

    private NativeCore() { }

    static native int nativeVersion();
    static native boolean nativeSelfTest();
    static native float[] nativeCurveLut(int curve, boolean floating);
    static native byte[] nativeEncodeReport(float lx, float ly, float rx, float ry,
                                            int hat, int buttons, int deadzone, int curve,
                                            boolean floating, boolean invertX, boolean invertY);
}
