package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.util.InputCheckUtil;
import org.lwjgl.glfw.GLFW;

/**
 * 原始按键状态记录。Fabric 无 InputEvent，由
 * {@link com.elfmcys.ysm.mixin.client.ClientKeyboardMixin} 与
 * {@link com.elfmcys.ysm.mixin.client.ClientMouseMixin} 调用。
 */
public class ModInputEvent {
    public static volatile boolean[] KEY_STATES = new boolean[GLFW.GLFW_KEY_LAST + 1];
    public static volatile boolean[] MOUSE_STATES = new boolean[GLFW.GLFW_MOUSE_BUTTON_LAST + 1];

    private ModInputEvent() {
    }

    public static void onKeyInput(int key, int action) {
        if (!YesSteveModel.isAvailable() || !InputCheckUtil.isInGame()) {
            return;
        }
        if (GLFW.GLFW_KEY_SPACE <= key && key <= GLFW.GLFW_KEY_LAST) {
            if (action == GLFW.GLFW_PRESS) {
                KEY_STATES[key] = true;
            } else if (action == GLFW.GLFW_RELEASE) {
                KEY_STATES[key] = false;
            }
        }
    }

    public static void onMouseInput(int button, int action) {
        if (!YesSteveModel.isAvailable() || !InputCheckUtil.isInGame()) {
            return;
        }
        if (GLFW.GLFW_MOUSE_BUTTON_1 <= button && button <= GLFW.GLFW_MOUSE_BUTTON_LAST) {
            if (action == GLFW.GLFW_PRESS) {
                MOUSE_STATES[button] = true;
            } else if (action == GLFW.GLFW_RELEASE) {
                MOUSE_STATES[button] = false;
            }
        }
    }
}
