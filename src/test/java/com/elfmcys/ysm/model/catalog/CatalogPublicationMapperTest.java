package com.elfmcys.ysm.model.catalog;

import com.elfmcys.ysm.model.domain.Hash256;
import com.elfmcys.ysm.model.domain.ModelId;
import com.elfmcys.ysm.model.source.AccessPolicy;
import com.elfmcys.ysm.proto.network.model.ModelCatalogProto;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CatalogPublicationMapperTest {
    private static final String HEX = "0123456789abcdef".repeat(4);

    @Test
    void mapsModelIdentityContainerAndAccess() {
        var modelHash = Hash256.parse(HEX);
        var descriptorHash = Hash256.parse(HEX.replace('0', '1'));

        var publication = CatalogPublicationMapper.toPublication(
                modelHash, descriptorHash, "wine_fox/momo_14", AccessPolicy.PUBLIC);

        assertEquals(ModelId.of(modelHash).toString(), publication.getModelId().toString());
        assertArrayEquals(descriptorHash.bytes(), publication.getContainerId().array());
        assertEquals("wine_fox/momo_14", publication.getHierarchyPath().toString());
        assertEquals(ModelCatalogProto.CatalogAccess.CATALOG_ACCESS_PUBLIC, publication.getAccess());
        assertFalse(publication.getRuntimeContentAllowed());
    }

    @Test
    void accessPolicyRoundTrips() {
        for (var policy : AccessPolicy.values()) {
            var wire = CatalogPublicationMapper.access(policy);
            if (policy == AccessPolicy.LOCAL_ONLY) {
                assertEquals(ModelCatalogProto.CatalogAccess.CATALOG_ACCESS_UNSPECIFIED, wire);
            } else {
                assertEquals(policy, CatalogPublicationMapper.accessPolicy(wire));
            }
        }
    }

    @Test
    void publicationUsesUpstreamFieldNumbers() {
        var modelHash = Hash256.parse(HEX);
        var descriptorHash = Hash256.parse(HEX.replace('0', '1'));
        var bytes = CatalogPublicationMapper.toPublication(
                modelHash, descriptorHash, "p/q", AccessPolicy.SESSION_AUTHORIZED).toByteArray();

        var fields = decodeFields(bytes);
        var modelId = ModelId.of(modelHash).toString().getBytes(StandardCharsets.UTF_8);

        assertArrayEquals(modelId, fields.get(1).payload(), "model_id = 1 must be the canonical string");
        assertEquals(Hash256.SIZE, fields.get(2).payload().length,
                "container_id = 2 must be the 32 byte representation hash");
        assertArrayEquals(descriptorHash.bytes(), fields.get(2).payload());
        assertArrayEquals("p/q".getBytes(StandardCharsets.UTF_8), fields.get(3).payload(),
                "hierarchy_path = 3");
        assertEquals(2, fields.get(4).varint(), "access = 4 must be CATALOG_ACCESS_AUTHORIZED");
        assertFalse(fields.containsKey(5) && fields.get(5).varint() != 0,
                "runtime_content_allowed must be false on the wire (quickbuf may still encode a 0)");
    }

    private record Field(int number, int wireType, long varint, byte[] payload) {
    }

    /** Walks a protobuf message into field number -> value, independent of serialization order. */
    private static java.util.Map<Integer, Field> decodeFields(byte[] encoded) {
        var fields = new java.util.LinkedHashMap<Integer, Field>();
        var index = new int[]{0};
        while (index[0] < encoded.length) {
            var tag = readVarint(encoded, index);
            var number = (int) (tag >>> 3);
            var wireType = (int) (tag & 7);
            switch (wireType) {
                case 0 -> fields.put(number, new Field(number, wireType, readVarint(encoded, index), null));
                case 1 -> {
                    index[0] += 8;
                    fields.put(number, new Field(number, wireType, 0, null));
                }
                case 2 -> {
                    var length = (int) readVarint(encoded, index);
                    var payload = java.util.Arrays.copyOfRange(encoded, index[0], index[0] + length);
                    index[0] += length;
                    fields.put(number, new Field(number, wireType, 0, payload));
                }
                case 5 -> {
                    index[0] += 4;
                    fields.put(number, new Field(number, wireType, 0, null));
                }
                default -> throw new IllegalStateException("Unsupported wire type: " + wireType);
            }
        }
        return fields;
    }

    private static long readVarint(byte[] encoded, int[] index) {
        long value = 0;
        var shift = 0;
        byte current;
        do {
            current = encoded[index[0]++];
            value |= (long) (current & 0x7F) << shift;
            shift += 7;
        } while ((current & 0x80) != 0);
        return value;
    }
}
