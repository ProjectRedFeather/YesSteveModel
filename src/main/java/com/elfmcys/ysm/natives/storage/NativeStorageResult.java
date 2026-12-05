package com.elfmcys.ysm.natives.storage;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class NativeStorageResult {
    private NativeStorageResult() {
    }

    public static native byte[] nCacheBytes(long a0, int a1, int a2);

    public static native long[] nCacheNumber(long a0, int a1, int a2);

    public static native String nCacheText(long a0, int a1, int a2);

    public static native long[] nHeader(long a0);

    public static native String nPreferenceIdentity(long a0, int a1);

    public static native long nPreferenceTime(long a0, int a1);

    public static native byte[] nPreferenceValue(long a0, int a1);

    public static native long nTakeOwner(long a0);
}
