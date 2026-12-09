package com.lion.wayfarerslandmarks.client;

import com.lion.wayfarerslandmarks.mixin.client.DrawContextAccessor;
import com.lion.wayfarerslandmarks.mixin.client.SpecialGuiElementRendererAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.render.state.TexturedQuadGuiElementRenderState;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.texture.TextureSetup;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/// Draws a GUI item as its own picture-in-picture element with a fade alpha.
/// Vanilla bakes GUI items into one shared atlas quad that cannot fade.
public final class FadingItemDrawer {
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
            boolean flat = !itemState.isSideLit();
            client.gameRenderer.getDiffuseLighting().setShaderLights(flat ? DiffuseLighting.Type.ITEMS_FLAT : DiffuseLighting.Type.ITEMS_3D);
            RenderDispatcher dispatcher = client.gameRenderer.getEntityRenderDispatcher();
            itemState.render(matrices, dispatcher.getQueue(), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, 0);
            dispatcher.render();
            client.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ITEMS_3D);
        }

        @Override
        protected void renderElement(FadingIconGuiElementRenderState state, GuiRenderState renderState) {
            int channel = Math.round(Math.max(0f, Math.min(1f, state.alpha())) * 255f);
            int tint = channel << 24 | channel << 16 | channel << 8 | channel;
            renderState.addSimpleElementToCurrentLayer(new TexturedQuadGuiElementRenderState(
                    RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                    TextureSetup.of(
                            ((SpecialGuiElementRendererAccessor) (Object) this).wayfarersLandmarks$getTextureView(),
                            RenderSystem.getSamplerCache().getRepeated(FilterMode.NEAREST)
                    ),
                    state.pose(),
                    state.x1(),
                    state.y1(),
                    state.x2(),
                    state.y2(),
                    0f,
                    1f,
                    1f,
                    0f,
                    tint,
                    state.scissorArea(),
                    null
            ));
        }

        @Override
        protected String getName() {
            return "wayfarers_landmarks_icon";
        }
    }
}
