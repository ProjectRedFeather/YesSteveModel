package com.elfmcys.ysm.format.schema.model;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.buffer.UniBuffer;
import com.elfmcys.ysm.format.schema.file.AssetFileWriter;
import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.natives.image.Image;
import com.elfmcys.ysm.util.ProtoBytes;
import mixel.manifest.ManifestOuterClass;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.util.Objects;

public class ModelFileWriter extends AssetFileWriter {
    public ModelFileWriter() {
        setSchemaId(ModelFileConstant.SCHEMA_ID);
        setProperty(ModelFileConstant.PROP_VERSION, ModelFileConstant.CURRENT_VERSION.toString());
        var container = FabricLoader.getInstance().getModContainer(YesSteveModel.MOD_ID);
        if (container.isPresent()) {
            var metadata = container.get().getMetadata();
            // Fabric 没有 mod 代码签名指纹的概念，沿用 "(unsigned)" 占位
            setProperty(ModelFileConstant.PROP_VENDOR, String.format("%s %s %s",
                    metadata.getId(),
                    metadata.getVersion().getFriendlyString(),
                    "(unsigned)"));
        } else {
            setProperty(ModelFileConstant.PROP_VENDOR, "dev");
        }
    }

    public void setManifest(ManifestOuterClass.Manifest manifest) throws IOException {
        setManifestProperties(manifest);
        addProtoChunk(ModelFileConstant.MANIFEST_CHUNK_NAME, manifest, 0);
    }

    /**
     * 原样写入 manifest 逻辑字节（不重新序列化），用于保留旧模型 manifest 的原始字节。
     */
    public void setManifestExact(ManifestOuterClass.Manifest manifest,
                                 UniBuffer logicalBytes) throws IOException {
        setManifestProperties(manifest);
        addRawChunk(ModelFileConstant.MANIFEST_CHUNK_NAME,
                Objects.requireNonNull(logicalBytes, "logicalBytes"), 0);
    }

    private void setManifestProperties(ManifestOuterClass.Manifest manifest) throws IOException {
        if (manifest.hasInfo() && manifest.getInfo().hasProperties()) {
            // 本地 schema 里模型哈希字段叫 hash_id（上游改名为 model_id，语义相同）
            var modelId = manifest.getInfo().getProperties().getModelId();
            if (modelId.length() == Hash256.SIZE) {
                setProperty(ModelFileConstant.PROP_MODEL_ID,
                        new Hash256(ProtoBytes.copy(modelId)).toString());
            }
        }
        generateSummary(manifest);
    }

    private void generateSummary(ManifestOuterClass.Manifest manifest) {
        if (manifest.hasInfo() && manifest.getInfo().hasMetadata()
                && manifest.getInfo().getMetadata().hasName()) {
            setSummary(manifest.getInfo().getMetadata().getName());
        } else {
            setSummary("");
        }
    }

    public void setThumbnail(Image img) {
        addImage(ModelFileConstant.THUMB_BUTTON_CHUNK_NAME, img);
    }

    public void setIcon(Image img) {
        addImage(ModelFileConstant.THUMB_ICON_CHUNK_NAME, img);
    }
}
