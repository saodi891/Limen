package com.moonlightc.limen.client;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Per-player "deploy" factor (0..1) for the braced polearm, written each render frame by
 * {@code PolearmArmPoseMixin} (which runs in {@code HumanoidModel.setupAnim}) and read later the same frame by
 * {@code ItemInHandLayerMixin} (which runs in the layer pass, after setupAnim). 0 = resting hold pose, 1 = fully
 * deployed forward aim; it eases up on brace enter, holds at 1 while braced, and eases back down on exit — so the
 * polearm item can rotate in step with the arm during the fade-in/fade-out. State lives here, not on either
 * mixin, because both model and layer instances are shared across every player, so it must be keyed by entity. A
 * weak map drops entries when the player unloads. Render-thread only; no synchronization needed.
 */
public final class PolearmPoseState {
    private static final Map<LivingEntity, Float> DEPLOY = new WeakHashMap<>();
    private static final Map<LivingEntity, FirstPersonTransition> FIRST_PERSON_DEPLOY = new WeakHashMap<>();
    private static final long FIRST_PERSON_TRANSITION_MILLIS = 200L;

    private PolearmPoseState() {
    }

    public static void setDeploy(LivingEntity entity, float deploy) {
        DEPLOY.put(entity, deploy);
    }

    public static float getDeploy(LivingEntity entity) {
        Float deploy = DEPLOY.get(entity);
        return deploy == null ? 0.0F : deploy;
    }

    public static void clearDeploy(LivingEntity entity) {
        DEPLOY.remove(entity);
    }

    /**
     * Returns a smooth first-person deploy factor for the held polearm. The factor transitions between 0
     * (vanilla item angle) and 1 (fully tilted) over 200 ms, including when the player stops using the item.
     */
    public static float getFirstPersonDeploy(LivingEntity entity, boolean bracing, long nowMillis) {
        FirstPersonTransition transition = FIRST_PERSON_DEPLOY.get(entity);
        if (transition == null) {
            transition = new FirstPersonTransition(0.0F, false, nowMillis);
            FIRST_PERSON_DEPLOY.put(entity, transition);
        }

        float current = transition.getValue(nowMillis);
        if (transition.targetDeployed != bracing) {
            transition.startValue = current;
            transition.targetDeployed = bracing;
            transition.startMillis = nowMillis;
        }
        return transition.getValue(nowMillis);
    }

    private static final class FirstPersonTransition {
        private float startValue;
        private boolean targetDeployed;
        private long startMillis;

        private FirstPersonTransition(float startValue, boolean targetDeployed, long startMillis) {
            this.startValue = startValue;
            this.targetDeployed = targetDeployed;
            this.startMillis = startMillis;
        }

        private float getValue(long nowMillis) {
            float progress = Math.min(1.0F,
                    Math.max(0.0F, (float) (nowMillis - this.startMillis) / FIRST_PERSON_TRANSITION_MILLIS));
            float eased = progress * progress * (3.0F - 2.0F * progress);
            return net.minecraft.util.Mth.lerp(eased, this.startValue, this.targetDeployed ? 1.0F : 0.0F);
        }
    }
}
