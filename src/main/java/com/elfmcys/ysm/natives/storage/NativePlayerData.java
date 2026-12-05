package com.elfmcys.ysm.natives.storage;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class NativePlayerData {
    private NativePlayerData() {
    }

    public static native long nInsertIfAbsentAndRead(long a0, String a1, int a2, String a3, byte[] a4, long a5, long a6);

    public static native long nOpen(String a0, long a1);

    public static native long nPagePreferences(long a0, String a1, int a2, String a3, long a4);

    public static native long nPutPreference(long a0, String a1, int a2, String a3, byte[] a4, long a5, long a6);

    public static native long nReadPreference(long a0, String a1, int a2, String a3, long a4);
}
