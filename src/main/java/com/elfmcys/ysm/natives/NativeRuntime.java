package com.elfmcys.ysm.natives;

import org.apache.logging.log4j.Level;

import java.util.Objects;

public final class NativeRuntime {
    private static final int CONFIG_VERSION = 1;
    // 上游把运行期配置的版本字段去掉了：Java 侧只打包低 3 位 log_level，
    // native 侧只返回 bit0=tracy、bit1=debug logging。
    private static final long TRACY_ENABLED_MASK = 1L;
    private static final long DEBUG_LOGGING_ENABLED_MASK = 1L << 1;
    private static final long NATIVE_CONFIG_MASK = TRACY_ENABLED_MASK | DEBUG_LOGGING_ENABLED_MASK;

    private static volatile NativeConfig nativeConfig;
    private static long initializedJavaConfig = -1;

    private NativeRuntime() {
    }

    public static synchronized NativeConfig initialize(JavaConfig javaConfig) {
        Objects.requireNonNull(javaConfig, "javaConfig");
        var packedJavaConfig = javaConfig.pack();
        if (nativeConfig != null) {
            if (initializedJavaConfig != packedJavaConfig) {
                throw new IllegalStateException("Native runtime was initialized with different Java config");
            }
            return nativeConfig;
        }

        var packedNativeConfig = nInitialize(packedJavaConfig);
        var decoded = NativeConfig.decode(packedNativeConfig);
        initializedJavaConfig = packedJavaConfig;
        nativeConfig = decoded;
        return decoded;
    }

    static boolean isTracyEnabled() {
        var config = nativeConfig;
        return config != null && config.tracyEnabled();
    }

    public record JavaConfig(int logLevel) {
        public JavaConfig {
            if (logLevel < 0 || logLevel > 7) {
                throw new IllegalArgumentException("Invalid native log level: " + logLevel);
            }
        }

        public static JavaConfig fromLog4j(Level level) {
            Objects.requireNonNull(level, "level");
            if (level == Level.ALL) {
                return new JavaConfig(0);
            }
            if (level == Level.OFF) {
                return new JavaConfig(7);
            }

            int value = level.intLevel();
            if (value >= Level.TRACE.intLevel()) {
                return new JavaConfig(1);
            }
            if (value >= Level.DEBUG.intLevel()) {
                return new JavaConfig(2);
            }
            if (value >= Level.INFO.intLevel()) {
                return new JavaConfig(3);
            }
            if (value >= Level.WARN.intLevel()) {
                return new JavaConfig(4);
            }
            if (value >= Level.ERROR.intLevel()) {
                return new JavaConfig(5);
            }
            if (value >= Level.FATAL.intLevel()) {
                return new JavaConfig(6);
            }
            return new JavaConfig(7);
        }

        long pack() {
            return logLevel;
        }
    }

    public record NativeConfig(int version, boolean tracyEnabled, boolean debugLoggingEnabled) {
        private static NativeConfig decode(long packed) {
            if ((packed & ~NATIVE_CONFIG_MASK) != 0) {
                throw new IllegalStateException("Native runtime returned unknown config bits: " + packed);
            }
            var version = CONFIG_VERSION;
            return new NativeConfig(
                    version,
                    (packed & TRACY_ENABLED_MASK) != 0,
                    (packed & DEBUG_LOGGING_ENABLED_MASK) != 0
            );
        }
    }

    private static native long nInitialize(long javaConfig);

    // Upstream native API added after this class was written; required by RegisterNatives
    // during JNI_OnLoad. Not called from this mod yet.
    public static native long[] nApplyThreadPolicy(int a0);
    public static native int nClassifyDevice(long a0);
    public static native String[] nMacUserDirectories();
    public static native int nPhysicalCoreCount();
}
