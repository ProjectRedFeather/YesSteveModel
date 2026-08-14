package com.elfmcys.ysm.client.sound.instance;

import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;

import java.util.concurrent.CompletableFuture;

/**
 * 自定义音频流 SoundInstance 标记接口。
 * Fabric 的 fabric-sound-api 通过注入到所有 SoundInstance 上的
 * {@link FabricSoundInstance#getAudioStream} 转发流式音频加载，
 * 因此这里直接实现该接口即可接入原版播放管线。
 */
public interface YsmStreamSoundInstance extends FabricSoundInstance {
    CompletableFuture<AudioStream> ysm$getStream(SoundBufferLibrary soundBuffers,
                                                 Sound sound, boolean looping);

    @Override
    default CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary soundBuffers,
                                                          Identifier id, boolean repeatInstantly) {
        return ysm$getStream(soundBuffers, null, repeatInstantly);
    }
}
