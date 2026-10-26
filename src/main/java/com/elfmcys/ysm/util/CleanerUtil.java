package com.elfmcys.ysm.util;

import java.lang.ref.Cleaner;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class CleanerUtil {
    /**
     * 进程级 Cleaner。
     *
     * <p>被清理对象与清理动作必须分开持有：清理动作不能强引用目标对象，否则对象永远不会
     * 变成 unreachable（这也是 {@code javadoc} 明确要求的使用方式）。
     *
     * <p>返回 {@link Cleaner.Cleanable} 是为了让调用方可以显式、幂等地释放：
     * {@code cleanable.clean()} 重复调用只执行一次清理。
     */
    private static final Cleaner CLEANER = Cleaner.create();

    public static <T> Cleaner.Cleanable ref(Object obj, T arg, Consumer<T> cleanAction) {
        return CLEANER.register(obj, () -> cleanAction.accept(arg));
    }

    public static <T0, T1> Cleaner.Cleanable ref(Object obj, T0 arg0, T1 arg1, BiConsumer<T0, T1> cleanAction) {
        return CLEANER.register(obj, () -> cleanAction.accept(arg0, arg1));
    }
}
