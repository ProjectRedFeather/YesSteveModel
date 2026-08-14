package com.elfmcys.ysm.client.event;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.capability.ClientAnimatableCache;
import com.elfmcys.ysm.network.NetworkHandler;
import com.elfmcys.ysm.network.forge.ClientProtocolGateway;
import com.elfmcys.ysm.util.InputCheckUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;

import static com.elfmcys.ysm.client.input.AnimationRouletteKey.LOCK_ROULETTE_KEY;

public class PlayerMoveEvent {
    private static boolean LOCK_EXTRA_ANIMATION = false;

    private PlayerMoveEvent() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick());
    }

    /** 由 AnimationRouletteKey 的轮询或按键处理调用（原 InputEvent.Key）。 */
    public static void onLockKeyPress() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        LOCK_EXTRA_ANIMATION = !LOCK_EXTRA_ANIMATION;
    }

    /**
     * 改用 ClientTickEvent 监听按键状态，避免与其他模组（如 Touch Controller） 冲突时漏判按键。
     */
    public static void onClientTick() {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if (InputCheckUtil.consumeClick(LOCK_ROULETTE_KEY)) {
            LOCK_EXTRA_ANIMATION = !LOCK_EXTRA_ANIMATION;
        }
        if (LOCK_EXTRA_ANIMATION) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && isMoveKey(player)) {
            var cap = ClientAnimatableCache.getOrCreate(player);
            if (cap.isPlayingExtraAnimation()) {
                cap.stopExtraAnimation();
                if (NetworkHandler.isRemoteChannelPresent()) {
                    ClientProtocolGateway.stopSelfAnimation();
                }
            }
        }
    }

    public static boolean isMoveKey(LocalPlayer player) {
        ClientInput input = player.input;
        return input != null && (input.getMoveVector().lengthSquared() > 1.0E-10F
               || input.keyPresses.jump() || input.keyPresses.shift());
    }

    public static void switchLock() {
        LOCK_EXTRA_ANIMATION = !LOCK_EXTRA_ANIMATION;
    }

    public static boolean isLocked() {
        return LOCK_EXTRA_ANIMATION;
    }
}
