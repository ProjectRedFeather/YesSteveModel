package com.elfmcys.ysm.format.schema.model;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.RenderTargetIds;
import mixel.manifest.ManifestOuterClass;
import mixel.manifest.asset.RenderTargetOuterClass;
import mixel.manifest.asset.Texture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Upstream stamps its model containers {@code 0.1.0-unstable} while this mod stamps
 * {@code 0.2.0-unstable}. The manifest field layout is identical now, so upstream files should
 * open — but the files this mod wrote <em>before</em> the realignment also call themselves 0.1.0
 * and use a different numbering, so they must still be rejected instead of misparsed.
 */
class UpstreamContainerCompatTest {
    @TempDir
    Path temp;

    @Test
    void currentVersionStillReads() throws IOException {
        var path = temp.resolve("current.mxc");
        writeModel(path, ModelFileConstant.CURRENT_VERSION.toString(), manifest(modelId(7), true));

        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            var view = new ModelFileView(input);
            assertTrue(view.supported());
            assertNotNull(view.getRenderTarget(RenderTargetIds.PLAYER));
        }
    }

    @Test
    void upstreamStampedFileWithAlignedManifestReads() throws IOException {
        var path = temp.resolve("upstream.mxc");
        writeModel(path, ModelFileConstant.UPSTREAM_VERSION.toString(), manifest(modelId(9), true));

        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            var view = new ModelFileView(input);
            assertTrue(view.supported(), "an upstream-stamped file with the aligned layout must open");
        }
    }

    @Test
    void preRealignmentLayoutIsRejectedInsteadOfMisparsed() throws IOException {
        var path = temp.resolve("old-local.mxc");
        // Old local files put Info.properties at field 4, so the new reader sees no properties at
        // all. They must be refused, not decoded with the new numbering.
        writeModel(path, ModelFileConstant.UPSTREAM_VERSION.toString(), manifest(modelId(3), false));

        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            assertThrows(java.io.UnsupportedEncodingException.class, () -> new ModelFileView(input));
        }
    }

    @Test
    void mismatchedModelIdIsRejected() throws IOException {
        var path = temp.resolve("mismatch.mxc");
        // A foreign manifest whose model id does not match the container property is not proof of
        // the aligned layout either.
        var manifest = manifest(modelId(5), true);
        writeModel(path, ModelFileConstant.UPSTREAM_VERSION.toString(), manifest, "0".repeat(64));

        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            assertThrows(java.io.UnsupportedEncodingException.class, () -> new ModelFileView(input));
        }
    }


    private static byte[] modelId(int fill) {
        var id = new byte[Hash256.SIZE];
        Arrays.fill(id, (byte) fill);
        return id;
    }

    private static ManifestOuterClass.Manifest manifest(byte[] modelId, boolean withProperties) {
        var manifest = ManifestOuterClass.Manifest.newInstance();
        var info = manifest.getMutableInfo();
        if (withProperties) {
            info.getMutableProperties().setModelId(com.elfmcys.ysm.model.domain.ModelId.of(new Hash256(modelId)).toString());
        }
        info.getMutableMetadata().setName("compat-test");
        var target = RenderTargetOuterClass.RenderTarget.newInstance()
                .setTargetId(RenderTargetIds.PLAYER)
                .setKind(RenderTargetOuterClass.RenderTargetKind.RENDER_TARGET_KIND_PLAYER);
        target.addTextures(RenderTargetOuterClass.RenderTarget.TexturesEntry.newInstance()
                .setKey("default")
                .setValue(Texture.PBRTextureSet.newInstance()));
        manifest.addRenderTargets(target);
        return manifest;
    }

    private static void writeModel(Path path, String schemaVersion,
                                   ManifestOuterClass.Manifest manifest) throws IOException {
        writeModel(path, schemaVersion, manifest, null);
    }

    private static void writeModel(Path path, String schemaVersion,
                                   ManifestOuterClass.Manifest manifest,
                                   String forcedModelIdProperty) throws IOException {
        try (var writer = new TestWriter();
             var output = FileChannel.open(path, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            writer.schemaVersion(schemaVersion);
            writer.setManifest(manifest);
            if (forcedModelIdProperty != null) {
                writer.modelIdProperty(forcedModelIdProperty);
            }
            writer.write(output);
        } catch (UncheckedIOException e) {
            throw e;
        }
    }

    /** Exposes the protected property setters so a test can stamp another producer's version. */
    private static final class TestWriter extends ModelFileWriter {
        void schemaVersion(String version) {
            setProperty(ModelFileConstant.PROP_VERSION, version);
        }

        void modelIdProperty(String value) {
            setProperty(ModelFileConstant.PROP_MODEL_ID, value);
        }
    }
}
