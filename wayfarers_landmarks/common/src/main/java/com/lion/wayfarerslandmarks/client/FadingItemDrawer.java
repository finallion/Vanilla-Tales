package com.lion.wayfarerslandmarks.client;

import com.lion.wayfarerslandmarks.mixin.client.DrawContextAccessor;
import com.lion.wayfarerslandmarks.mixin.client.SpecialGuiElementRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import org.jetbrains.annotations.Nullable;

/// Draws a GUI item as its own picture-in-picture element with a fade alpha.
/// Vanilla bakes GUI items into one shared atlas quad that cannot fade.
public final class FadingItemDrawer {
    private FadingItemDrawer() {}

    static void draw(GuiGraphicsExtractor context, ItemStack stack, int x, int y, float scale, float alpha) {
        if (stack.isEmpty()) {
            return;
        }

        int size = Math.round(scale * 16f);

        if (size <= 0) {
            return;
        }

        GuiRenderState state = ((DrawContextAccessor) context).wayfarersLandmarks$getState();
        state.addPicturesInPictureState(new FadingIconGuiElementRenderState(stack, x, y, x + size, y + size, size, alpha));
    }

    public static Class<FadingIconGuiElementRenderState> stateClass() {
        return FadingIconGuiElementRenderState.class;
    }

    public static PictureInPictureRenderer<FadingIconGuiElementRenderState> newRenderer(
            MultiBufferSource.BufferSource vertexConsumers
    ) {
        return new FadingIconGuiElementRenderer(vertexConsumers);
    }

    public record FadingIconGuiElementRenderState(
            ItemStack stack,
            int x0,
            int y0,
            int x1,
            int y1,
            float scale,
            float alpha,
            @Nullable ScreenRectangle scissorArea,
            @Nullable ScreenRectangle bounds
    ) implements PictureInPictureRenderState {
        FadingIconGuiElementRenderState(ItemStack stack, int x0, int y0, int x1, int y1, float scale, float alpha) {
            this(stack, x0, y0, x1, y1, scale, alpha, null, PictureInPictureRenderState.getBounds(x0, y0, x1, y1, null));
        }
    }

    private static final class FadingIconGuiElementRenderer extends PictureInPictureRenderer<FadingIconGuiElementRenderState> {
        FadingIconGuiElementRenderer(MultiBufferSource.BufferSource vertexConsumers) {
            super(vertexConsumers);
        }

        @Override
        public Class<FadingIconGuiElementRenderState> getRenderStateClass() {
            return FadingIconGuiElementRenderState.class;
        }

        @Override
        protected float getTranslateY(int height, int windowScaleFactor) {
            return height / 2.0F;
        }

        @Override
        protected void renderToTexture(FadingIconGuiElementRenderState state, PoseStack matrices) {
            Minecraft client = Minecraft.getInstance();
            ItemStackRenderState itemState = new ItemStackRenderState();
            client.getItemModelResolver().updateForTopItem(itemState, state.stack(), ItemDisplayContext.GUI, null, null, 0);

            if (itemState.isEmpty()) {
                return;
            }

            matrices.scale(1f, -1f, -1f);
            boolean flat = !itemState.usesBlockLight();
            client.gameRenderer.getLighting().setupFor(flat ? Lighting.Entry.ITEMS_FLAT : Lighting.Entry.ITEMS_3D);
            FeatureRenderDispatcher dispatcher = client.gameRenderer.getFeatureRenderDispatcher();
            itemState.submit(matrices, dispatcher.getSubmitNodeStorage(), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            dispatcher.renderAllFeatures();
            client.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
        }

        @Override
        protected void blitTexture(FadingIconGuiElementRenderState state, GuiRenderState renderState) {
            int channel = Math.round(Math.max(0f, Math.min(1f, state.alpha())) * 255f);
            int tint = channel << 24 | channel << 16 | channel << 8 | channel;
            renderState.addBlitToCurrentLayer(new BlitRenderState(
                    RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                    TextureSetup.singleTexture(
                            ((SpecialGuiElementRendererAccessor) (Object) this).wayfarersLandmarks$getTextureView(),
                            RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)
                    ),
                    state.pose(),
                    state.x0(),
                    state.y0(),
                    state.x1(),
                    state.y1(),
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
        protected String getTextureLabel() {
            return "wayfarers_landmarks_icon";
        }
    }
}
