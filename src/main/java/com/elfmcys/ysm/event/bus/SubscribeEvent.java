package com.elfmcys.ysm.event.bus;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记事件处理方法，替代 NeoForge 的 {@code net.minecraftforge.eventbus.api.SubscribeEvent}。
 *
 * <p>被标注的方法必须是 public 实例方法、只有一个参数且参数类型是 {@link Event} 的子类。</p>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SubscribeEvent {
}
