package com.elfmcys.ysm.format.schema.model;

import mixel.manifest.ManifestOuterClass;
import mixel.manifest.info.InfoOuterClass;
import mixel.manifest.info.PropertiesOuterClass;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the on-disk manifest layout to the upstream {@code origin/dev/1.20} schema.
 *
 * <p>Upstream declares {@code Manifest.info = 3}, {@code Info.properties = 2} and
 * {@code Properties.model_id = 1}. Because protobuf encodes field numbers, not names, a container
 * written by this port has to use exactly these tags to be readable by an upstream client — and the
 * other way around. This test walks the produced bytes instead of trusting the generated accessors,
 * so a silent renumbering of the local schema fails here.</p>
 */
class ManifestWireLayoutTest {
    private static final int MODEL_ID_SIZE = 32;

    @Test
    void manifestUsesUpstreamFieldNumbers() {
        var modelId = new byte[MODEL_ID_SIZE];
        for (var index = 0; index < modelId.length; index++) {
            modelId[index] = (byte) (index + 1);
        }

        var properties = PropertiesOuterClass.Properties.newInstance()
                .setModelId(modelId);
        var info = InfoOuterClass.Info.newInstance()
                .setProperties(properties);
        var manifest = ManifestOuterClass.Manifest.newInstance()
                .setInfo(info);

        var bytes = manifest.toByteArray();

        // Manifest.info = 3 -> tag 0x1A; Info.properties = 2 -> tag 0x12;
        // Properties.model_id = 1 -> tag 0x0A with a 32 byte length.
        var header = new byte[]{
                (byte) 0x1A, (byte) 0x24,
                (byte) 0x12, (byte) 0x22,
                (byte) 0x0A, (byte) MODEL_ID_SIZE};
        assertArrayEquals(header, slice(bytes, 0, header.length),
                "manifest/info/properties must use upstream field numbers");
        assertArrayEquals(modelId, slice(bytes, header.length, MODEL_ID_SIZE));
        assertEquals(header.length + MODEL_ID_SIZE, bytes.length);
    }

    private static byte[] slice(byte[] source, int offset, int length) {
        var result = new byte[length];
        System.arraycopy(source, offset, result, 0, length);
        return result;
    }
}
