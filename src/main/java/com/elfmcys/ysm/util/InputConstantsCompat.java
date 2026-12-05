package com.elfmcys.ysm.util;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * MC 26.3 起游戏窗口/输入后端由 GLFW 换成 SDL3，{@code org.lwjgl.glfw} 整个包已从
 * 运行时移除。YSM 里凡是直接引用 GLFW 常量做键鼠判断的地方都改到这里，
 * 统一走 vanilla {@link InputConstants}。
 *
 * <p>26.3 的 {@code InputConstants} 与旧版有两处关键差异（均已按实际 jar 核实）：
 * <ul>
 *   <li>{@code Type.KEYSYM} 更名为 {@link InputConstants.Type#KEYBOARD}</li>
 *   <li>{@code KEY_Z} 等键位常量现在是 {@code int}，不再是 {@code Key} 对象，
 *       因此<b>不要</b>再调 {@code .getValue()}</li>
 * </ul>
 *
 * <p>另外 SDL3 下数值编码全变（Escape=41、鼠标左右键=1/3），
 * 所以这里一律用具名常量，绝不硬编码数字。
 */
public final class InputConstantsCompat {
    /** SDL 后端鼠标按钮总数（官方说明：由 8 扩展到 48）。 */
    private static final int MOUSE_BUTTON_MAX = 48;

    private InputConstantsCompat() {
    }

    /** 键位类型。26.3 已把 {@code KEYSYM} 更名为 {@code KEYBOARD}。 */
    public static InputConstants.Type keyType() {
        return InputConstants.Type.KEYBOARD;
    }

    /** 未绑定按键。SDL 后端没有 {@code GLFW_KEY_UNKNOWN}，用 vanilla {@link InputConstants#UNKNOWN}。 */
    public static int unknown() {
        return unknownKeyCode();
    }

    // ==== 常用键位（GLFW -> InputConstants，均为 int）====

    public static int keyZ() {
        return InputConstants.KEY_Z;
    }

    public static int keyL() {
        return InputConstants.KEY_L;
    }

    public static int keyY() {
        return InputConstants.KEY_Y;
    }

    public static int keyP() {
        return InputConstants.KEY_P;
    }

    public static int keyB() {
        return InputConstants.KEY_B;
    }

    public static int keySpace() {
        return InputConstants.KEY_SPACE;
    }

    public static int keyEscape() {
        return InputConstants.KEY_ESCAPE;
    }

    public static int keyLeftAlt() {
        return InputConstants.KEY_LALT;
    }

    public static int keyRightAlt() {
        return InputConstants.KEY_RALT;
    }

    public static int keyLeftShift() {
        return InputConstants.KEY_LSHIFT;
    }

    public static int keyRightShift() {
        return InputConstants.KEY_RSHIFT;
    }

    /**
     * 键盘键码上界（替代已移除的 {@code GLFW_KEY_LAST}）。
     * SDL scancode 是位置码，26.3 具名键位最大值实测为 {@code KEY_RGUI} = 231。
     */
    public static int maxKeyCode() {
        return InputConstants.KEY_RGUI;
    }

    /** 未绑定键的键码（{@link InputConstants#UNKNOWN} 的值，用于把未绑定排除在合法范围外）。 */
    public static int unknownKeyCode() {
        return InputConstants.UNKNOWN.getValue();
    }

    /** 键盘键码是否落在 vanilla 可表示的范围内。 */
    public static boolean isValidKey(int keyCode) {
        return keyCode > unknownKeyCode() && keyCode <= maxKeyCode();
    }

    // ==== 鼠标按钮（GLFW -> InputConstants）====

    public static int mouseLeft() {
        return InputConstants.MOUSE_BUTTON_LEFT;
    }

    public static int mouseMiddle() {
        return InputConstants.MOUSE_BUTTON_MIDDLE;
    }

    public static int mouseRight() {
        return InputConstants.MOUSE_BUTTON_RIGHT;
    }

    public static int maxMouseButton() {
        return MOUSE_BUTTON_MAX;
    }

    /** 鼠标按钮是否落在 SDL3 可表示范围内。 */
    public static boolean isValidMouseButton(int button) {
        return button >= mouseLeft() && button <= MOUSE_BUTTON_MAX;
    }

    /**
     * 按键当前是否按下。26.3 移除了 {@code glfwGetKey}，
     * 改用 vanilla {@link InputConstants#isKeyDown(int)}。
     */
    public static boolean isKeyDown(int keyCode) {
        return isValidKey(keyCode) && InputConstants.isKeyDown(keyCode);
    }

    /** 是否按下任一 Alt 键。 */
    public static boolean isAltDown() {
        return isKeyDown(keyLeftAlt()) || isKeyDown(keyRightAlt());
    }

    /** 是否按下任一 Shift 键。 */
    public static boolean isShiftDown() {
        return isKeyDown(keyLeftShift()) || isKeyDown(keyRightShift());
    }
}
