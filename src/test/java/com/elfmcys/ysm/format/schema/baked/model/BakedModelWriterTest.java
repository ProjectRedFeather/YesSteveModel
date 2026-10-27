package com.elfmcys.ysm.format.schema.baked.model;

import com.elfmcys.ysm.buffer.ArrayBuffer;
import com.elfmcys.ysm.natives.Blake3;
import mixel.asset.model.data.GeoModelOuterClass;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * baked model 容器格式的往返测试：manifest 必须能存下完整 {@code GeoModel}（含 cubes），
 * 读取侧用 buffer-backed view 还原，bake hash 走 {@code bake_hash} chunk。
 * <p>
 * 对应上游 {@code origin/dev/1.20} 的同名测试，只把 proto 构造换成 quickbuf。
 */
class BakedModelWriterTest {
    @TempDir
    Path temp;

    @Test
    void writesWithoutAnExplicitSummary() throws Exception {
        var path = temp.resolve("model.geo.ysm-cache");
        var hash = new byte[Blake3.HASH_SIZE];

        var model = GeoModelOuterClass.GeoModel.newInstance();
        var properties = GeoModelOuterClass.GeoProperties.newInstance()
                .setTextureHeight(16)
                .setTextureWidth(32);
        model.setProperties(properties);
        model.getMutableCubes().setInternalArray(new byte[]{4, 5});
        model.addBones(GeoModelOuterClass.Bone.newInstance().setName("root"));

        try (var baked = ArrayBuffer.move(new byte[]{1, 2, 3});
             var writer = new BakedModelWriter();
             var output = FileChannel.open(path, StandardOpenOption.CREATE_NEW,
                     StandardOpenOption.WRITE)) {
            writer.setData(hash, model, baked);
            writer.write(output);
        }

        try (var input = FileChannel.open(path, StandardOpenOption.READ)) {
            var view = new BakedModelView(input);
            assertArrayEquals(hash, view.bakeHash());
            assertEquals(1, view.model().getBones().length());
            assertArrayEquals(new byte[]{4, 5}, view.model().getCubes().array());
            assertEquals(32, view.model().getProperties().getTextureWidth());
            try (var bakedData = view.readModelData(input)) {
                assertEquals(3, bakedData.size());
            }
        }
    }
}
