package com.elfmcys.ysm.mixin;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.api.IArrowExtraInfo;
import com.elfmcys.ysm.mixin.client.AbstractArrowAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import org.apache.commons.lang3.StringUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
public abstract class AbstractArrowEntityMixin extends Entity implements IArrowExtraInfo {
    @Unique
    private String shootItemId = StringUtils.EMPTY;

    public AbstractArrowEntityMixin(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Unique
    @Override
    public boolean isInGround() {
        return ((AbstractArrowAccessor) this).ysm$isInGround();
    }

    @Unique
    @Override
    public int inGroundTime() {
        return ((AbstractArrowAccessor) this).ysm$inGroundTime();
    }

    @Unique
    @Override
    public String getShootItemId() {
        return shootItemId;
    }

    @Inject(at = @At("RETURN"), method = "setOwner(Lnet/minecraft/world/entity/Entity;)V", remap = false)
    private void setOwner(Entity owner, CallbackInfo callbackInfo) {
        if (!YesSteveModel.isAvailable()) {
            return;
        }
        // 设置 owner 时，缓存一下射击时主手物品 ID，用于 molang
        if (owner instanceof LivingEntity livingEntity) {
            Identifier key = BuiltInRegistries.ITEM.getKey(livingEntity.getMainHandItem().getItem());
            if (key != null) {
                shootItemId = key.toString();
            }
        }
    }
}
