package com.elfmcys.ysm.event;

import com.elfmcys.ysm.api.EntityPersistentDataAccessor;
import net.minecraft.world.entity.LivingEntity;

/**
 * 盾牌格挡冷却工具。钩子逻辑见
 * {@link com.elfmcys.ysm.mixin.LivingEntityGameplayMixin}（Fabric 替代
 * NeoForge 的 LivingShieldBlockEvent / EntityTickEvent）。
 */
public class LivingShieldBlockEvent {
    public static final String COOLDOWN = "ysm$shield_block_cooldown";

    private LivingShieldBlockEvent() {
    }

    public static boolean inShieldBlockCooldown(LivingEntity entity) {
        return ((EntityPersistentDataAccessor) (Object) entity)
                .ysm$getPersistentData().contains(COOLDOWN);
    }
}
