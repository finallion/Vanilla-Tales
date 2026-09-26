package com.lion.wayfarerslandmarks.client;

import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.FadeTimer;
import com.lion.wayfarerslandmarks.hud.HudState;
import com.lion.wayfarerslandmarks.hud.HudToggles;
import com.lion.wayfarerslandmarks.hud.IconAtlas;
import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import com.lion.wayfarerslandmarks.structure.BiomeCategoryNames;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

/// Draws the RPG-style landmark title. Each loader's HUD event calls this once per frame.
public final class LandmarkHudRenderer {
    /// Matches vanilla's own title alpha cutoff, so a near-zero alpha never flashes fully opaque text.
    private static final float MIN_VISIBLE_ALPHA = 8f / 255f;

    private static Boolean travelersTitlesLoaded;

    private LandmarkHudRenderer() {}

    public static void render(DrawContext context) {
        LandmarkPayload payload = HudState.current();
        if (payload == null) return;
        HudConfig config = HudConfig.get();
        float elapsed = HudState.ticksElapsed();
        if (FadeTimer.isFinished(config, elapsed)) return;
        float alpha = FadeTimer.alpha(config, elapsed);
        if (alpha < MIN_VISIBLE_ALPHA) return;

        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer textRenderer = client.textRenderer;
        int centerX = client.getWindow().getScaledWidth() / 2 + config.offsetX;
        int y = config.offsetY;
        MatrixStack matrices = context.getMatrices();

        matrices.push();
        matrices.translate(centerX, y, 0);
        matrices.scale(config.titleScale, config.titleScale, 1f);
        context.drawCenteredTextWithShadow(textRenderer, payload.title(), 0, 0, withAlpha(config.titleColor, alpha));
        matrices.pop();
        y += (int) (textRenderer.fontHeight * config.titleScale) + 2;

        if (!payload.subtitle().getString().isEmpty()) {
            matrices.push();
            matrices.translate(centerX, y, 0);
            matrices.scale(config.subtitleScale, config.subtitleScale, 1f);
            context.drawCenteredTextWithShadow(textRenderer, payload.subtitle(), 0, 0, withAlpha(config.subtitleColor, alpha));
            matrices.pop();
            y += (int) (textRenderer.fontHeight * config.subtitleScale) + 4;
        }

        List<Hint> visible = payload.hints().stream().filter(hint -> HudToggles.enabled(config, hint.type())).toList();
        if (visible.isEmpty()) return;
        y = renderIcons(context, textRenderer, visible, config, centerX, y, alpha);
        if (!skipDetails(config)) renderDetails(context, textRenderer, visible, centerX, y, alpha);
    }

    /// Traveler's Titles draws its own title in the same screen area, so its detail lines are dropped instead.
    private static boolean skipDetails(HudConfig config) {
        if (!config.avoidTravelersTitlesOverlap) return false;
        if (travelersTitlesLoaded == null) travelersTitlesLoaded = ModPresence.isLoaded("travelerstitles");
        return travelersTitlesLoaded;
    }

    private static int renderIcons(DrawContext context, TextRenderer textRenderer, List<Hint> visible,
                                    HudConfig config, int centerX, int y, float alpha) {
        int gap = 4;
        int totalWidth = visible.size() * config.iconSize + (visible.size() - 1) * gap;
        int x = centerX - totalWidth / 2;
        int textureWidth = IconAtlas.COLUMNS * IconAtlas.CELL_SIZE;
        int textColor = withAlpha(0xFFFFFF, alpha);

        RenderSystem.enableBlend();
        for (Hint hint : visible) {
            context.setShaderColor(1f, 1f, 1f, alpha);
            context.drawTexture(IconAtlas.TEXTURE, x, y, config.iconSize, config.iconSize,
                    IconAtlas.u(hint.type()), 0, IconAtlas.CELL_SIZE, IconAtlas.CELL_SIZE, textureWidth, IconAtlas.CELL_SIZE);
            context.setShaderColor(1f, 1f, 1f, 1f);
            if (hint.count() > 0) {
                context.drawCenteredTextWithShadow(textRenderer, String.valueOf(hint.count()),
                        x + config.iconSize / 2, y + config.iconSize + 1, textColor);
            }
            x += config.iconSize + gap;
        }
        RenderSystem.disableBlend();
        return y + config.iconSize + textRenderer.fontHeight + 3;
    }

    /// Spells out what a hint's icon only hints at, such as the biome name or the monster types.
    private static void renderDetails(DrawContext context, TextRenderer textRenderer, List<Hint> visible,
                                       int centerX, int y, float alpha) {
        int color = withAlpha(0xE0E0E0, alpha);
        for (Hint hint : visible) {
            if (hint.detail().isEmpty()) continue;
            Text label = Text.translatable("wayfarers_landmarks.hint." + hint.type().name().toLowerCase(Locale.ROOT));
            Text detail = hint.type() == HintType.BIOME ? BiomeCategoryNames.titleFor(hint.detail()) : Text.literal(hint.detail());
            Text line = label.copy().append(": ").append(detail);
            context.drawCenteredTextWithShadow(textRenderer, line, centerX, y, color);
            y += textRenderer.fontHeight + 1;
        }
    }

    private static int withAlpha(int rgb, float alpha) {
        return ((int) (alpha * 255f) << 24) | (rgb & 0xFFFFFF);
    }
}
