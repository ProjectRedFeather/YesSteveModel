package com.elfmcys.ysm.natives.storage;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class NativeBakeIndex {
    private NativeBakeIndex() {
    }

    public static native long[] nForget(long a0, long a1, String a2, long a3);

    public static native long nHasPartition(long a0, int a1, String[] a2, long a3);

    public static native long nLookupExact(long a0, int a1, String[] a2, long a3);

    public static native long nOpen(String a0, boolean a1, long a2);

    public static native long nOwnsFile(long a0, long a1, long a2);

    public static native long nPageObjects(long a0, boolean a1, long a2, long a3);

    public static native long[] nPublish(long a0, int a1, String[] a2, long a3, String a4, byte[] a5, long a6);

    public static native long[] nRevoke(long a0, long a1, String a2, long a3);
}
