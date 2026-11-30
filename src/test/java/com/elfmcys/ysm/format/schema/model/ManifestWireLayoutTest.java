package com.elfmcys.ysm.format.schema.model;

import com.elfmcys.ysm.model.domain.ModelId;
import mixel.manifest.ManifestOuterClass;
import mixel.manifest.info.InfoOuterClass;
import mixel.manifest.info.PropertiesOuterClass;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Pins the on-disk manifest layout to the upstream schema.
 *
 * <p>Upstream declares {@code Manifest.info = 3}, {@code Info.properties = 2} and
 * {@code Properties.model_id = 1}. Because protobuf encodes field numbers, not names, a container
 * written by this port has to use exactly these tags to be readable by an upstream client — and the
 * other way around. This test walks the produced bytes instead of trusting the generated accessors,
 * so a silent renumbering of the local schema fails here.</p>
 *
 * <p>{@code model_id} is now the canonical string identity ({@code hash:<64 hex>}), so the payload
 * is 5 + 64 = 69 bytes of UTF-8 rather than a raw 32 byte hash.</p>
 */
class ManifestWireLayoutTest {
    private static final String HASH_HEX = "0123456789abcdef".repeat(4);
    private static final String MODEL_ID = ModelId.HASH_PREFIX + HASH_HEX;
    private static final int PAYLOAD_SIZE = MODEL_ID.length();

    @Test
    void manifestUsesUpstreamFieldNumbersAndStringModelId() {
        var properties = PropertiesOuterClass.Properties.newInstance()
                .setModelId(MODEL_ID);
        var info = InfoOuterClass.Info.newInstance()
                .setProperties(properties);
        var manifest = ManifestOuterClass.Manifest.newInstance()
                .setInfo(info);

        var bytes = manifest.toByteArray();
        var payload = MODEL_ID.getBytes(StandardCharsets.UTF_8);

        // Manifest.info = 3 -> 0x1A (73 bytes of Info);
        // Info.properties = 2 -> 0x12 (71 bytes of Properties);
        // Properties.model_id = 1 -> 0x0A (69 bytes of "hash:<64 hex>").
        var header = new byte[]{
                (byte) 0x1A, (byte) 0x49,
                (byte) 0x12, (byte) 0x47,
                (byte) 0x0A, (byte) PAYLOAD_SIZE};
        assertArrayEquals(header, slice(bytes, 0, header.length),
                "manifest/info/properties must use upstream field numbers");
        assertArrayEquals(payload, slice(bytes, header.length, PAYLOAD_SIZE),
                "model_id must be the canonical hash:<64 hex> string");
        assertEquals(header.length + PAYLOAD_SIZE, bytes.length);
    }

    private static byte[] slice(byte[] source, int offset, int length) {
        var result = new byte[length];
        System.arraycopy(source, offset, result, 0, length);
        return result;
    }
}
