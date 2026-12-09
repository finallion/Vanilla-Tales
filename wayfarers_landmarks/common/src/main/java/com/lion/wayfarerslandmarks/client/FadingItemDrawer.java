package com.lion.wayfarerslandmarks.client;

import com.lion.wayfarerslandmarks.mixin.client.DrawContextAccessor;
import net.minecraft.block.SkullBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.SkullBlockEntityRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/// Draws a GUI item as its own picture-in-picture element with a fade alpha.
/// Vanilla bakes GUI items into one shared atlas quad that cannot fade.
/// This class renders each icon into its own small texture instead.
public final class FadingItemDrawer {
    private static final Identifier ZOMBIE_SKULL_TEXTURE = Identifier.of("textures/entity/zombie/zombie.png");

    private static Map<RenderLayer, RenderLayer> blendingLayers;

    private FadingItemDrawer() {}

    static void draw(DrawContext context, ItemStack stack, int x, int y, float scale, float alpha) {
        if (stack.isEmpty()) {
            return;
        }

        int size = Math.round(scale * 16f);

        if (size <= 0) {
            return;
        }

        GuiRenderState state = ((DrawContextAccessor) context).wayfarersLandmarks$getState();
        state.addSpecialElement(new FadingIconGuiElementRenderState(stack, x, y, x + size, y + size, size, alpha));
    }

    public static Class<FadingIconGuiElementRenderState> stateClass() {
        return FadingIconGuiElementRenderState.class;
    }

    public static SpecialGuiElementRenderer<FadingIconGuiElementRenderState> newRenderer(
            VertexConsumerProvider.Immediate vertexConsumers
    ) {
        return new FadingIconGuiElementRenderer(vertexConsumers);
    }

    /// Covers the layers of the hint icons: block items, the chest renderer and the zombie head.
    private static Map<RenderLayer, RenderLayer> blendingLayers() {
        if (blendingLayers == null) {
            blendingLayers = Map.of(
                    TexturedRenderLayers.getEntityCutout(), RenderLayer.getItemEntityTranslucentCull(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE),
                    RenderLayer.getEntitySolid(TexturedRenderLayers.CHEST_ATLAS_TEXTURE), RenderLayer.getItemEntityTranslucentCull(TexturedRenderLayers.CHEST_ATLAS_TEXTURE),
                    SkullBlockEntityRenderer.getRenderLayer(SkullBlock.Type.ZOMBIE, null), RenderLayer.getEntityTranslucent(ZOMBIE_SKULL_TEXTURE)
            );
        }

        return blendingLayers;
    }

    public record FadingIconGuiElementRenderState(
            ItemStack stack,
            int x1,
            int y1,
            int x2,
            int y2,
            float scale,
            float alpha,
            @Nullable ScreenRect scissorArea,
            @Nullable ScreenRect bounds
    ) implements SpecialGuiElementRenderState {
        FadingIconGuiElementRenderState(ItemStack stack, int x1, int y1, int x2, int y2, float scale, float alpha) {
            this(stack, x1, y1, x2, y2, scale, alpha, null, SpecialGuiElementRenderState.createBounds(x1, y1, x2, y2, null));
        }
    }

    private static final class FadingIconGuiElementRenderer extends SpecialGuiElementRenderer<FadingIconGuiElementRenderState> {
        FadingIconGuiElementRenderer(VertexConsumerProvider.Immediate vertexConsumers) {
            super(vertexConsumers);
        }

        @Override
        public Class<FadingIconGuiElementRenderState> getElementClass() {
            return FadingIconGuiElementRenderState.class;
        }

        @Override
        protected float getYOffset(int height, int windowScaleFactor) {
            return height / 2.0F;
        }

        @Override
        protected void render(FadingIconGuiElementRenderState state, MatrixStack matrices) {
            MinecraftClient client = MinecraftClient.getInstance();
            ItemRenderState itemState = new ItemRenderState();
            client.getItemModelManager().clearAndUpdate(itemState, state.stack(), ItemDisplayContext.GUI, null, null, 0);

            if (itemState.isEmpty()) {
                return;
            }

            matrices.scale(1f, -1f, -1f);
            Map<RenderLayer, RenderLayer> layers = blendingLayers();
            float alpha = state.alpha();
            VertexConsumerProvider blending = layer ->
                    new AlphaVertexConsumer(this.vertexConsumers.getBuffer(layers.getOrDefault(layer, layer)), alpha);

            boolean flat = !itemState.isSideLit();
            client.gameRenderer.getDiffuseLighting().setShaderLights(flat ? DiffuseLighting.Type.ITEMS_FLAT : DiffuseLighting.Type.ITEMS_3D);
            itemState.render(matrices, blending, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV);
            client.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ITEMS_3D);
        }

        @Override
        protected String getName() {
            return "wayfarers_landmarks_icon";
        }
    }

    private static final class AlphaVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final float alpha;

        AlphaVertexConsumer(VertexConsumer delegate, float alpha) {
            this.delegate = delegate;
            this.alpha = alpha;
        }

        @Override
        public VertexConsumer vertex(float x, float y, float z) {
            delegate.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int vertexAlpha) {
            delegate.color(red, green, blue, Math.round(vertexAlpha * alpha));
            return this;
        }

        @Override
        public VertexConsumer texture(float u, float v) {
            delegate.texture(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlay(int u, int v) {
            delegate.overlay(u, v);
            return this;
        }

        @Override
        public VertexConsumer light(int u, int v) {
            delegate.light(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            delegate.normal(x, y, z);
            return this;
        }
    }
}
