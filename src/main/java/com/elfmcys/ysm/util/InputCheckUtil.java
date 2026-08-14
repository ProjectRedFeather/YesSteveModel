package com.elfmcys.ysm.util;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.extensions.IKeyMappingExtension;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

public class InputCheckUtil {
    public static void configure(KeyMapping keyMapping, KeyModifier modifier) {
        IKeyMappingExtension extension = (IKeyMappingExtension) keyMapping;
        extension.setKeyConflictContext(KeyConflictContext.IN_GAME);
        extension.setKeyModifierAndCode(modifier, extension.getKey());
    }

    public static boolean keyIsMatch(InputEvent.Key event, KeyMapping keyMapping) {
        return keyMapping.matches(event.getKeyEvent())
               && ((IKeyMappingExtension) keyMapping).isConflictContextAndModifierActive();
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
