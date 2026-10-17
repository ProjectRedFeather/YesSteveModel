package com.elfmcys.ysm.client.animation.predicate;

import com.elfmcys.ysm.util.SwingCompat;
import com.elfmcys.ysm.client.animation.EntityTickStates;
import com.elfmcys.ysm.client.animation.condition.ConditionManager;
import com.elfmcys.ysm.client.animation.condition.ConditionalSwing;
import com.elfmcys.ysm.client.entity.CustomHumanoidEntity;
import com.elfmcys.ysm.client.entity.IPreviewEntity;
import com.elfmcys.ysm.geckolib3.core.PlayState;
import com.elfmcys.ysm.geckolib3.core.builder.LoopType;
import com.elfmcys.ysm.geckolib3.core.event.predicate.AnimationEvent;
import com.elfmcys.ysm.molang.runtime.ExpressionEvaluator;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.apache.commons.lang3.StringUtils;

import static com.elfmcys.ysm.client.animation.predicate.IAnimationPredicate.playCompatAnimation;

public class SwingPredicate implements IAnimationPredicate<CustomHumanoidEntity<?>> {
    @Override
    public PlayState test(AnimationEvent<CustomHumanoidEntity<?>> event, ExpressionEvaluator<?> evaluator) {
        LivingEntity entity = event.getAnimatableEntity().getEntity();
        if (entity == null || event.getAnimatableEntity() instanceof IPreviewEntity) {
            return PlayState.STOP;
        }

        int formatVer = event.getAnimatableEntity().getModelRenderTarget().info().formatVer();

        // 其他情况
        if (entity.isSwinging() && !entity.isSleeping()) {
            if (SwingCompat.elapsedSwingTicks(entity) == 0
                    && event.getAnimatableEntity().getStateTracker().setEntityTickState(EntityTickStates.SWING)) {
                // swing 开始时重置动画
                event.getCodedController().indicateReload();
            }
            ConditionManager conditionManager = event.getAnimatableEntity().getConditionManager();
            ConditionalSwing conditionalSwing = entity.getCurrentSwing().hand() == InteractionHand.MAIN_HAND ? conditionManager.getSwingMainhand() : conditionManager.getSwingOffhand();
            if (conditionalSwing != null) {
                String name = conditionalSwing.doTest(entity, entity.getCurrentSwing().hand());
                if (StringUtils.isNoneBlank(name)) {
                    return playCompatAnimation(event, name, LoopType.PLAY_ONCE, formatVer);
                }
            }
            String defaultSwing = (entity.getCurrentSwing().hand() == InteractionHand.MAIN_HAND) ? "swing_hand" : "swing_offhand";
            return playCompatAnimation(event, defaultSwing, LoopType.PLAY_ONCE, formatVer);
        }
        return PlayState.CONTINUE;
    }
}
