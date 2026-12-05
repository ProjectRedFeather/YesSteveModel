package com.elfmcys.ysm.natives.storage;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class NativeCacheRemote {
    private NativeCacheRemote() {
    }

    public static native long nLookupExact(long a0, int a1, String a2, long a3);

    public static native long[] nMaxUsage(long a0, String a1, long a2, long a3);

    public static native long nOpen(String a0, boolean a1, long a2);

    public static native long[] nPublishExact(long a0, int a1, String a2, long a3, String a4, byte[] a5, long a6);

    public static native long[] nPublishMetadata(long a0, String a1, long a2, String a3, byte[] a4, String a5, String a6, long a7);

    public static native long[] nReadUsage(long a0, String a1, long a2);

    public static native long[] nReferencesMany(long a0, String[] a1, long a2);

    public static native long[] nSetReference(long a0, String a1, String a2, String a3, boolean a4, long a5);

    public static native long[] nSetReferencesComplete(long a0, boolean a1, long a2);
}
