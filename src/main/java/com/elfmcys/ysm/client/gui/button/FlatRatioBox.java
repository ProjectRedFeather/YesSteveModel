package com.elfmcys.ysm.client.gui.button;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public class FlatRatioBox extends AbstractWidget implements IConfigFormsButton {
    private final int maxHeight;

    public FlatRatioBox(int pX, int pY, int maxHeight, Component component) {
        super(pX, pY, 115, 15, component);
        this.maxHeight = maxHeight;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int pMouseX, int pMouseY, float pPartialTick) {
        graphics.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + maxHeight, 0xef_434242);
        graphics.centeredText(Minecraft.getInstance().font, getMessage(), this.getX() + this.getWidth() / 2, this.getY() + 3, 0xFFFFFFFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
