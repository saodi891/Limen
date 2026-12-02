package com.moonlightc.limen.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.moonlightc.limen.client.PolearmPoseState;
import com.moonlightc.limen.item.PoweredPolearmItem;
import com.moonlightc.limen.item.RoyalPolearmItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a first-person-only forward pitch to polearms while the player braces them. The per-player factor eases
 * in and out over 200 ms, and the transform is applied at the item render call so the vanilla hand animation
 * and item positioning remain intact.
 */
@Mixin(ItemInHandRenderer.class)
public abstract class PolearmFirstPersonRenderMixin {
    private static final float LIMEN_FIRST_PERSON_POLEARM_PITCH = -45.0F;

    @Inject(
            method = "renderArmWithItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"
            )
    )
    private void limen$tiltPolearmInFirstPerson(AbstractClientPlayer player, float partialTick, float pitch,
                                                InteractionHand hand, float swingProgress, ItemStack stack,
                                                float equippedProgress, PoseStack poseStack,
                                                MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (hand != InteractionHand.MAIN_HAND
                || !(stack.getItem() instanceof RoyalPolearmItem || stack.getItem() instanceof PoweredPolearmItem)) {
            return;
        }

        boolean bracing = player.isUsingItem() && player.getUseItem() == stack;
        float deploy = PolearmPoseState.getFirstPersonDeploy(player, bracing, System.currentTimeMillis());
        if (deploy > 0.0F) {
            poseStack.mulPose(Axis.XP.rotationDegrees(deploy * LIMEN_FIRST_PERSON_POLEARM_PITCH));
        }
    }
}
