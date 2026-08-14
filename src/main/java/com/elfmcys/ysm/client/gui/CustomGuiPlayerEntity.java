package com.elfmcys.ysm.client.gui;

import com.elfmcys.ysm.client.animation.molang.PhysicsManager;
import com.elfmcys.ysm.client.entity.CustomPlayerEntity;
import com.elfmcys.ysm.client.entity.IPreviewEntity;
import com.elfmcys.ysm.client.model.ModelRenderTargetLease;
import com.elfmcys.ysm.geckolib3.core.event.predicate.AnimationEvent;
import com.elfmcys.ysm.geckolib3.core.molang.context.DebugSource;
import com.elfmcys.ysm.geckolib3.geo.GeoRenderData;
import com.elfmcys.ysm.geckolib3.geo.RenderContext;
import com.elfmcys.ysm.geckolib3.model.AnimatableEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class CustomGuiPlayerEntity extends CustomPlayerEntity implements IPreviewEntity {
    /**
     * GUI 预览的 FakePlayer 从未注册进 ClientLevel，EntityRenderDispatcherMixin
     * 用 avatarState.id 去 level.getEntity 查不到它。这里按实体 id 登记预览实体，
     * 让 submit 拦截在 level 查不到时回退到预览映射。
     */
    private static final Map<Integer, CustomGuiPlayerEntity> PREVIEW_BY_ID = new ConcurrentHashMap<>();

    private final PreviewAnimationInfo guiAnimationInfo;
    private boolean allowEmitting;

    /**
     * 预览动画用的平滑帧时间（tick 单位）。tickCount + partialTick 在高速渲染下
     * 每个 tick 边界会产生约 0.5 tick 的时间跳变，头部等小幅度动画会表现为
     * 可见顿挫；这里用每帧的游戏时间增量累积，保证动画时间单调平滑。
     */
    private float smoothFrameTicks;

    public CustomGuiPlayerEntity() {
        super(new FakePlayer(), false, false);
        guiAnimationInfo = new PreviewAnimationInfo();
    }

    @Nullable
    public static CustomGuiPlayerEntity findById(int id) {
        return PREVIEW_BY_ID.get(id);
    }

    @Override
    public void reset() {
        guiAnimationInfo.setFocus("");
        guiAnimationInfo.setPreview("");
        guiAnimationInfo.setHover("");
        allowEmitting = false;
        super.reset();
    }

    /**
     * GUI 预览实体没有经过 level 的 addEntity，26.2 里 ItemModelResolver.updateForLiving
     * 会直接读取 entity id（id 为 0 时 getId 抛异常），所以渲染前确保底层 FakePlayer
     * 有当前客户端 level 和非 0 id。
     */
    public void ensureRenderable() {
        if (entity instanceof FakePlayer fakePlayer) {
            fakePlayer.ensureRenderable();
            PREVIEW_BY_ID.put(fakePlayer.getId(), this);
        }
    }

    @Override
    public boolean determineImmutableContext(RenderContext context) {
        return true;
    }

    @Override
    public void checkModelUpdate() {
        // 预览实体不进入 level，FakePlayer 的 tickCount 恒为 0，基类按 tick 节流的
        // 模型同步永远不会执行，导致卡片预览的模型目标永远加载不出来。
        // 预览实体数量有限（每卡片一个），每次渲染直接同步一次即可。
        updateModelHash(getModelHash());
    }

    @Override
    public @NotNull PreviewAnimationInfo getPreviewInfo() {
        return guiAnimationInfo;
    }

    @Override
    public PhysicsManager getPhysicsManager(AnimationEvent<?> event) {
        return physicsManager;
    }

    @Override
    public void setAllowEmitting(boolean value) {
        this.allowEmitting = value;
    }

    @Override
    public boolean isActive() {
        return true;
    }

    @Override
    protected boolean allowEmitting() {
        return allowEmitting;
    }

    @Override
    public int getFrameRateLimit() {
        // 预览实体数量有限，不按显示器刷新率限流：限流会让动画按 2-3 帧步进
        // （刷新率与渲染帧率不一致时），卡片预览的头部会出现明显抽搐
        return 10_000;
    }

    @Override
    public boolean isFakePlayer() {
        return true;
    }

    @Override
    protected void tickAnimation(@NotNull AnimationEvent<AnimatableEntity<Player>> animationEvent) {
        // 用连续的游戏时间增量覆盖 tickCount + partialTick 构造的 frameTime，
        // 消除 tick 边界处约 0.5 tick 的动画时间跳变
        smoothFrameTicks += Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaTicks();
        animationEvent.renderTicks = smoothFrameTicks;
        super.tickAnimation(animationEvent);
    }

    @Override
    protected GeoRenderData update(float partialTicks, RenderContext context) {
        if (entity instanceof FakePlayer fakePlayer && !fakePlayer.updateClientLevel()) {
            return null;
        }
        return super.update(partialTicks, context);
    }

    public static boolean isFakePlayer(Player player) {
        return player instanceof FakePlayer;
    }

    @Override
    public DebugSource getDebugSource() {
        return null;
    }

    @Override
    protected @NotNull HumanoidResourceHolder createResourceHolder(ModelRenderTargetLease lease, boolean isFallback) {
        return new HumanoidResourceHolder(lease, isFallback, false, true, 15 * 20);
    }

    private static class FakePlayer extends AbstractClientPlayer {
        private static final AtomicInteger NEXT_ID = new AtomicInteger(1000000);

        @SuppressWarnings("DataFlowIssue")
        public FakePlayer() {
            super(Minecraft.getInstance().level, createRandomGameProfile());
            setId(NEXT_ID.incrementAndGet());
            // LivingEntity 构造器会用随机数初始化 yRot/yHeadRot（random * 2π）。
            // 预览实体从不 tick，随机残留会让 createAnimationEvent 算出随
            // partialTick 摆动的 netHeadYaw，表现为卡片预览头部抽搐；这里清零。
            setYRot(0);
            setYHeadRot(0);
            setYBodyRot(0);
            yRotO = 0;
            yHeadRotO = 0;
            yBodyRotO = 0;
            setXRot(0);
            xRotO = 0;
        }

        /**
         * 静态初始化时 Minecraft.getInstance().level 可能还是 null（Entity 构造器会
         * 在 level 为 null 时走不到分配 id 的分支），所以这里在渲染前兜底：补 level、
         * 并保证 id 非 0，否则 26.2 的 ItemModelResolver.updateForLiving 会因
         * getId()==0 抛 IllegalStateException。
         */
        void ensureRenderable() {
            updateClientLevel();
            if (getId() == 0) {
                setId(NEXT_ID.incrementAndGet());
                com.elfmcys.ysm.YesSteveModel.LOGGER.warn(
                        "YSM GUI preview entity id was 0 before rendering; reassigned to {}", getId());
            }
        }

        private static GameProfile createRandomGameProfile() {
            var uuid = UUID.randomUUID();
            return new GameProfile(uuid, "ysm_" + uuid.toString().replace('-', '_'));
        }



        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        public boolean updateClientLevel() {
            var level = Minecraft.getInstance().level;
            if (level != null) {
                this.setLevel(level);
                return true;
            } else {
                return false;
            }
        }
    }
}
