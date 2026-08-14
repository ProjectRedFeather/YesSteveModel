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
import com.elfmcys.ysm.util.InputCheckUtil;

/**
 * 客户端初始化与注册（YsmFabricClient 入口调用），替代 NeoForge 的
 * FMLClientSetupEvent / RegisterKeyMappingsEvent / RegisterGuiLayersEvent。
 */
public class ClientSetupEvent {
    private ClientSetupEvent() {
    }

    public static void onClientSetup() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }

        AnimationRegister.registerAnimationState();

        IrisCompat.init();

        // Model render target data is now owned by the Java model service.
        PlayerLocator.init();
        ClientModelService.start();
    }

    public static void onRegisterKeyMappings() {
        InputCheckUtil.configure(PlayerModelScreenKey.PLAYER_MODEL_KEY, InputCheckUtil.Modifier.ALT);
        PlayerModelScreenKey.register();

        if (!YesSteveModel.isAvailable()) {
            return;
        }

        InputCheckUtil.configure(AnimationRouletteKey.ANIMATION_ROULETTE_KEY, InputCheckUtil.Modifier.NONE);
        InputCheckUtil.configure(AnimationRouletteKey.LOCK_ROULETTE_KEY, InputCheckUtil.Modifier.ALT);
        InputCheckUtil.configure(DebugAnimationKey.DEBUG_ANIMATION_KEY, InputCheckUtil.Modifier.ALT);
        InputCheckUtil.configure(ExtraPlayerConfigKey.EXTRA_PLAYER_RENDER_KEY, InputCheckUtil.Modifier.ALT);
        AnimationRouletteKey.register();
        DebugAnimationKey.register();
        ExtraPlayerConfigKey.register();
        ExtraAnimationKey.register();
        PlayerMoveEvent.register();
    }

    public static void onRegisterGuiOverlays() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        DebugAnimationScreen.register();
        new ExtraPlayerScreen().register();
        new LoadingStateScreen().register();
    }
}
