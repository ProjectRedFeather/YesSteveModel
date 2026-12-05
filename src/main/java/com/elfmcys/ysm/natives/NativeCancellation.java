package com.elfmcys.ysm.natives;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class NativeCancellation {
    private NativeCancellation() {
    }

    public static native long nCreate();

    public static native int nQuery(long a0);

    public static native boolean nRequest(long a0);
}
