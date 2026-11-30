package com.elfmcys.ysm.format.schema.model;

import com.elfmcys.ysm.buffer.BufferType;
import com.elfmcys.ysm.buffer.ArrayBuffer;
import com.elfmcys.ysm.format.container.AssetContainerReader;
import com.elfmcys.ysm.format.container.AssetContainerView;
import com.elfmcys.ysm.format.container.InlineChunkReader;
import com.elfmcys.ysm.format.schema.file.AssetFileView;
import com.elfmcys.ysm.format.schema.file.ChunkDataSource;
import com.elfmcys.ysm.format.schema.model.views.CommonAssetView;
import com.elfmcys.ysm.format.schema.model.views.ModelInfoView;
import com.elfmcys.ysm.format.schema.model.views.RenderTargetView;
import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.model.domain.RenderTargetIds;
import com.elfmcys.ysm.natives.image.Image;
import com.elfmcys.ysm.natives.image.ImageSource;
import mixel.manifest.ManifestOuterClass;
import mixel.manifest.asset.RenderTargetOuterClass;
import mixel.manifest.info.InfoOuterClass;
import com.elfmcys.ysm.task.TaskContext;
import com.elfmcys.ysm.util.ProtoBytes;
import com.elfmcys.ysm.util.ProtoUtil;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.jetbrains.annotations.Nullable;
import us.hebi.quickbuf.ProtoSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.UnsupportedEncodingException;
import java.nio.channels.SeekableByteChannel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public class ModelFileView {
    private final boolean supported;

    private final AssetFileView fileView;
    private final ModelInfoView metadataView;
    private final List<RenderTargetView> renderTargets;
    private final Map<String, RenderTargetView> renderTargetsById;
    private final CommonAssetView commonView;
    private final ManifestOuterClass.Manifest manifest;
    private volatile byte[] manifestBytes;
    private final InfoOuterClass.PreviewSource thumbnailPreviewSource;

    public ModelFileView(SeekableByteChannel file) throws IOException {
        this(AssetContainerReader.read(file), file);
    }

    private ModelFileView(AssetContainerView assetView, SeekableByteChannel file) throws IOException {
        this(assetView, readManifest(assetView, file));
    }

    private ModelFileView(AssetContainerView assetView, ManifestData manifestData) throws IOException {
        if (!ModelFileConstant.SCHEMA_ID.equals(assetView.getSchema())) {
            throw new IOException("Schema ID mismatch: " + assetView.getSchema());
        }

        var vendor = Objects.requireNonNull(assetView.getSchemaProperty(
                ModelFileConstant.PROP_VENDOR), "Vendor property not found");
        var version = new DefaultArtifactVersion(Objects.requireNonNull(assetView.getSchemaProperty(
                ModelFileConstant.PROP_VERSION), "Version property not found"));
        if (!version.equals(ModelFileConstant.CURRENT_VERSION)) {
            var compatible = version.equals(ModelFileConstant.UPSTREAM_VERSION)
                    && hasAlignedManifestLayout(
                    assetView.getSchemaProperty(ModelFileConstant.PROP_MODEL_ID),
                    manifestData.manifest());
            if (!compatible) {
                throw new UnsupportedEncodingException(String.format("Unsupported model version: \"%s\". Exported by \"%s\"",
                        version, vendor));
            }
        }
        supported = true;

        if (!assetView.isAcceptedVersion()) {
            throw new UnsupportedEncodingException(String.format("Unsupported asset container version: \"%s\". Exported by \"%s\"",
                    version, vendor));
        }

        this.manifest = manifestData.manifest();
        this.manifestBytes = manifestData.bytes();
        this.thumbnailPreviewSource = thumbnailSource(manifest.getInfo());

        this.fileView = new AssetFileView(assetView);
        metadataView = new ModelInfoView(manifest.getInfo(), this.fileView);
        commonView = new CommonAssetView(manifest.getCommonAssets(), this.fileView);
        validateThumbnailSource(thumbnailPreviewSource,
                assetView.getChunkInfo(ModelFileConstant.THUMB_BUTTON_CHUNK_NAME) != null);
        validatePlayerRenderTarget(manifest);
        var targets = new ArrayList<RenderTargetView>(manifest.getRenderTargets().length());
        var byId = new LinkedHashMap<String, RenderTargetView>();
        for (var target : manifest.getRenderTargets()) {
            var view = new RenderTargetView(this.fileView, target);
            if (view.id().isBlank() || byId.putIfAbsent(view.id(), view) != null) {
                throw new IOException("Duplicate or empty render target id: " + view.id());
            }
            if (view.kind() == RenderTargetOuterClass.RenderTargetKind.RENDER_TARGET_KIND_UNSPECIFIED) {
                throw new IOException("Render target has no kind: " + view.id());
            }
            if (view.getTextureNames().isEmpty()) {
                throw new IOException("Render target has no textures: " + view.id());
            }
            targets.add(view);
        }
        renderTargets = List.copyOf(targets);
        renderTargetsById = Map.copyOf(byId);
    }

    /**
     * Decides whether a manifest that claims the upstream schema version really uses the aligned
     * field layout.
     *
     * <p>Before the realignment this mod wrote {@code Info.properties} at field 4 while upstream
     * writes it at field 2, and both files call themselves {@code 0.1.0-unstable}. Comparing version
     * strings therefore cannot tell them apart: an old local cache must not be parsed with the new
     * numbering. The container property {@code PROP_MODEL_ID} is written from the model hash by both
     * generations, so requiring the decoded {@code Properties.model_id} to be 32 bytes and to equal
     * that property is a structural proof. An old-layout manifest decodes field 2 as something else
     * entirely (its bytes were a settings/metadata message), so the hash never matches.</p>
     */
    static boolean hasAlignedManifestLayout(@Nullable String containerModelId,
                                            ManifestOuterClass.Manifest manifest) {
        if (containerModelId == null || containerModelId.isEmpty()
                || !manifest.hasInfo() || !manifest.getInfo().hasProperties()) {
            return false;
        }
        var idText = manifest.getInfo().getProperties().getModelId().toString();
        if (idText.isEmpty()) {
            return false;
        }
        try {
            var id = ModelId.parse(idText);
            if (!id.isHashForm()) {
                return false;
            }
            return id.toString().equals(normalizeModelIdProperty(containerModelId));
        } catch (IllegalArgumentException invalid) {
            // 旧的二进制 model_id 解不成规范字符串，说明不是对齐布局。
            return false;
        }
    }

    /** Accepts both {@code hash:<hex>} and the bare hex form used by older writers. */
    private static String normalizeModelIdProperty(String value) {
        return value.startsWith(ModelId.HASH_PREFIX) ? value : ModelId.HASH_PREFIX + value;
    }

    static void validatePlayerRenderTarget(ManifestOuterClass.Manifest manifest) throws IOException {
        if (!manifest.hasRenderTargets()) {
            throw new IOException("Model contains no player render target");
        }
        var found = false;
        for (var target : manifest.getRenderTargets()) {
            var targetId = target.hasTargetId() ? target.getTargetId() : "";
            var kind = target.hasKind()
                    ? target.getKind()
                    : RenderTargetOuterClass.RenderTargetKind.RENDER_TARGET_KIND_UNSPECIFIED;
            if (targetId.equals(RenderTargetIds.PLAYER)) {
                if (kind != RenderTargetOuterClass.RenderTargetKind.RENDER_TARGET_KIND_PLAYER) {
                    throw new IOException("Player render target has invalid kind: " + kind);
                }
                found = true;
            } else if (kind == RenderTargetOuterClass.RenderTargetKind.RENDER_TARGET_KIND_PLAYER) {
                throw new IOException("Player render target has invalid id: " + targetId);
            }
        }
        if (!found) {
            throw new IOException("Model contains no player render target");
        }
    }

    static void validateThumbnailSource(InfoOuterClass.PreviewSource source, boolean hasThumbnail) throws IOException {
        if (source == null) {
            throw new IOException("Thumbnail has an unknown preview source");
        }
        if (source == InfoOuterClass.PreviewSource.PREVIEW_SOURCE_UNSPECIFIED) {
            if (hasThumbnail) {
                throw new IOException("Thumbnail chunk has no preview source");
            }
        } else if (!hasThumbnail) {
            throw new IOException("Thumbnail preview source has no thumbnail chunk: " + source);
        }
    }

    static InfoOuterClass.PreviewSource thumbnailSource(InfoOuterClass.Info info) {
        return info.hasThumbnailSource()
                ? info.getThumbnailSource()
                : InfoOuterClass.PreviewSource.PREVIEW_SOURCE_UNSPECIFIED;
    }

    public static ModelFileView readMetadata(byte[] containerPreamble, byte[] manifestBytes) {
        try {
            var assetView = AssetContainerReader.readPreamble(containerPreamble);
            var manifest = ManifestOuterClass.Manifest.parseFrom(ProtoSource.newInstance(manifestBytes));
            return new ModelFileView(assetView, new ManifestData(manifest, manifestBytes));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ManifestData readManifest(AssetContainerView assetView, SeekableByteChannel file) throws IOException {
        var chunk = assetView.getChunkInfo(ModelFileConstant.MANIFEST_CHUNK_NAME);
        if (chunk == null) {
            throw new IOException("No manifest data found");
        }
        try (var data = InlineChunkReader.readPayload(file, chunk, BufferType.ARRAY)) {
            if (data.size() == 0) {
                throw new IOException("No manifest data found");
            }
            if (!(data instanceof ArrayBuffer arrayBuffer)) {
                throw new IOException("Model manifest is not array-backed");
            }
            var manifest = ManifestOuterClass.Manifest.parseFrom(ProtoUtil.source(arrayBuffer));
            var bytes = new byte[arrayBuffer.size()];
            System.arraycopy(arrayBuffer.array(), arrayBuffer.arrayOffset(), bytes, 0, bytes.length);
            return new ManifestData(manifest, bytes);
        }
    }

    public boolean supported() {
        return supported;
    }

    public AssetFileView getFileView() {
        return fileView;
    }

    public CompletableFuture<@Nullable Image> readThumbnail(TaskContext ctx, ChunkDataSource source) {
        return fileView.readImageChunk(ctx, source, ModelFileConstant.THUMB_BUTTON_CHUNK_NAME);
    }

    public @Nullable ImageSource thumbnailSource(ChunkDataSource source) throws IOException {
        return fileView.imageChunkSource(source, ModelFileConstant.THUMB_BUTTON_CHUNK_NAME);
    }

    public InfoOuterClass.PreviewSource getThumbnailPreviewSource() {
        return thumbnailPreviewSource;
    }

    public CompletableFuture<@Nullable Image> readIcon(TaskContext ctx, ChunkDataSource source) {
        return fileView.readImageChunk(ctx, source, ModelFileConstant.THUMB_ICON_CHUNK_NAME);
    }

    public @Nullable ImageSource iconSource(ChunkDataSource source) throws IOException {
        return fileView.imageChunkSource(source, ModelFileConstant.THUMB_ICON_CHUNK_NAME);
    }

    public ModelInfoView getMetadata() {
        return metadataView;
    }

    public List<RenderTargetView> getRenderTargets() {
        return renderTargets;
    }

    public @Nullable RenderTargetView getRenderTarget(String targetId) {
        return renderTargetsById.get(targetId);
    }

    public RenderTargetView requireRenderTarget(String targetId) {
        var target = getRenderTarget(targetId);
        if (target == null) {
            throw new IllegalArgumentException("Model contains no render target: " + targetId);
        }
        return target;
    }

    public RenderTargetView getPlayer() {
        return requireRenderTarget(RenderTargetIds.PLAYER);
    }

    public CommonAssetView getCommon() {
        return commonView;
    }

    public ManifestOuterClass.Manifest getManifest() {
        return manifest;
    }

    public byte[] getManifestBytes() {
        return manifestBytes.clone();
    }

    /** Drops the encoded manifest after intrinsic assets have been fully materialized. */
    public void discardManifestBytes() {
        manifestBytes = new byte[0];
    }

    public Hash256 getModelHash() throws IOException {
        var properties = manifest.getInfo().getProperties();
        if (!properties.hasModelId()) {
            throw new IOException("Manifest contains no valid full model hash");
        }
        try {
            return ModelId.parse(properties.getModelId().toString()).hash()
                    .orElseThrow(() -> new IOException("Manifest model id is not a content hash"));
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Manifest contains no valid full model hash", invalid);
        }
    }

    private record ManifestData(ManifestOuterClass.Manifest manifest, byte[] bytes) {
    }
}
