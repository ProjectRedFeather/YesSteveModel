package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.animation.AnimationRegister;
import com.elfmcys.ysm.client.compat.IrisCompat;
import com.elfmcys.ysm.client.gui.overlay.DebugAnimationScreen;
import com.elfmcys.ysm.client.gui.overlay.ExtraPlayerScreen;
import com.elfmcys.ysm.client.gui.overlay.LoadingStateScreen;
import com.elfmcys.ysm.client.input.AnimationRouletteKey;
import com.elfmcys.ysm.client.input.DebugAnimationKey;
import com.elfmcys.ysm.client.input.ExtraAnimationKey;
import com.elfmcys.ysm.client.input.ExtraPlayerConfigKey;
import com.elfmcys.ysm.client.input.PlayerModelScreenKey;
import com.elfmcys.ysm.client.model.PlayerLocator;
import com.elfmcys.ysm.client.model.ClientModelService;
import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.util.InputCheckUtil;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(value = Dist.CLIENT)
public class ClientSetupEvent {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }

        AnimationRegister.registerAnimationState();

        event.enqueueWork(() -> {
            IrisCompat.init();

            // Model render target data is now owned by the Java model service.
            PlayerLocator.init();
            ClientModelService.start();
        });
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(YesSteveModel.KEY_CATEGORY);
        InputCheckUtil.configure(PlayerModelScreenKey.PLAYER_MODEL_KEY, KeyModifier.ALT);
        event.register(PlayerModelScreenKey.PLAYER_MODEL_KEY);

        if (!YesSteveModel.isAvailable()) {
            return;
        }

        InputCheckUtil.configure(AnimationRouletteKey.ANIMATION_ROULETTE_KEY, KeyModifier.NONE);
        InputCheckUtil.configure(AnimationRouletteKey.LOCK_ROULETTE_KEY, KeyModifier.ALT);
        InputCheckUtil.configure(DebugAnimationKey.DEBUG_ANIMATION_KEY, KeyModifier.ALT);
        InputCheckUtil.configure(ExtraPlayerConfigKey.EXTRA_PLAYER_RENDER_KEY, KeyModifier.ALT);
        event.register(AnimationRouletteKey.ANIMATION_ROULETTE_KEY);
        event.register(AnimationRouletteKey.LOCK_ROULETTE_KEY);
        event.register(DebugAnimationKey.DEBUG_ANIMATION_KEY);
        event.register(ExtraPlayerConfigKey.EXTRA_PLAYER_RENDER_KEY);
        ExtraAnimationKey.registerKeyBinding(event);
    }

    @SubscribeEvent
    public static void onRegisterGuiOverlays(RegisterGuiLayersEvent event) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        event.registerAboveAll(Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "ysm_debug_info"), DebugAnimationScreen.getGuiOverlay());
        event.registerAboveAll(Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "ysm_extra_player"), new ExtraPlayerScreen());
        event.registerAboveAll(Identifier.fromNamespaceAndPath(YesSteveModel.MOD_ID, "ysm_loading_state"), new LoadingStateScreen());
    }

}
