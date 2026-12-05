package com.elfmcys.ysm.util;

import com.elfmcys.ysm.YesSteveModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * 26.3 起 {@code net.minecraft.Util} 移到 {@code net.minecraft.util.Util}，
 * 且 {@code Util.OS#openUri(String)} / {@code openFile(File)} 被移除
 * （{@code Util.OS} 现在只是平台标识枚举）。
 *
 * <p>替代入口是 {@link ConfirmLinkScreen}：原版所有打开外部链接的路径都先弹
 * 安全确认页，确认后才真正调用系统。这里沿用该流程——既不依赖受保护 API
 * （{@code Screen#clickUrlAction} 是 protected），也与原版行为一致。
 */
public final class ExternalLinkUtil {
    private ExternalLinkUtil() {
    }

    /**
     * 打开外部链接（http/https）。先弹原版安全确认页，用户确认后才交给系统。
     *
     * @return 是否成功弹出确认页；链接非法时返回 false
     */
    public static boolean openUri(String uri) {
        URI parsed = parseUri(uri);
        if (parsed == null) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Screen parent = minecraft.gui.screen();
        minecraft.gui.setScreen(new ConfirmLinkScreen(yes -> {
            if (yes) {
                openConfirmed(parsed);
            }
            // 无论确认与否都退回原界面，保持旧版 openUri 直接返回的体验。
            if (parent != null) {
                minecraft.gui.setScreen(parent);
            }
        }, parsed, true));
        return true;
    }

    /**
     * 打开本地文件/文件夹的资源管理器。26.3 没有单独的 openFile 入口，
     * 这里走 {@code file:} URI 的同一套流程。
     */
    public static boolean openFile(File file) {
        return openUri(file.toURI().toString());
    }

    /**
     * 26.3 的 {@code ConfirmLinkScreen} 构造器参数从 {@code String} 改成了 {@link URI}，
     * 这里提供统一转换，非法链接返回 {@code null} 由调用方跳过。
     */
    public static URI parseUri(String uri) {
        if (uri == null || uri.isBlank()) {
            return null;
        }
        try {
            return new URI(uri);
        } catch (URISyntaxException error) {
            return null;
        }
    }

    /**
     * 用户确认后真正交给系统打开。26.3 未暴露统一的 openUri 入口，
     * 这里直接用 AWT Desktop。
     *
     * <p>调用方应已自行完成安全确认（见 {@link #openUri(String)}），
     * 不要在确认回调里再调 {@code openUri}，否则会二次弹窗。
     */
    public static void openConfirmed(URI uri) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop desktop = Desktop.getDesktop();
                if ("file".equalsIgnoreCase(uri.getScheme())) {
                    desktop.open(new File(uri));
                } else {
                    desktop.browse(uri);
                }
                return;
            }
        } catch (Exception error) {
            YesSteveModel.LOGGER.warn("Desktop API unavailable, falling back to shell: {}", uri, error);
        }
        openWithShell(uri);
    }

    /**
     * AWT Desktop 不可用时（headless、远程桌面、受限容器）退回平台命令：
     * Windows 用 explorer / rundll32，macOS 用 open，其它桌面 Linux 用 xdg-open。
     */
    private static void openWithShell(URI uri) {
        var os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        var isFile = "file".equalsIgnoreCase(uri.getScheme());
        var target = isFile ? new File(uri).getAbsolutePath() : uri.toString();
        try {
            ProcessBuilder builder;
            if (os.contains("win")) {
                builder = isFile
                        ? new ProcessBuilder("explorer.exe", target)
                        : new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", target);
            } else if (os.contains("mac")) {
                builder = new ProcessBuilder("open", target);
            } else {
                builder = new ProcessBuilder("xdg-open", target);
            }
            builder.start();
        } catch (Exception error) {
            YesSteveModel.LOGGER.warn("Failed to open external link via shell: {}", uri, error);
        }
    }
}
