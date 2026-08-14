package com.elfmcys.ysm.event.api;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * 玩家模型渲染事件的轻量分发（替代 NeoForge EVENT_BUS.post）。
 */
public final class SpecialPlayerRenderEvents {
    private static final List<Consumer<SpecialPlayerRenderEvent>> LISTENERS =
            new CopyOnWriteArrayList<>();

    private SpecialPlayerRenderEvents() {
    }

    public static void register(Consumer<SpecialPlayerRenderEvent> listener) {
        LISTENERS.add(listener);
    }

    /** 派发事件；返回 true 表示监听器取消了渲染。 */
    public static boolean post(SpecialPlayerRenderEvent event) {
        for (var listener : LISTENERS) {
            listener.accept(event);
        }
        return event.isCanceled();
    }
}
