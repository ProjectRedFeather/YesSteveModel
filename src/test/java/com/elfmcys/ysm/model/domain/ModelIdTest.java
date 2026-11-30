package com.elfmcys.ysm.model.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelIdTest {
    private static final String HEX = "0123456789abcdef".repeat(4);

    @Test
    void hashFormRoundTripsContentHash() {
        var hash = Hash256.parse(HEX);

        var id = ModelId.of(hash);

        assertEquals("hash:" + HEX, id.toString());
        assertTrue(id.isHashForm());
        assertEquals(hash, id.hash().orElseThrow());
        assertTrue(id.family().isEmpty());
        assertEquals(id, ModelId.parse(id.toString()));
    }

    @Test
    void namedFormKeepsNamespaceNameAndVersion() {
        var plain = ModelId.parse("wine_fox/momo_14");
        assertFalse(plain.isHashForm());
        assertEquals("wine_fox/momo_14", plain.family().orElseThrow());
        assertTrue(plain.version().isEmpty());
        assertTrue(plain.hash().isEmpty());

        var versioned = ModelId.parse("wine_fox/momo_14@2.1.0");
        assertEquals("wine_fox/momo_14", versioned.family().orElseThrow());
        assertEquals("2.1.0", versioned.version().orElseThrow());
    }

    @Test
    void rejectsMalformedIdentities() {
        assertThrows(IllegalArgumentException.class, () -> ModelId.parse(""));
        assertThrows(IllegalArgumentException.class, () -> ModelId.parse("not a model id"));
        assertThrows(IllegalArgumentException.class, () -> ModelId.parse("hash:deadbeef"));
        assertThrows(IllegalArgumentException.class, () -> ModelId.parse("missing_namespace_separator"));
        assertThrows(IllegalArgumentException.class, () -> ModelId.parse("wine_fox/momo_14@"));
    }
}
