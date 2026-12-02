package com.moonlightc.limen.entity.client;

import com.moonlightc.limen.Limen;
import com.moonlightc.limen.block.ThreeStagePistonBlock;
import com.moonlightc.limen.block.entity.ThreeStagePistonBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ThreeStagePistonRenderer implements BlockEntityRenderer<ThreeStagePistonBlockEntity> {
    private static final ResourceLocation ARM = Limen.id("block/three_stage_position_piston_arm");
    private static final ResourceLocation ARM_SHORT = Limen.id("block/three_stage_position_piston_arm_short");
    private static final ResourceLocation HEAD = Limen.id("block/three_stage_position_piston_head");
    private static final ResourceLocation HEAD_SHORT = Limen.id("block/three_stage_position_piston_head_short");

    public ThreeStagePistonRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(ThreeStagePistonBlockEntity piston, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (!piston.isMoving()) return;
        Direction facing = piston.getBlockState().getValue(ThreeStagePistonBlock.FACING);
        float stroke = Mth.clamp(piston.getRenderedStroke(partialTick), 0.0F, 3.0F);
        if (stroke <= 0.001F) return;
        float progress = Mth.clamp(piston.getRenderedProgress(partialTick), 0.0F, 1.0F);
        boolean extending = piston.getSegmentTo() > piston.getSegmentFrom();
        boolean useShortModel = extending ? progress <= 0.5F : progress >= 0.5F;

        pose.pushPose();
        rotateToFacing(pose, facing);

        // On extension, attach the next arm before the head starts moving into that
        // segment. On retraction, let the outermost arm disappear only as the head
        // finishes retracting through its segment.
        int armCount = extending
                ? Math.max(Mth.ceil(stroke), piston.getSegmentTo())
                : Mth.ceil(stroke);
        armCount = Mth.clamp(armCount, 0, 3);
        int activeArmSegment = Math.max(piston.getSegmentFrom(), piston.getSegmentTo()) - 1;
        for (int segment = 0; segment < armCount; segment++) {
            pose.pushPose();
            pose.translate(0.0D, 0.0D, -segment);
            // The arm anchored in the piston-base cell is permanently short; only the
            // telescoping arm farther out swaps between the short and full models.
            boolean shortArm = segment == 0 || (segment == activeArmSegment && useShortModel);
            renderModel(piston, shortArm ? ARM_SHORT : ARM, pose, buffers, packedLight, packedOverlay);
            pose.popPose();
        }

        // Keep the head's position continuous, while swapping between the short and full shaft
        // at the same half-progress point used by vanilla's moving piston head renderer.
        pose.pushPose();
        pose.translate(0.0D, 0.0D, -stroke);
        renderModel(piston, useShortModel ? HEAD_SHORT : HEAD, pose, buffers, packedLight, packedOverlay);
        pose.popPose();
        pose.popPose();
    }

    private static void rotateToFacing(PoseStack pose, Direction facing) {
        pose.translate(0.5D, 0.5D, 0.5D);
        switch (facing) {
            case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
            case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90.0F));
            case UP -> pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            default -> {
            }
        }
        pose.translate(-0.5D, -0.5D, -0.5D);
    }

    private static void renderModel(ThreeStagePistonBlockEntity piston, ResourceLocation modelId,
                                   PoseStack pose, MultiBufferSource buffers, int packedLight,
                                   int packedOverlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(modelId);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(
                pose.last(),
                buffers.getBuffer(RenderType.solid()),
                piston.getBlockState(),
                model,
                1.0F, 1.0F, 1.0F,
                packedLight,
                packedOverlay
        );
    }
}
