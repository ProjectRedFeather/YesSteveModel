package com.elfmcys.ysm.natives.storage;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class NativeCacheCatalog {
    private NativeCacheCatalog() {
    }

    public static native long[] nCompleteMaintenance(long a0, long a1, long a2, long a3);

    public static native long[] nFinishScan(long a0, String a1, String[] a2, long a3);

    public static native long[] nForgetConverted(long a0, long a1, String a2, long a3);

    public static native long nLookupDirectory(long a0, String a1, long a2);

    public static native long nLookupExact(long a0, int a1, String a2, long a3);

    public static native long nLookupSource(long a0, String a1, String a2, long a3);

    public static native long nOpen(String a0, boolean a1, long a2);

    public static native long nOwnsFile(long a0, long a1, long a2);

    public static native long nPageConverted(long a0, boolean a1, long a2, long a3);

    public static native long nPageConvertedScope(long a0, String a1, boolean a2, long a3, long a4);

    public static native long nPageScopes(long a0, String a1, long a2);

    public static native long nPageSources(long a0, String a1, String a2, long a3);

    public static native long[] nPublishDirectory(long a0, String a1, byte[] a2, long a3);

    public static native long[] nPublishExact(long a0, int a1, String a2, long a3, String a4, byte[] a5, long a6);

    public static native long[] nPublishSource(long a0, String[] a1, boolean a2, long a3, byte[] a4, byte[] a5, long a6);

    public static native long[] nPublishSourceReferences(long a0, String a1, String[] a2, long a3);

    public static native long nReadMaintenance(long a0, long a1);

    public static native long[] nReferencesMany(long a0, String[] a1, long a2);

    public static native long[] nResetMaintenance(long a0, boolean a1, long a2);

    public static native long[] nRevokeConverted(long a0, long a1, String a2, long a3);

    public static native long[] nSetReferencesComplete(long a0, boolean a1, long a2);

    public static native long[] nSetScopeComplete(long a0, String a1, boolean a2, long a3);
}
