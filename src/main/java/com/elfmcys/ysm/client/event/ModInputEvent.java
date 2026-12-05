package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.util.InputCheckUtil;
import com.elfmcys.ysm.util.InputConstantsCompat;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * 原始按键状态记录。Fabric 无 InputEvent，由
 * {@link com.elfmcys.ysm.mixin.client.ClientKeyboardMixin} 与
 * {@link com.elfmcys.ysm.mixin.client.ClientMouseMixin} 调用。
 *
 * <p>MC 26.3 输入后端换成 SDL3：{@code GLFW_KEY_LAST} / {@code GLFW_PRESS} 等
 * GLFW 常量全部移除，键位、动作值与上界改由 {@link InputConstantsCompat}
 * 和 {@link InputConstants} 提供。
 */
public class ModInputEvent {
    public static volatile boolean[] KEY_STATES = new boolean[InputConstantsCompat.maxKeyCode() + 1];
    public static volatile boolean[] MOUSE_STATES = new boolean[InputConstantsCompat.maxMouseButton() + 1];

    private ModInputEvent() {
    }

    public static void onKeyInput(int key, int action) {
        if (!YesSteveModel.isAvailable() || !InputCheckUtil.isInGame()) {
            return;
        }
        if (InputConstantsCompat.isValidKey(key)) {
            if (action == InputConstants.PRESS) {
                KEY_STATES[key] = true;
            } else if (action == InputConstants.RELEASE) {
                KEY_STATES[key] = false;
            }
        }
    }

    public static void onMouseInput(int button, int action) {
        if (!YesSteveModel.isAvailable() || !InputCheckUtil.isInGame()) {
            return;
        }
        if (InputConstantsCompat.isValidMouseButton(button)) {
            if (action == InputConstants.PRESS) {
                MOUSE_STATES[button] = true;
            } else if (action == InputConstants.RELEASE) {
                MOUSE_STATES[button] = false;
            }
        }
    }
}
