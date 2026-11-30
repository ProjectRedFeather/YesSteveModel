package com.elfmcys.ysm.format.schema.model;

import com.elfmcys.ysm.buffer.ArrayBuffer;
import com.elfmcys.ysm.format.container.AssetContainerView;
import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.natives.Blake3;
import com.elfmcys.ysm.natives.image.Image;
import com.elfmcys.ysm.format.container.AssetContainerReader;
import mixel.manifest.ManifestOuterClass;
import mixel.manifest.info.InfoOuterClass;
import mixel.manifest.info.PropertiesOuterClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 资产容器 blob 层与「原样搬运」chunk 的往返测试：
 * 图片 blob 必须保留编码与解码后尺寸（高 16 位 + 宽低 16 位），
 * 搬运的 chunk 必须保留源容器的逻辑哈希，manifest 可原样写入。
 */
class AssetFileWriterTest {
    @TempDir
    Path temp;

    @Test
    void writesImageBlobWithEncodingAndDecodeSize() throws Exception {
        var path = temp.resolve("blobs.mxc");
        try (var data = ArrayBuffer.move(new byte[]{9, 8, 7, 6});
             var image = new Image(Image.Format.PNG, 4, 8, data.acquire());
             var writer = new ModelFileWriter();
             var output = FileChannel.open(path, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            assertEquals(1, writer.addImageBlob(image));
            writer.write(output);
        }

        var info = chunkInfo(path, "blob-1");
        assertEquals("PNG", info.encoding());
        assertEquals((4 << 16) | 8, info.decodeSize());
    }

    @Test
    void compressedBlobRecordsDecodedSize() throws Exception {
        var path = temp.resolve("compressed.mxc");
        try (var data = ArrayBuffer.move(new byte[]{1, 2, 3, 4, 5});
             var writer = new ModelFileWriter();
             var output = FileChannel.open(path, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            assertEquals(1, writer.addBlob(data, 16));
            writer.write(output);
        }

        var info = chunkInfo(path, "blob-1");
        assertEquals("zstd", info.encoding());
        assertEquals(5, info.decodeSize());
    }

    @Test
    void storedChunkKeepsSourceHashAndMetadata() throws Exception {
        var source = temp.resolve("source.mxc");
        try (var data = ArrayBuffer.move(new byte[]{7, 7, 7, 7, 7, 7, 7, 7});
             var writer = new ModelFileWriter();
             var output = FileChannel.open(source, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            writer.addBlob(data, 16);
            writer.write(output);
        }
        var original = chunkInfo(source, "blob-1");

        var copy = temp.resolve("copy.mxc");
        try (var stored = ArrayBuffer.move(new byte[]{1, 2, 3});
             var writer = new ModelFileWriter();
             var output = FileChannel.open(copy, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            writer.addStoredChunk(new AssetContainerView.ChunkInfo("copied",
                    original.encoding(), 0, 0, original.decodeSize(), 0, 0,
                    original.alignmentShift(), original.hash()), stored);
            writer.write(output);
        }

        var copied = chunkInfo(copy, "copied");
        assertArrayEquals(original.hash(), copied.hash());
        assertEquals(original.encoding(), copied.encoding());
        assertEquals(original.decodeSize(), copied.decodeSize());
        assertEquals(Blake3.HASH_SIZE, copied.hash().length);
    }

    @Test
    void manifestExactWritesRawBytesAndModelIdProperty() throws Exception {
        var path = temp.resolve("exact.mxc");
        byte[] modelHash = new byte[Blake3.HASH_SIZE];
        Arrays.fill(modelHash, (byte) 3);

        var properties = PropertiesOuterClass.Properties.newInstance();
        properties.setModelId(com.elfmcys.ysm.model.domain.ModelId.of(new Hash256(modelHash)).toString());
        var info = InfoOuterClass.Info.newInstance().setProperties(properties);
        var manifest = ManifestOuterClass.Manifest.newInstance().setInfo(info);
        byte[] raw = manifest.toByteArray();

        try (var logical = ArrayBuffer.move(raw);
             var writer = new ModelFileWriter();
             var output = FileChannel.open(path, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            writer.setManifestExact(manifest, logical);
            writer.write(output);
        }

        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            var view = AssetContainerReader.read(input);
            assertEquals(com.elfmcys.ysm.model.domain.ModelId.of(new Hash256(modelHash)).toString(),
                    view.getSchemaProperty(ModelFileConstant.PROP_MODEL_ID));
            var manifestChunk = view.getChunkInfo(
                    ModelFileConstant.MANIFEST_CHUNK_NAME);
            assertEquals(raw.length, manifestChunk.size());
        }
    }

    private static AssetContainerView.ChunkInfo chunkInfo(Path path, String type)
            throws IOException {
        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            var view = AssetContainerReader.read(input);
            return view.getChunkInfo(type);
        }
    }
}
