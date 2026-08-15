package com.elfmcys.ysm;

import com.elfmcys.ysm.util.Keep;
import com.elfmcys.ysm.util.NativeLibUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * YSM 主类。Fabric 环境下仅作为静态工具与常量持有者；
 * 初始化入口见 {@code com.elfmcys.ysm.fabric.YsmFabric} 与
 * {@code com.elfmcys.ysm.fabric.YsmFabricClient}。
 */
public class YesSteveModel {
    public static final String MOD_ID = "ysm";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    private YesSteveModel() {
    }

    /**
     * 键位分类只供客户端使用；KeyMapping 是 client-only 类，不能放进
     * YesSteveModel 的静态初始化（公共入口在专用服务器上也会执行，会直接
     * 崩溃）。用内部 holder 延迟到首次访问（只发生在客户端按键注册时）。
     */
    public static net.minecraft.client.KeyMapping.Category keyCategory() {
        return KeyCategoryHolder.CATEGORY;
    }

    private static final class KeyCategoryHolder {
        static final net.minecraft.client.KeyMapping.Category CATEGORY =
                net.minecraft.client.KeyMapping.Category.register(
                        Identifier.fromNamespaceAndPath(MOD_ID, "main"));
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

    public static String getUnavailableWarning() {
        return NativeLibUtil.getUnavailableWarning();
    }

    public static Component getUnavailableMessage() {
        return NativeLibUtil.getUnsupportedMsg();
    }

    public static String getUnavailableMessageString() {
        return NativeLibUtil.getUnsupportedMsgStr();
    }
}
