package com.moonlightc.limen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.moonlightc.limen.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Re-renders marked pixels from selected item textures at full brightness.
 * The mask is sampled through the same baked geometry and UV layout as the base item.
 */
public final class ItemGlowmaskRenderer {
    private static final int UV0_OFFSET = 4;

    private ItemGlowmaskRenderer() {
    }

    public static void render(PoseStack poseStack, List<BakedQuad> quads, ItemStack stack, int overlay) {
        if (stack.isEmpty() || !supportsGlowmask(stack)) {
            return;
        }

        TextureAtlas atlas = Minecraft.getInstance().getModelManager()
                .getAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS);
        VertexConsumer emissiveConsumer = Minecraft.getInstance().renderBuffers().bufferSource()
                .getBuffer(RenderType.entityTranslucentEmissive(atlas.location()));
        PoseStack.Pose pose = poseStack.last();
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sourceSprite = quad.getSprite();
            ResourceLocation sourceTexture = sourceSprite.contents().name();
            ResourceLocation maskLocation = ResourceLocation.fromNamespaceAndPath(
                    sourceTexture.getNamespace(), sourceTexture.getPath() + "_glowmask");
            TextureAtlasSprite maskSprite = atlas.getSprite(maskLocation);

            // getSprite returns the atlas missing texture for an unregistered location.
            if (!maskSprite.contents().name().equals(maskLocation)) {
                continue;
            }

            BakedQuad emissiveQuad = remapQuad(quad, sourceSprite, maskSprite);
            if (emissiveQuad == null) {
                continue;
            }
            emissiveConsumer.putBulkData(pose, emissiveQuad, 1.0F, 1.0F, 1.0F,
                    LightTexture.FULL_BRIGHT, overlay);
        }
    }

    private static boolean supportsGlowmask(ItemStack stack) {
        return stack.is(ModItems.CHARGED_COIL_ARROW.get())
                || stack.is(ModItems.ELECTROMAGNETIC_CROSSBOW.get())
                || stack.is(ModItems.POWERED_POLEARM.get())
                || stack.is(ModItems.ROYAL_POLEARM.get());
    }

    private static BakedQuad remapQuad(BakedQuad source, TextureAtlasSprite sourceSprite,
                                       TextureAtlasSprite maskSprite) {
        int[] vertices = source.getVertices().clone();
        int stride = vertices.length / 4;
        if (vertices.length % 4 != 0 || stride < UV0_OFFSET + 2) {
            return null;
        }

        float sourceUWidth = sourceSprite.getU1() - sourceSprite.getU0();
        float sourceVHeight = sourceSprite.getV1() - sourceSprite.getV0();
        for (int vertex = 0; vertex < 4; vertex++) {
            int uvIndex = vertex * stride + UV0_OFFSET;
            float u = Float.intBitsToFloat(vertices[uvIndex]);
            float v = Float.intBitsToFloat(vertices[uvIndex + 1]);
            float localU = (u - sourceSprite.getU0()) / sourceUWidth;
            float localV = (v - sourceSprite.getV0()) / sourceVHeight;

            vertices[uvIndex] = Float.floatToRawIntBits(localU * (maskSprite.getU1() - maskSprite.getU0())
                    + maskSprite.getU0());
            vertices[uvIndex + 1] = Float.floatToRawIntBits(localV * (maskSprite.getV1() - maskSprite.getV0())
                    + maskSprite.getV0());
        }

        return new BakedQuad(vertices, source.getTintIndex(), source.getDirection(), maskSprite,
                false, false);
    }
}
