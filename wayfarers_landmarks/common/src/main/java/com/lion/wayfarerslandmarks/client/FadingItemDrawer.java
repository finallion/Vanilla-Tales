package com.lion.wayfarerslandmarks.client;

import net.minecraft.block.SkullBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.util.Map;

/// Draws a GUI item like DrawContext.drawItem, but through blending layers, so the icon fades with its text.
/// Vanilla draws block and chest icons with cutout layers, which ignore alpha until they vanish at once.
final class FadingItemDrawer {
    private static final Identifier ZOMBIE_SKULL_TEXTURE = new Identifier("textures/entity/zombie/zombie.png");

    private static Map<RenderLayer, RenderLayer> blendingLayers;

    private FadingItemDrawer() {}

    static void draw(DrawContext context, ItemStack stack, int x, int y, float scale, float alpha) {
        MinecraftClient client = MinecraftClient.getInstance();
        BakedModel model = client.getItemRenderer().getModel(stack, null, null, 0);
        Map<RenderLayer, RenderLayer> layers = blendingLayers();
        VertexConsumerProvider.Immediate immediate = context.getVertexConsumers();
        VertexConsumerProvider blending = layer -> immediate.getBuffer(layers.getOrDefault(layer, layer));

        MatrixStack matrices = context.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1f);
        matrices.translate(8, 8, 150);
        matrices.multiplyPositionMatrix(new Matrix4f().scaling(1f, -1f, 1f));
        matrices.scale(16f, 16f, 16f);
        boolean flat = !model.isSideLit();

        if (flat) {
            DiffuseLighting.disableGuiDepthLighting();
        }

        context.setShaderColor(1f, 1f, 1f, alpha);
        client.getItemRenderer().renderItem(
                stack,
                ModelTransformationMode.GUI,
                false,
                matrices,
                blending,
                LightmapTextureManager.MAX_LIGHT_COORDINATE,
                OverlayTexture.DEFAULT_UV,
                model
        );
        context.draw();
        context.setShaderColor(1f, 1f, 1f, 1f);

        if (flat) {
            DiffuseLighting.enableGuiDepthLighting();
        }

        matrices.pop();
    }

    /// Covers the layers of the hint icons: block items, the chest renderer and the zombie head.
    private static Map<RenderLayer, RenderLayer> blendingLayers() {
        if (blendingLayers == null) {
            blendingLayers = Map.of(
                    TexturedRenderLayers.getEntityCutout(), TexturedRenderLayers.getEntityTranslucentCull(),
                    TexturedRenderLayers.getChest(), RenderLayer.getEntityTranslucentCull(TexturedRenderLayers.CHEST_ATLAS_TEXTURE),
                    SkullBlockEntityRenderer.getRenderLayer(SkullBlock.Type.ZOMBIE, null), RenderLayer.getEntityTranslucent(ZOMBIE_SKULL_TEXTURE)
            );
        }

        return blendingLayers;
    }
}
