package com.elfmcys.ysm.event.bus;

/**
 * 标记「模组加载期」总线事件，对应 NeoForge 的 {@code net.minecraftforge.fml.event.IModBusEvent}。
 *
 * <p>这类事件只在模组初始化阶段发布一次（典型是注册回调），不进入运行期的每帧分发。</p>
 */
public interface ModBusEvent {
}
