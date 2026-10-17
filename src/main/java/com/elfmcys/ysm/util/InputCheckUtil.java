package com.elfmcys.ysm.util;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * 输入工具。Fabric 无 KeyConflictContext / KeyModifier，这里用
 * 简单修饰键检查替代（consumeClick 轮询模式）。
 *
 * <p>MC 26.3 起输入后端换成 SDL3，{@code glfwGetKey} 已不可用，
 * 修饰键判定改为查 vanilla 的 Alt 键位绑定。
 */
public class InputCheckUtil {
    public enum Modifier {
        NONE,
        ALT
    }

    private static final Map<KeyMapping, Modifier> MODIFIERS = new IdentityHashMap<>();

    private InputCheckUtil() {
    }

    public static void configure(KeyMapping keyMapping, Modifier modifier) {
        MODIFIERS.put(keyMapping, modifier);
    }

    /** 消费一次按键点击；等效原 keyIsMatch + PRESS + isInGame 的组合。 */
    public static boolean consumeClick(KeyMapping keyMapping) {
        if (!isInGame()) {
            return false;
        }
        if (!keyMapping.consumeClick()) {
            return false;
        }
        return modifierActive(keyMapping);
    }

    public static boolean modifierActive(KeyMapping keyMapping) {
        var modifier = MODIFIERS.getOrDefault(keyMapping, Modifier.NONE);
        if (modifier == Modifier.NONE) {
            return true;
        }
        return InputConstantsCompat.isKeyDown(InputConstantsCompat.keyLeftAlt())
                || InputConstantsCompat.isKeyDown(InputConstantsCompat.keyRightAlt());
    }

    public static boolean isInGame() {
        Minecraft mc = Minecraft.getInstance();
        // 不能是加载界面
        if (mc.gui.overlay() != null) {
            return false;
        }
        // 不能打开任何 GUI
        if (mc.gui.screen() != null) {
            return false;
        }
        // 当前窗口捕获鼠标操作
        if (!mc.mouseHandler.isMouseGrabbed()) {
            return false;
        }
        // 选择了当前窗口
        return mc.isWindowActive();
    }
}
