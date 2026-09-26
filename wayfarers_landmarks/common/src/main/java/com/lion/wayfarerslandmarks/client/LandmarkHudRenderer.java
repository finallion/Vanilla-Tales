package com.lion.wayfarerslandmarks.client;

import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.FadeTimer;
import com.lion.wayfarerslandmarks.hud.HintIcons;
import com.lion.wayfarerslandmarks.hud.HudState;
import com.lion.wayfarerslandmarks.hud.HudToggles;
import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import com.lion.wayfarerslandmarks.structure.BiomeCategoryNames;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;

public final class LandmarkHudRenderer {
    /// Matches vanilla's own title alpha cutoff, so a near-zero alpha never flashes fully opaque text.
    private static final float MIN_VISIBLE_ALPHA = 8f / 255f;
    private static final int PINNED_TOP_MARGIN = 4;

    private static Boolean travelersTitlesLoaded;

    private LandmarkHudRenderer() {}

    public static void render(DrawContext context) {
        LandmarkPayload payload = HudState.current();
        if (payload == null) return;
        HudConfig config = HudConfig.get();
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer textRenderer = client.textRenderer;
        int centerX = client.getWindow().getScaledWidth() / 2 + config.offsetX;

        if (HudState.isLeaving()) {
            float alpha = FadeTimer.leaveAlpha(config, HudState.ticksSinceLeft());
            if (alpha < MIN_VISIBLE_ALPHA) return;
            renderPinned(context, textRenderer, payload, config, centerX, alpha);
            return;
        }

        float elapsed = HudState.ticksElapsed();
        if (config.pinAfterIntro) {
            if (elapsed >= config.introSeconds * 20f) {
                renderPinned(context, textRenderer, payload, config, centerX, 1f);
                return;
            }
            renderIntro(context, textRenderer, payload, config, centerX, FadeTimer.fadeInAlpha(config, elapsed));
            return;
        }

        if (FadeTimer.isFinished(config, elapsed)) return;
        float alpha = FadeTimer.alpha(config, elapsed);
        if (alpha < MIN_VISIBLE_ALPHA) return;
        renderIntro(context, textRenderer, payload, config, centerX, alpha);
    }

    private static void renderIntro(DrawContext context, TextRenderer textRenderer, LandmarkPayload payload,
                                     HudConfig config, int centerX, float alpha) {
        MatrixStack matrices = context.getMatrices();
        int y = config.offsetY;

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

    /// One line at the screen top: the structure name, then each active icon and its count, no detail text.
    private static void renderPinned(DrawContext context, TextRenderer textRenderer, LandmarkPayload payload,
                                      HudConfig config, int centerX, float alpha) {
        List<Hint> visible = payload.hints().stream().filter(hint -> HudToggles.enabled(config, hint.type())).toList();
        int gap = 4;
        int rowHeight = Math.max(config.iconSize, textRenderer.fontHeight);
        int titleWidth = textRenderer.getWidth(payload.title());
        int[] countWidths = new int[visible.size()];
        int width = titleWidth;
        for (int i = 0; i < visible.size(); i++) {
            countWidths[i] = visible.get(i).count() > 0 ? textRenderer.getWidth(String.valueOf(visible.get(i).count())) : 0;
            width += gap + config.iconSize + countWidths[i];
        }

        int x = centerX - width / 2;
        int y = PINNED_TOP_MARGIN;
        context.drawTextWithShadow(textRenderer, payload.title(), x, y + (rowHeight - textRenderer.fontHeight) / 2,
                withAlpha(config.titleColor, alpha));
        x += titleWidth;

        float scale = config.iconSize / 16f;
        int countColor = withAlpha(0xFFFFFF, alpha);
        for (int i = 0; i < visible.size(); i++) {
            Hint hint = visible.get(i);
            x += gap;
            context.setShaderColor(1f, 1f, 1f, alpha);
            drawIcon(context, HintIcons.stackFor(hint.type()), x, y + (rowHeight - config.iconSize) / 2, scale);
            context.setShaderColor(1f, 1f, 1f, 1f);
            x += config.iconSize;
            if (countWidths[i] > 0) {
                context.drawTextWithShadow(textRenderer, String.valueOf(hint.count()), x + 1,
                        y + (rowHeight - textRenderer.fontHeight) / 2, countColor);
                x += countWidths[i] + 1;
            }
        }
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
        int textColor = withAlpha(0xFFFFFF, alpha);
        float scale = config.iconSize / 16f;

        for (Hint hint : visible) {
            context.setShaderColor(1f, 1f, 1f, alpha);
            drawIcon(context, HintIcons.stackFor(hint.type()), x, y, scale);
            context.setShaderColor(1f, 1f, 1f, 1f);
            if (hint.count() > 0) {
                context.drawCenteredTextWithShadow(textRenderer, String.valueOf(hint.count()),
                        x + config.iconSize / 2, y + config.iconSize + 1, textColor);
            }
            x += config.iconSize + gap;
        }
        return y + config.iconSize + textRenderer.fontHeight + 3;
    }

    private static void drawIcon(DrawContext context, ItemStack stack, int x, int y, float scale) {
        MatrixStack matrices = context.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1f);
        context.drawItem(stack, 0, 0);
        matrices.pop();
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
