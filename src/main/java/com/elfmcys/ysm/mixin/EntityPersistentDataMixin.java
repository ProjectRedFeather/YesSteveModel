package com.elfmcys.ysm.mixin;

import com.elfmcys.ysm.YesSteveModel;
import com.elfmcys.ysm.api.EntityPersistentDataAccessor;
import com.elfmcys.ysm.init.ModAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric 没有 NeoForge 的 attachment 体系。这里给 Entity 增加一个
 * persistentData（类似 NeoForge 的 Entity.getPersistentData()），
 * YSM 的 capability 数据经 ModAttachments 序列化到其中，随存档保存。
 */
@Mixin(Entity.class)
public abstract class EntityPersistentDataMixin implements EntityPersistentDataAccessor {
    @Unique
    private CompoundTag ysm$persistentData;

    @Inject(method = "load(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("RETURN"))
    private void ysm$readPersistentData(ValueInput input, CallbackInfo ci) {
        ysm$persistentData = input.read(YesSteveModel.MOD_ID, CompoundTag.CODEC).orElse(null);
        ModAttachments.loadFrom((Entity) (Object) this);
    }

    @Inject(method = "saveWithoutId(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("RETURN"))
    private void ysm$writePersistentData(ValueOutput output, CallbackInfo ci) {
        var data = ModAttachments.saveTo((Entity) (Object) this);
        if (data != null && !data.isEmpty()) {
            output.store(YesSteveModel.MOD_ID, CompoundTag.CODEC, data);
        }
    }

    @Override
    public CompoundTag ysm$getPersistentData() {
        if (ysm$persistentData == null) {
            ysm$persistentData = new CompoundTag();
        }
        return ysm$persistentData;
    }
}
