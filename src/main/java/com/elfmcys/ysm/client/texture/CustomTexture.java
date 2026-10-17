package com.elfmcys.ysm.client.texture;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.client.model.ModelResourceFailureGate;
import com.elfmcys.ysm.natives.image.ImageSource;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

public class CustomTexture extends AbstractTexture {
    private final ImageSource source;
    private final Executor workers;
    private final ModelResourceFailureGate failureGate;
    private final TextureLoadState loadState = new TextureLoadState();
    private boolean initialized;

    public CustomTexture(ImageSource source, Executor workers) {
        this(source, workers, ModelResourceFailureGate.none());
    }

    public CustomTexture(ImageSource source, Executor workers,
                         ModelResourceFailureGate failureGate) {
        this.source = Objects.requireNonNull(source, "source");
        this.workers = Objects.requireNonNull(workers, "workers");
        this.failureGate = Objects.requireNonNull(failureGate, "failureGate");
    }

    public void initialize() {
        RenderSystem.assertOnRenderThread();
        if (initialized) {
            return;
        }
        initialized = true;
        createTexture(1, 1);
        load();
    }

    private void load() {
        if (failureGate.failure().isPresent()) {
            return;
        }
        var start = loadState.begin();
        if (start == null) {
            return;
        }
        if (start.previous() != null) {
            start.previous().cancel(true);
        }

        final CompletableFuture<Void> task;
        try {
            task = CompletableFuture.runAsync(() -> readAndDispatch(start.generation()), workers);
        } catch (RuntimeException error) {
            if (fail(start.generation(), error)) {
                YesSteveModel.LOGGER.debug("Failed to schedule model texture load from {}", source, error);
            }
            return;
        }
        if (!loadState.attach(start.generation(), task)) {
            task.cancel(true);
        }
        task.whenComplete((ignored, error) -> {
            if (error != null && !(unwrap(error) instanceof CancellationException)) {
                var cause = unwrap(error);
                if (fail(start.generation(), cause)) {
                    YesSteveModel.LOGGER.debug("Failed to load model texture from {}", source, cause);
                }
            } else {
                loadState.complete(start.generation(), task);
            }
        });
    }

    private void readAndDispatch(long generation) {
        if (!isCurrent(generation)) {
            return;
        }
        final NativeImage pixels;
        try (var image = source.open()) {
            pixels = image.decode();
        } catch (Exception error) {
            throw new CompletionException(error);
        }
        if (!isCurrent(generation)) {
            pixels.close();
            return;
        }
        try {
            Minecraft.getInstance().execute(() -> upload(generation, pixels));
        } catch (RuntimeException error) {
            pixels.close();
            throw error;
        }
    }

    private void upload(long generation, NativeImage pixels) {
        try (pixels) {
            if (!isCurrent(generation)) {
                return;
            }
            try {
                releaseTextures();
                createTexture(pixels.getWidth(), pixels.getHeight());
                RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, pixels);
            } catch (RuntimeException error) {
                if (fail(generation, error)) {
                    YesSteveModel.LOGGER.debug("Failed to upload model texture from {}", source, error);
                }
                // 上传失败后必须恢复一个可渲染的占位纹理，否则 textureView 为 null，
                // 之后任何引用该纹理的渲染都会直接崩溃（Texture view does not exist）
                try {
                    releaseTextures();
                    createTexture(1, 1);
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    private void createTexture(int width, int height) {
        RenderSystem.assertOnRenderThread();
        var device = RenderSystem.getDevice();
        this.texture = device.createTexture(() -> "YSM model texture", 5,
                GpuFormat.RGBA8_UNORM, width, height, 1, 1);
        this.sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
        this.textureView = device.createTextureView(this.texture);
    }

    public Optional<Throwable> failure() {
        return loadState.failure().or(failureGate::failure);
    }

    /**
     * 延迟释放（CustomTextureManager 的 removalDelayTicks）到期后纹理会被
     * AbstractTexture.close() 置 null；若 GUI 的 pip 渲染队列仍引用该纹理，
     * RenderSetup.prepareTextures 调用 getTextureView() 会抛
     * "Texture view does not exist" 直接崩溃。这里在 null 时兜底返回一个
     * 静态 1x1 占位资源，保证任何残留引用都能安全渲染。
     */
    private static GpuTexture placeholderTexture;
    private static GpuTextureView placeholderView;
    private static GpuSampler placeholderSampler;

    private static GpuTexture placeholderTexture() {
        if (placeholderTexture == null) {
            placeholderTexture = RenderSystem.getDevice().createTexture(
                    () -> "YSM closed-texture placeholder", 5,
                    GpuFormat.RGBA8_UNORM, 1, 1, 1, 1);
        }
        return placeholderTexture;
    }

    private static GpuTextureView placeholderView() {
        if (placeholderView == null) {
            placeholderView = RenderSystem.getDevice().createTextureView(placeholderTexture());
        }
        return placeholderView;
    }

    private static GpuSampler placeholderSampler() {
        if (placeholderSampler == null) {
            placeholderSampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
        }
        return placeholderSampler;
    }

    @Override
    public GpuTexture getTexture() {
        return this.texture != null ? this.texture : placeholderTexture();
    }

    @Override
    public GpuTextureView getTextureView() {
        return this.textureView != null ? this.textureView : placeholderView();
    }

    @Override
    public GpuSampler getSampler() {
        return this.sampler != null ? this.sampler : placeholderSampler();
    }

    private boolean isCurrent(long generation) {
        return loadState.isCurrent(generation) && failureGate.failure().isEmpty();
    }

    private boolean fail(long generation, Throwable cause) {
        if (!loadState.fail(generation, cause)) {
            return false;
        }
        failureGate.fail(cause);
        return true;
    }

    @Override
    public void close() {
        var task = loadState.deactivate();
        if (task != null) {
            task.cancel(true);
        }
        // close() 释放了 GL 纹理（super.close() 会把 texture/textureView 置 null），
        // 但 initialized 不会因此重置。若该对象之后被重新注册（断线重连后模型重载
        // 时可能复用同一纹理对象），initialize() 会因为 initialized==true 直接返回，
        // 不再创建 GL 纹理，渲染时只能拿到 1x1 占位纹理（表现为"一坨没有贴图"）。
        initialized = false;
        super.close();
    }

    private static Throwable unwrap(Throwable error) {
        while ((error instanceof CompletionException || error instanceof java.util.concurrent.ExecutionException)
                && error.getCause() != null) {
            error = error.getCause();
        }
        return error;
    }
}
