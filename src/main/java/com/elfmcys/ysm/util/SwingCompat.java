package com.elfmcys.ysm.util;

import net.minecraft.world.entity.LivingEntity;

/**
 * MC 26.3 把 {@code LivingEntity} 的 {@code swinging} / {@code swingTime} /
 * {@code swingingArm} 三个公开字段收进了内部的 {@code SwingState} +
 * {@code SwingDescription} record，对外只暴露 {@code isSwinging()} /
 * {@code getCurrentSwing()}。
 *
 * <p>其中"已挥动多少 tick"（旧 {@code swingTime}）没有任何公开访问器，
 * 这里用公开的动画进度反推：{@code getSwingAnimation(1.0)} 返回 0~1 的归一化进度，
 * 乘以本次挥动的总时长即为已挥动 tick 数。
 */
public final class SwingCompat {
    private SwingCompat() {
    }

    /**
     * 等价于旧版的 {@code LivingEntity#swingTime}：本次挥动已推进的 tick 数。
     * 未在挥动时返回 0。
     */
    public static int elapsedSwingTicks(LivingEntity entity) {
        if (!entity.isSwinging()) {
            return 0;
        }
        var swing = entity.getCurrentSwing();
        if (swing == null) {
            return 0;
        }
        int duration = swing.durationTicks();
        if (duration <= 0) {
            return 0;
        }
        // partialTick 传 1.0 取本 tick 结束时的进度，避免各读取点取值不一致。
        float progress = entity.getSwingAnimation(1.0F);
        return Math.clamp((long) Math.round(progress * duration), 0, duration);
    }
}
