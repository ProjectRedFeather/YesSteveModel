package com.elfmcys.ysm;

import com.elfmcys.ysm.config.ClientConfig;
import com.elfmcys.ysm.config.ServerConfig;
import com.elfmcys.ysm.init.ModAttachments;
import com.elfmcys.ysm.init.ModSounds;
import com.elfmcys.ysm.util.Keep;
import com.elfmcys.ysm.util.NativeLibUtil;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

@Mod(YesSteveModel.MOD_ID)
@SuppressWarnings("removal")
public class YesSteveModel {
    public static final String MOD_ID = "ysm";
    public static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
    public static ModContainer MOD;
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public YesSteveModel(ModContainer modContainer, IEventBus modEventBus) throws IOException {
        MOD = modContainer;
        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        NativeLibUtil.load();
        if (!NativeLibUtil.isAvailable()) {
            LOGGER.error(getUnavailableMessageString());
            return;
        }

        initConfig(modEventBus);
    }

    private static void initConfig(IEventBus modEventBus) {
        var deprecatedFile = FMLPaths.CONFIGDIR.get().resolve(MOD_ID + "-common.toml").toFile();
        if (deprecatedFile.isFile()) {
            var newFile = FMLPaths.CONFIGDIR.get().resolve(MOD_ID + "-client.toml").toFile();
            if (!newFile.isFile()) {
                deprecatedFile.renameTo(newFile);
            } else {
                deprecatedFile.delete();
            }
        }
        MOD.registerConfig(ModConfig.Type.CLIENT, ClientConfig.init());
        MOD.registerConfig(ModConfig.Type.SERVER, ServerConfig.init());
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            ModSounds.SOUNDS.register(modEventBus);
        }
    }

    @Keep
    public static boolean isAvailable() {
        return NativeLibUtil.isAvailable();
    }

    public static boolean isMobilePlatform() {
        return NativeLibUtil.isMobilePlatform();
    }

    public static void sendUnavailableMessage() {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendSystemMessage(getUnavailableMessage());
        }
    }

    public static ModLoadingIssue getUnavailableWarning() {
        return NativeLibUtil.getUnavailableWarning();
    }

    public static Component getUnavailableMessage() {
        return NativeLibUtil.getUnsupportedMsg();
    }

    public static String getUnavailableMessageString() {
        return NativeLibUtil.getUnsupportedMsgStr();
    }
}