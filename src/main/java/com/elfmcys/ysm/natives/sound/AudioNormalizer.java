package com.elfmcys.ysm.natives.sound;

/**
 * JNI binding declarations for the upstream native library.
 *
 * <p>The native side registers these methods with {@code RegisterNatives} during
 * {@code JNI_OnLoad} and aborts when a class is missing, so the declarations must exist with
 * exactly these names and signatures. They are the upstream storage/audio surface; nothing in
 * this mod calls them yet, and the descriptor strings were taken from the native sources.</p>
 */
public final class AudioNormalizer {
    private AudioNormalizer() {
    }

    public static native Output nNormalize(Object a0, long a1, int a2, int a3, java.util.concurrent.atomic.AtomicBoolean a4);
    /** Return type of {@link #nNormalize}; instantiated by the native library. */
    public static final class Output {
        private Output() {
        }
    }
}
