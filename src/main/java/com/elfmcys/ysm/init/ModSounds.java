package com.elfmcys.ysm.init;

import com.elfmcys.ysm.YesSteveModel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public class ModSounds {
    public static final SoundEvent CUSTOM = registerSound("custom");

    private ModSounds() {
    }

    public static void init() {
        // 静态初始化已注册所有音效，此方法仅保证类加载
    }

    private static SoundEvent registerSound(String name) {
        var ev = SoundEvent.createFixedRangeEvent(Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, name), 16.0F);
        net.minecraft.core.Registry.register(BuiltInRegistries.SOUND_EVENT,
                Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, name), ev);
        return ev;
    }
}
