package com.elfmcys.ysm.client.sound.stream;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.sound.data.BuildingPcmCache;
import com.elfmcys.ysm.natives.sound.OpusDecoder;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.nio.ByteBuffer;

public final class OpusAudioStream implements CustomAudioStream {
    private static final int INPUT_CHUNK_BYTES = 32 * 1024;
    private static final ByteBuffer EMPTY_BUFFER = BufferUtils.createByteBuffer(0);
    private static final AudioFormat AUDIO_FORMAT = new AudioFormat(48_000, 16, 1, true, false);

    private final OpusDecoder decoder;
    private final @Nullable BuildingPcmCache pcmCache;
    private final ByteBuffer encoded;
    private final ByteBuf output;
    private boolean inputEnded;
    private volatile boolean closed;
    private boolean eof;

    /**
     * @param expectedFrames 该音频的总帧数，供 native 侧预分配与截断；必须准确，
     *                       否则输出会被提前截断（0 表示没有可输出的帧）。
     */
    public OpusAudioStream(ByteBuffer data, long expectedFrames,
                           @Nullable BuildingPcmCache pcmCache) throws UnsupportedAudioFileException {
        if (data == null) {
            throw new UnsupportedAudioFileException("Opus source is missing");
        }
        if (!data.isDirect()) {
            // 上游 native 通过 GetDirectBufferAddress 读输入，堆缓冲会被直接拒绝。
            throw new UnsupportedAudioFileException("Opus input must be a direct buffer");
        }
        this.encoded = data.duplicate();
        this.pcmCache = pcmCache;
        this.decoder = new OpusDecoder(expectedFrames);
        this.output = PooledByteBufAllocator.DEFAULT.directBuffer(8 * 1024);
    }

    @Override
    public @NotNull ByteBuffer read(int size) throws IOException {
        if (size < 0) {
            throw new IllegalArgumentException("size must not be negative");
        }
        if (size == 0 || eof || closed) {
            return EMPTY_BUFFER;
        }

        // PCM 是 16bit，输出长度必须是偶数个字节
        int requested = size == 1 ? 2 : size - size % 2;
        if (output.capacity() < requested) {
            output.capacity(requested);
        }
        var destination = output.nioBuffer(0, requested);
        while (true) {
            int length = decoder.decode(destination.duplicate());
            if (length > 0) {
                var result = destination.slice(0, length);
                if (pcmCache != null) {
                    pcmCache.putPcm(result.slice());
                }
                return result;
            }
            if (length == 0) {
                // 输入已耗尽，且 native 侧没有更多可输出的帧
                eof = true;
                return EMPTY_BUFFER;
            }
            if (length != OpusDecoder.NEED_INPUT) {
                eof = true;
                YesSteveModel.LOGGER.error("Opus decoder error: {}", length);
                throw new IOException("Invalid Ogg Opus stream");
            }
            if (encoded.hasRemaining()) {
                int chunkSize = Math.min(encoded.remaining(), INPUT_CHUNK_BYTES);
                var chunk = encoded.slice(encoded.position(), chunkSize);
                try {
                    decoder.feed(chunk);
                } catch (IllegalArgumentException failure) {
                    throw new IOException("Native Opus decoder rejected the encoded stream", failure);
                }
                encoded.position(encoded.position() + chunkSize);
            } else if (!inputEnded) {
                decoder.endInput();
                inputEnded = true;
            } else {
                eof = true;
                throw new IOException("Opus decoder made no progress after end of input");
            }
        }
    }

    @Override
    public @NotNull AudioFormat getFormat() {
        return AUDIO_FORMAT;
    }

    @Override
    public void close() throws IOException {
        if (!closed) {
            closed = true;
            decoder.close();
            output.release();
        }
    }

    @Override
    public boolean isClosed() {
        return closed;
    }
}
