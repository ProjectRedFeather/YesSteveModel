package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.fabric.FabricEnv;
import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.List;

public final class ModelCatalogSources {
    private ModelCatalogSources() {
    }

    public static List<ModelCatalogSource> sources() {
        var reloadable = reloadableSources();
        return List.of(builtin(), reloadable.get(0), reloadable.get(1));
    }

    private static Path builtinPath(String relativePath) {
        var contents = FabricLoader.getInstance().getModContainer(YesSteveModel.MOD_ID)
                .orElseThrow(() -> new IllegalStateException("Missing mod container: " + YesSteveModel.MOD_ID))
                .getOrigin().getPaths();
        for (var root : contents) {
            try {
                if (java.nio.file.Files.isRegularFile(root)) {
                    // root 是 jar 文件本体，需要当作 zip 文件系统打开
                    var fs = java.nio.file.FileSystems.newFileSystem(root, (ClassLoader) null);
                    var resolved = fs.getPath("/" + relativePath);
                    if (java.nio.file.Files.exists(resolved)) {
                        return resolved;
                    }
                } else {
                    // 开发环境，root 本身就是目录
                    var resolved = root.resolve(relativePath);
                    if (java.nio.file.Files.exists(resolved)) {
                        return resolved;
                    }
                }
            } catch (java.io.IOException e) {
                LogUtils.getLogger().error("Failed to open content root {} as filesystem", root, e);
            }
        }
        throw new IllegalStateException("Missing builtin resource: " + relativePath);
    }

    public static ModelCatalogSource builtin() {
        var builtin = builtinPath("assets/" + YesSteveModel.MOD_ID + "/builtin");
        return new ModelCatalogSource(CatalogRootKind.BUILTIN, builtin, false);
    }

    public static Path builtinIndex() {
        return builtinPath("assets/" + YesSteveModel.MOD_ID + "/builtin-index.json");
    }

    public static List<ModelCatalogSource> reloadableSources() {
        var modelRoot = FabricEnv.gameDir().resolve(YesSteveModel.MOD_ID);
        return List.of(
                new ModelCatalogSource(CatalogRootKind.CUSTOM, modelRoot.resolve("custom"), true),
                new ModelCatalogSource(CatalogRootKind.AUTH, modelRoot.resolve("auth"), true));
    }

    public static Path customPath() {
        return FabricEnv.gameDir().resolve(YesSteveModel.MOD_ID).resolve("custom");
    }
}
