package com.elfmcys.ysm.mixin;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.api.EntityPersistentDataAccessor;
import com.elfmcys.ysm.event.LivingShieldBlockEvent;
import com.elfmcys.ysm.init.ModAttachments;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fabric 没有 NeoForge 的 LivingShieldBlockEvent / MobEffectEvent，
 * 这里用 mixin 在 LivingEntity 上实现同等钩子。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityGameplayMixin {
    /** 物品格挡成功（原 LivingShieldBlockEvent）。 */
    @Inject(method = "blockedByItem", at = @At("HEAD"))
    private void ysm$onShieldBlocked(LivingEntity attacker, DamageSource source, float amount, boolean blockedFully,
                                      CallbackInfo ci) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        var self = (LivingEntity) (Object) this;
        ((EntityPersistentDataAccessor) (Object) self)
                .ysm$getPersistentData().putInt(LivingShieldBlockEvent.COOLDOWN, 5);
    }

    /** 盾牌格挡冷却递减（原 EntityTickEvent.Post）。 */
    @Inject(method = "tick", at = @At("HEAD"))
    private void ysm$shieldCooldownTick(CallbackInfo ci) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        var self = (LivingEntity) (Object) this;
        var data = ((EntityPersistentDataAccessor) (Object) self).ysm$getPersistentData();
        if (data.contains(LivingShieldBlockEvent.COOLDOWN)) {
            int cooldown = data.getInt(LivingShieldBlockEvent.COOLDOWN).orElse(0);
            if (cooldown > 0) {
                data.putInt(LivingShieldBlockEvent.COOLDOWN, cooldown - 1);
            } else {
                data.remove(LivingShieldBlockEvent.COOLDOWN);
            }
        }
    }

    /** 药效新增（原 MobEffectEvent.Added）。 */
    @Inject(method = "onEffectAdded", at = @At("HEAD"))
    private void ysm$onEffectAdded(MobEffectInstance instance, Entity source, CallbackInfo ci) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if ((Object) this instanceof ServerPlayer player && instance.getEffect() != null) {
            ModAttachments.getModelInfo(player).getPropertiesTracker()
                    .addEffect(player, instance.getEffect(), instance.getAmplifier() + 1);
        }
    }

    /** 药效移除 / 到期（原 MobEffectEvent.Remove / Expired）。 */
    @Inject(method = "removeEffectNoUpdate", at = @At("HEAD"))
    private void ysm$onEffectRemoved(Holder<MobEffect> effect, CallbackInfoReturnable<MobEffectInstance> cir) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        if ((Object) this instanceof ServerPlayer player && effect != null) {
            ModAttachments.getModelInfo(player).getPropertiesTracker().removeEffect(player, effect);
        }
    }
}
