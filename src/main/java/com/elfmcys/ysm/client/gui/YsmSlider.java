package com.elfmcys.ysm.client.gui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/**
 * 基于 vanilla AbstractSliderButton 的滑条，替代 NeoForge ExtendedSlider。
 * 支持 prefix / suffix / min / max / 小数位显示。
 */
public class YsmSlider extends AbstractSliderButton {
    private final double min;
    private final double max;
    private final int decimals;
    private final Component prefix;
    private final Component suffix;

    public YsmSlider(int x, int y, int width, int height, Component prefix, Component suffix,
                     double min, double max, double currentValue, int decimals) {
        super(x, y, width, height, Component.empty(), 0.0);
        this.min = min;
        this.max = max;
        this.prefix = prefix;
        this.suffix = suffix;
        this.decimals = decimals;
        setValue((currentValue - min) / (max - min));
        updateMessage();
    }

    public double getValue() {
        return min + (max - min) * this.value;
    }

    /**
     * 仅刷新显示值，不触发 {@link #applyValue()}（避免把观察到的值回写给 Molang）。
     */
    public void setDisplayedValue(double value) {
        var normalized = max == min ? 0.0 : (value - min) / (max - min);
        setValue(Math.max(0.0, Math.min(1.0, normalized)));
        updateMessage();
    }

    protected String getValueString() {
        return String.format(java.util.Locale.ROOT, "%." + decimals + "f", getValue());
    }

    @Override
    protected void updateMessage() {
        var text = new StringBuilder();
        if (prefix != null) {
            text.append(prefix.getString());
        }
        text.append(getValueString());
        if (suffix != null) {
            text.append(suffix.getString());
        }
        setMessage(Component.literal(text.toString()));
    }

    @Override
    protected void applyValue() {
    }
}
