package com.elfmcys.ysm.event.bus;

import org.jetbrains.annotations.Nullable;

/**
 * YSM 自有事件总线的基类，替代 NeoForge 的 {@code net.minecraftforge.eventbus.api.Event}。
 *
 * <p>Fabric 侧没有 Forge 的 EVENT_BUS，这里提供一个最小实现：事件对象只承担
 * 「可取消」与「所属 dispatch 上下文」两件事，具体分发由 {@link EventBus} 负责。</p>
 */
public abstract class Event {
    private boolean canceled;

    /**
     * @return 是否已被监听器取消；未标注 {@link Cancelable} 的事件也会返回 false
     */
    public final boolean isCanceled() {
        return canceled;
    }

    /**
     * 取消事件。只有标注 {@link Cancelable} 的事件允许调用，否则抛出异常以避免
     * 悄悄改变不期望被取消的流程。
     */
    public final void setCanceled(boolean cancel) {
        if (cancel && !getClass().isAnnotationPresent(Cancelable.class)) {
            throw new UnsupportedOperationException(
                    getClass().getName() + " is not cancelable");
        }
        this.canceled = cancel;
    }

    /**
     * @return 事件携带的上下文对象，没有则为 null（供诊断/日志使用）
     */
    @Nullable
    public Object context() {
        return null;
    }
}
