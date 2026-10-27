package com.elfmcys.ysm.event.bus;

import com.elfmcys.ysm.YesSteveModel;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * YSM 自有事件总线的最小实现，替代 NeoForge 的 {@code IEventBus}。
 *
 * <p>语义与 Forge 的 SimpleBus 对齐：</p>
 * <ul>
 *   <li>{@link #register(Object)} 收集监听器上所有标注 {@link SubscribeEvent} 的方法；</li>
 *   <li>{@link #post(Event)} 按注册顺序分发，事件被取消后不再向后续监听器传递；</li>
 *   <li>单个监听器抛出的异常只记录日志，不影响其它监听器（局部失败隔离）。</li>
 * </ul>
 *
 * <p>线程模型：调用方所在线程即分发线程。渲染期事件由渲染线程发布，模组加载期事件由
 * 加载线程发布，这条约束与上游一致（见 {@code @ParallelInvoke}/{@code @RenderThreadInvoke}）。</p>
 */
public final class EventBus {
    /**
     * YSM 主总线：模组自身的运行期事件与 {@link ModBusEvent} 都走这里。
     */
    public static final EventBus YSM = new EventBus("ysm");

    private final String name;
    private final List<Registration> registrations = new CopyOnWriteArrayList<>();

    public EventBus(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    public String name() {
        return name;
    }

    /**
     * 注册一个监听器对象。没有 {@link SubscribeEvent} 方法的对象会被忽略并记录一次诊断。
     */
    public void register(Object listener) {
        Objects.requireNonNull(listener, "listener");
        int added = 0;
        for (Method method : listener.getClass().getMethods()) {
            if (!method.isAnnotationPresent(SubscribeEvent.class)) {
                continue;
            }
            if (!isValidListener(method)) {
                YesSteveModel.LOGGER.warn(
                        "Ignoring invalid @SubscribeEvent method {}#{} on bus {}",
                        listener.getClass().getName(), method.getName(), name);
                continue;
            }
            registrations.add(new Registration(listener, method,
                    method.getParameterTypes()[0]));
            added++;
        }
        if (added == 0) {
            YesSteveModel.LOGGER.warn(
                    "Registered listener {} has no @SubscribeEvent method on bus {}",
                    listener.getClass().getName(), name);
        }
    }

    public void unregister(Object listener) {
        registrations.removeIf(registration -> registration.listener() == listener);
    }

    /**
     * 分发事件，返回事件是否被取消。
     */
    public boolean post(Event event) {
        Objects.requireNonNull(event, "event");
        for (Registration registration : registrations) {
            if (event.isCanceled()) {
                break;
            }
            if (!registration.eventType().isInstance(event)) {
                continue;
            }
            try {
                registration.method().invoke(registration.listener(), event);
            } catch (IllegalAccessException exception) {
                YesSteveModel.LOGGER.error(
                        "Cannot access {}#{} on bus {}",
                        registration.listener().getClass().getName(),
                        registration.method().getName(), name, exception);
            } catch (InvocationTargetException exception) {
                YesSteveModel.LOGGER.error(
                        "Listener {}#{} threw on bus {}; continuing without it",
                        registration.listener().getClass().getName(),
                        registration.method().getName(), name,
                        exception.getCause() == null ? exception : exception.getCause());
            } catch (RuntimeException | LinkageError exception) {
                YesSteveModel.LOGGER.error(
                        "Listener {}#{} failed on bus {}; continuing without it",
                        registration.listener().getClass().getName(),
                        registration.method().getName(), name, exception);
            }
        }
        return event.isCanceled();
    }

    private static boolean isValidListener(Method method) {
        if (Modifier.isStatic(method.getModifiers()) || !Modifier.isPublic(method.getModifiers())) {
            return false;
        }
        return method.getParameterCount() == 1
                && Event.class.isAssignableFrom(method.getParameterTypes()[0]);
    }

    private record Registration(Object listener, Method method, Class<?> eventType) {
    }
}
