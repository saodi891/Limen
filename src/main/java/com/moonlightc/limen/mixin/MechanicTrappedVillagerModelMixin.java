package com.moonlightc.limen.mixin;

import com.moonlightc.limen.entity.MechanicTrappedState;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the trapped pose to the vanilla villager model, keeping vanilla layers type-safe. */
@Mixin(VillagerModel.class)
public abstract class MechanicTrappedVillagerModelMixin {
    private static final float LIMEN_TRAPPED_LEG_X = (float) Math.toRadians(-75.0);
    private static final float LIMEN_TRAPPED_LEG_Y = (float) Math.toRadians(22.5);
    private static final float LIMEN_TRAPPED_OFFSET = 7.0F;

    @Shadow @Final private ModelPart root;

    @Unique
    private boolean limen$wasTrapped;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void limen$applyTrappedPose(Entity entity, float limbSwing, float limbSwingAmount,
                                        float ageInTicks, float netHeadYaw, float headPitch,
                                        CallbackInfo callback) {
        boolean trapped = entity instanceof Villager villager && MechanicTrappedState.isTrapped(villager);
        if (trapped != this.limen$wasTrapped) {
            float offset = trapped ? LIMEN_TRAPPED_OFFSET : -LIMEN_TRAPPED_OFFSET;
            this.root.getChild("head").y += offset;
            this.root.getChild("body").y += offset;
            this.root.getChild("arms").y += offset;
            this.root.getChild("right_leg").y += offset;
            this.root.getChild("left_leg").y += offset;
            this.limen$wasTrapped = trapped;
        }

        if (trapped) {
            ModelPart leftLeg = this.root.getChild("left_leg");
            ModelPart rightLeg = this.root.getChild("right_leg");
            leftLeg.xRot = LIMEN_TRAPPED_LEG_X;
            leftLeg.yRot = LIMEN_TRAPPED_LEG_Y;
            leftLeg.zRot = 0.0F;
            rightLeg.xRot = LIMEN_TRAPPED_LEG_X;
            rightLeg.yRot = -LIMEN_TRAPPED_LEG_Y;
            rightLeg.zRot = 0.0F;
        }
    }
}
