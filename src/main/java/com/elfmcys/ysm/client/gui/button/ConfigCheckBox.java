package com.elfmcys.ysm.client.gui.button;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ConfigCheckBox {
    private ConfigCheckBox() {
    }

    public static Checkbox create(int x, int y, String key, ModConfigSpec.BooleanValue configSpec, Font font) {
        return Checkbox.builder(Component.translatable("gui.yes_steve_model.config." + key), font)
                .pos(x, y)
                .maxWidth(400)
                .selected(configSpec.get())
                .onValueChange((checkbox, selected) -> configSpec.set(selected))
                .build();
    }
}
