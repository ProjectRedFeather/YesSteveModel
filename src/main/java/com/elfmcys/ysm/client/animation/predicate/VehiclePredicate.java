package com.elfmcys.ysm.client.animation.predicate;

import com.elfmcys.ysm.client.animation.condition.ConditionManager;
import com.elfmcys.ysm.client.animation.condition.ConditionalChair;
import com.elfmcys.ysm.client.animation.condition.ConditionalVehicle;
import com.elfmcys.ysm.client.entity.CustomHumanoidEntity;
import com.elfmcys.ysm.client.entity.IPreviewEntity;
import com.elfmcys.ysm.geckolib3.core.PlayState;
import com.elfmcys.ysm.geckolib3.core.builder.LoopType;
import com.elfmcys.ysm.geckolib3.core.event.predicate.AnimationEvent;
import com.elfmcys.ysm.molang.runtime.ExpressionEvaluator;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.vehicle.boat.Boat;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

import static com.elfmcys.ysm.client.animation.predicate.IAnimationPredicate.playAnimation;

public class VehiclePredicate implements IAnimationPredicate<CustomHumanoidEntity<?>> {
    @Override
    public PlayState test(AnimationEvent<CustomHumanoidEntity<?>> event, ExpressionEvaluator<?> evaluator) {
        PlayState vehicleAnimation = getVehicleAnimation(event);
        return Objects.requireNonNullElse(vehicleAnimation, PlayState.STOP);
    }

    @Nullable
    public PlayState getVehicleAnimation(AnimationEvent<CustomHumanoidEntity<?>> event) {
        LivingEntity entity = event.getAnimatableEntity().getEntity();
        if (entity == null || event.getAnimatableEntity() instanceof IPreviewEntity) {
            return null;
        }
        Entity vehicle = entity.getVehicle();
        if (vehicle == null || !vehicle.isAlive()) {
            return null;
        }

        // 优先判断 chair
        ConditionManager conditionManager = event.getAnimatableEntity().getConditionManager();
        ConditionalChair conditionalChair = conditionManager.getChair();
        if (conditionalChair != null) {
            String name = conditionalChair.doTest(entity);
            if (StringUtils.isNoneBlank(name)) {
                return playAnimation(event, name, LoopType.LOOP);
            }
        }

        // 然后才是普通载具
        ConditionalVehicle vehicleCondition = conditionManager.getVehicle();
        if (vehicleCondition != null) {
            String name = vehicleCondition.doTest(entity);
            if (StringUtils.isNoneBlank(name)) {
                return playAnimation(event, name, LoopType.LOOP);
            }
        }

        // 兼容旧版本的几个动画
        if (vehicle instanceof Pig) {
            return playAnimation(event, "ride_pig", LoopType.LOOP);
        }
        if (vehicle.getType().builtInRegistryHolder().is(EntityTypeTags.CAN_EQUIP_SADDLE)) {
            return playAnimation(event, "ride", LoopType.LOOP);
        }
        if (vehicle instanceof Boat) {
            return playAnimation(event, "boat", LoopType.LOOP);
        }

        return playAnimation(event, "sit", LoopType.LOOP);
    }
}
