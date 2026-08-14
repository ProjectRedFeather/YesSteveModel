package com.elfmcys.ysm.mixin.client;

import com.elfmcys.ysm.client.event.EntityLoadEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelEntityMixin {
    @Inject(method = "addEntity(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private void ysm$onEntityAdded(Entity entity, CallbackInfo ci) {
        EntityLoadEvent.onEntityLoadToWorld(entity);
    }

    @Inject(method = "removeEntity", at = @At("HEAD"))
    private void ysm$onEntityRemoved(int entityId, RemovalReason reason, CallbackInfo ci) {
        EntityLoadEvent.onEntityLeaveWorldId(entityId);
    }
}
