package com.elfmcys.ysm.model.importer;

import com.elfmcys.ysm.format.legacy.LegacyYsmHeader;
import com.elfmcys.ysm.natives.legacy.LegacyModelImporter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;

/**
 * V3（加密 .ysm）模型的导入入口：解密与解包在原生侧完成，这里负责把
 * {@link LegacyModelImporter} 产出的容器交给上层。
 */
public final class LegacyImporter {
    /**
     * 转换产物缓存键的一部分；v3 导入从「不可用」变成「可用」后必须变化，
     * 否则旧的（当时必然失败的）转换结果会被复用。
     */
    public static final String PROFILE_VERSION = "0.1.0-unstable:v3";

    private final LegacyModelImporter importer = new LegacyModelImporter();

    public boolean recognizes(Path source) {
        if (!source.getFileName().toString().toLowerCase(java.util.Locale.ROOT)
                .endsWith(".ysm")) {
            return false;
        }
        try {
            return LegacyYsmHeader.probe(source) == LegacyYsmHeader.Version.V3_ENCRYPTED;
        } catch (IOException error) {
            throw new UncheckedIOException("Invalid .ysm source header", error);
        }
    }

    public Path importModel(Path source, Path outputDirectory) throws IOException {
        return importer.stage(source, outputDirectory).stagedContainer();
    }
}
