package com.elfmcys.ysm.client.gui.button;

import com.elfmcys.ysm.client.animation.AnimationRegister;
import com.elfmcys.ysm.client.event.RegisterEntityRenderersEvent;
import com.elfmcys.ysm.client.gui.CustomGuiPlayerEntity;
import com.elfmcys.ysm.client.lang.LanguageManager;
import com.elfmcys.ysm.client.model.ModelRenderTarget;
import com.elfmcys.ysm.client.model.ClientModelService;
import com.elfmcys.ysm.client.model.ModelRenderTargetLease;
import com.elfmcys.ysm.client.texture.CustomTexture;
import com.elfmcys.ysm.model.domain.ModelHash;
import com.elfmcys.ysm.task.TaskContext;
import com.elfmcys.ysm.util.RenderUtil;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.util.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

public final class CatalogTextureButton extends Button implements AutoCloseable {
    private final ModelHash modelHash;
    private final String path;
    private final String texture;
    private final CustomGuiPlayerEntity entity;
    private final SelectionHandler selection;
    private @Nullable ModelRenderTargetLease lease;
    private @Nullable ModelRenderTarget renderTarget;
    private @Nullable Throwable error;
    private boolean closed;

    public CatalogTextureButton(int x, int y, ModelHash modelHash, String path, String texture,
                                TaskContext context, CustomGuiPlayerEntity entity, SelectionHandler selection) {
        super(x, y, 54, 102, Component.literal(texture), ignored -> { }, DEFAULT_NARRATION);
        this.modelHash = modelHash;
        this.path = path;
        this.texture = texture;
        this.entity = entity;
        this.selection = selection;
        ClientModelService.instance().acquire(context, modelHash, texture)
                .whenComplete((nextLease, loadError) -> Minecraft.getInstance().execute(() -> {
                    if (nextLease == null) {
                        if (!isCancellation(loadError)) {
                            error = loadError;
                        }
                        return;
                    }
                    if (closed) {
                        nextLease.close();
                        return;
                    }
                    lease = nextLease;
                    renderTarget = nextLease.renderTarget();
                    entity.reset();
                    entity.getPreviewInfo().setPreview(AnimationRegister.IDLE);
                    entity.updateModelAndTexture(modelHash, texture);
                }));
    }

    @Override
    public void onPress(InputWithModifiers input) {
        selection.select(modelHash, path, texture, renderTarget);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateLazyFailure();
        graphics.fillGradient(getX(), getY(), getX() + width, getY() + height, 0xFF434242, 0xFF434242);
        if (renderTarget == null || error != null) {
            var text = error == null ? ".".repeat((int) ((Util.getMillis() / 250L) % 4L)) : "!";
            graphics.centeredText(Minecraft.getInstance().font, text, getX() + width / 2,
                    getY() + (height - 20) / 2, error == null ? 0xFFF3EFE0 : 0xFFFF5555);
        } else {
            renderEntity(graphics);
        }
        renderName(graphics);
        if (isHoveredOrFocused()) {
            graphics.fillGradient(getX(), getY() + 1, getX() + 1, getY() + height - 1,
                    0xFFF3EFE0, 0xFFF3EFE0);
            graphics.fillGradient(getX(), getY(), getX() + width, getY() + 1,
                    0xFFF3EFE0, 0xFFF3EFE0);
            graphics.fillGradient(getX() + width - 1, getY() + 1, getX() + width, getY() + height - 1,
                    0xFFF3EFE0, 0xFFF3EFE0);
            graphics.fillGradient(getX(), getY() + height - 1, getX() + width, getY() + height,
                    0xFFF3EFE0, 0xFFF3EFE0);
        }
    }

    private void updateLazyFailure() {
        if (lease != null && !lease.isCurrent()) {
            lease.close();
            lease = null;
            renderTarget = null;
            error = new IllegalStateException("The model content changed while this page was open");
            return;
        }
        if (error != null || renderTarget == null || renderTarget.playerResources() == null) {
            return;
        }
        var resources = renderTarget.playerResources();
        if (resources.defaultVariant().texture() instanceof CustomTexture customTexture) {
            error = customTexture.failure().orElse(null);
        }
        if (error == null && (resources.animations().hasFailures()
                || resources.fpArmAnimations().hasFailures())) {
            error = new IllegalStateException("One or more preview animations failed to load");
        }
    }

    @Override
    public void close() {
        closed = true;
        entity.reset();
        if (lease != null) {
            lease.close();
            lease = null;
        }
    }

    private void renderEntity(GuiGraphicsExtractor graphics) {
        graphics.enableScissor(getX(), getY(), getX() + width, getY() + height - 20);
        RenderUtil.renderModelInGui(graphics, getX(), getY(), getX() + width, getY() + height - 20, 35f,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), entity,
                RegisterEntityRenderersEvent.getPlayerRenderer(), false, true);
        graphics.disableScissor();
    }

    private void renderName(GuiGraphicsExtractor graphics) {
        Font font = Minecraft.getInstance().font;
        var name = renderTarget == null ? texture
                : LanguageManager.getI18n(renderTarget, "files.player.texture.%s".formatted(texture), texture);
        List<FormattedCharSequence> split = font.split(Component.literal(name), 50);
        if (split.size() > 1) {
            graphics.centeredText(font, split.get(0), getX() + width / 2, getY() + height - 19, 0xFFF3EFE0);
            graphics.centeredText(font, split.get(1), getX() + width / 2, getY() + height - 10, 0xFFF3EFE0);
        } else {
            graphics.centeredText(font, Component.literal(name), getX() + width / 2,
                    getY() + height - 15, 0xFFF3EFE0);
        }
    }

    private static boolean isCancellation(@Nullable Throwable error) {
        while ((error instanceof CompletionException || error instanceof ExecutionException)
                && error.getCause() != null) {
            error = error.getCause();
        }
        return error instanceof CancellationException;
    }

    @FunctionalInterface
    public interface SelectionHandler {
        void select(ModelHash hash, String path, String texture, @Nullable ModelRenderTarget renderTarget);
    }
}
