package com.moonlightc.limen.mixin;

import com.moonlightc.limen.client.ItemGlowmaskRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.block.model.BakedQuad;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ItemRenderer.class)
public abstract class ItemRendererGlowmaskMixin {
    @Inject(method = "renderQuadList", at = @At("TAIL"))
    private void limen$renderItemGlowmask(PoseStack poseStack, VertexConsumer vertexConsumer,
                                          List<BakedQuad> quads, ItemStack stack, int light, int overlay,
                                          CallbackInfo ci) {
        ItemGlowmaskRenderer.render(poseStack, quads, stack, overlay);
    }
}
