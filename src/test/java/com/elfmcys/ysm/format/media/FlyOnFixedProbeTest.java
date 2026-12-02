package com.elfmcys.ysm.format.media;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlyOnFixedProbeTest {
    @Test
    void reencodedFileIsPlayable() throws Exception {
        var path = Path.of("build/fly_on_fixed.ogg");
        if (!Files.exists(path)) {
            org.junit.jupiter.api.Assumptions.abort("reencoded file is not present");
        }

        var inspection = SupportedAudioProbe.inspect(ByteBuffer.wrap(Files.readAllBytes(path)));

        assertTrue(inspection.playable(), "expected the reencoded file to be playable: "
                + inspection.disposition() + " / " + inspection.diagnostic());
        assertEquals(SupportedAudioProbe.Encoding.OGG_OPUS, inspection.media().encoding());
        assertTrue(inspection.media().frames() > 0);
    }

    @Test
    void originalFileWithEndTrimIsAlsoAccepted() throws Exception {
        var path = Path.of("src/main/resources/assets/ysm/builtin/wine_fox/14_momo/sounds/fly_on.ogg");

        var inspection = SupportedAudioProbe.inspect(ByteBuffer.wrap(Files.readAllBytes(path)));

        assertTrue(inspection.playable(), "end-trimmed single-page Opus must not be rejected: "
                + inspection.disposition() + " / " + inspection.diagnostic());
        assertEquals(SupportedAudioProbe.Encoding.OGG_OPUS, inspection.media().encoding());
        assertTrue(inspection.media().frames() > 0);
    }
}
