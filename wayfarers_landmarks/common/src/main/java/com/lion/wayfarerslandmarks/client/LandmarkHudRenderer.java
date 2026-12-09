package com.lion.wayfarerslandmarks.client;

import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.FadeTimer;
import com.lion.wayfarerslandmarks.hud.HintIcons;
import com.lion.wayfarerslandmarks.hud.HintWords;
import com.lion.wayfarerslandmarks.hud.HudState;
import com.lion.wayfarerslandmarks.hud.HudToggles;
import com.lion.wayfarerslandmarks.mixin.client.BossBarHudAccessor;
import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.platform.ModPresence;
import com.lion.wayfarerslandmarks.structure.BiomeCategoryNames;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

import java.util.List;
import java.util.Locale;

public final class LandmarkHudRenderer {
    /// Matches vanilla's own title alpha cutoff, so a near-zero alpha never flashes fully opaque text.
    private static final float MIN_VISIBLE_ALPHA = 8f / 255f;
    private static final int PINNED_TOP_MARGIN = 4;
    private static final int BOSS_BAR_FIRST_Y = 12;
    private static final int BOSS_BAR_STEP = 19;
    private static final float LABEL_SCALE = 0.75f;

    private static Boolean travelersTitlesLoaded;

    private LandmarkHudRenderer() {}

    public static void render(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.options.hudHidden && client.currentScreen == null) {
            return;
        }

        LandmarkPayload payload = HudState.current();

        if (payload == null) {
            return;
        }

        HudConfig config = HudConfig.get();

        float fade = 1f;
        float introAlpha = HudState.hasIntro() ? FadeTimer.introAlpha(config, HudState.introTicks()) : 0f;
        boolean introRunning = HudState.hasIntro()
                && HudState.introTicks() < config.fadeInTicks + config.holdTicks + config.fadeOutTicks;

        if (HudState.isLeaving()) {
            fade = FadeTimer.leaveAlpha(config, HudState.ticksSinceLeft());

            if (fade <= 0f && !introRunning) {
                HudState.reset();
                return;
            }
        }

        TextRenderer textRenderer = client.textRenderer;
        int centerX = client.getWindow().getScaledWidth() / 2 + config.offsetX;
        int bossBarShift = bossBarHeight(client, context.getScaledWindowHeight());
        float elapsed = HudState.ticksElapsed();

        if (introAlpha >= MIN_VISIBLE_ALPHA) {
            renderIntro(context, textRenderer, payload, config, centerX, config.offsetY + bossBarShift, introAlpha);
        }

        if (!config.pinAfterIntro) {
            return;
        }

        float pinnedAlpha = FadeTimer.pinnedAlpha(config, elapsed, HudState.hasIntro()) * fade;

        if (pinnedAlpha >= MIN_VISIBLE_ALPHA) {
            renderPinned(context, textRenderer, payload, config, centerX, PINNED_TOP_MARGIN + bossBarShift, pinnedAlpha);
        }
    }

    /// The height vanilla's boss bars take at the screen top, so the landmark text starts below them.
    private static int bossBarHeight(MinecraftClient client, int screenHeight) {
        int bars = ((BossBarHudAccessor) client.inGameHud.getBossBarHud()).wayfarersLandmarks$getBossBars().size();
        int drawn = 0;
        int y = BOSS_BAR_FIRST_Y;
        // Vanilla stops drawing bars once they reach a third of the screen height.
        while (drawn < bars) {
            drawn++;
            y += BOSS_BAR_STEP;

            if (y >= screenHeight / 3) {
                break;
            }
        }
        return drawn * BOSS_BAR_STEP;
    }

    private static void renderIntro(
            DrawContext context,
            TextRenderer textRenderer,
            LandmarkPayload payload,
            HudConfig config,
            int centerX,
            int y,
            float alpha
    ) {
        Matrix3x2fStack matrices = context.getMatrices();

        matrices.pushMatrix();
        matrices.translate(centerX, y);
        matrices.scale(config.titleScale, config.titleScale);
        context.drawCenteredTextWithShadow(textRenderer, payload.title(), 0, 0, withAlpha(config.titleColor, alpha));
        matrices.popMatrix();
        y += (int) (textRenderer.fontHeight * config.titleScale) + 2;

        if (!payload.subtitle().getString().isEmpty()) {
            matrices.pushMatrix();
            matrices.translate(centerX, y);
            matrices.scale(config.subtitleScale, config.subtitleScale);
            context.drawCenteredTextWithShadow(textRenderer, payload.subtitle(), 0, 0, withAlpha(config.subtitleColor, alpha));
            matrices.popMatrix();
            y += (int) (textRenderer.fontHeight * config.subtitleScale) + 4;
        }

        List<Hint> visible = payload.hints().stream()
                .filter(hint -> HudToggles.enabled(config, hint.type()))
                .toList();

        if (visible.isEmpty()) {
            return;
        }

        y = renderIcons(context, textRenderer, visible, config, centerX, y, alpha);

        if (!skipDetails(config)) {
            renderDetails(context, textRenderer, visible, centerX, y, alpha);
        }
    }

    /// One line at the screen top: the structure name, then each active icon and its count, no detail text.
    private static void renderPinned(
            DrawContext context,
            TextRenderer textRenderer,
            LandmarkPayload payload,
            HudConfig config,
            int centerX,
            int y,
            float alpha
    ) {
        List<Hint> visible = payload.hints().stream()
                .filter(hint -> HudToggles.enabled(config, hint.type()))
                .toList();
        int gap = 4;
        int rowHeight = Math.max(config.iconSize, textRenderer.fontHeight);
        int titleWidth = textRenderer.getWidth(payload.title());
        int[] countWidths = new int[visible.size()];
        int width = titleWidth;
        for (int i = 0; i < visible.size(); i++) {
            countWidths[i] = visible.get(i).count() > 0
                    ? textRenderer.getWidth(String.valueOf(visible.get(i).count()))
                    : 0;
            width += gap + config.iconSize + countWidths[i];
        }

        int x = centerX - width / 2;
        context.drawTextWithShadow(
                textRenderer,
                payload.title(),
                x,
                y + (rowHeight - textRenderer.fontHeight) / 2,
                withAlpha(config.titleColor, alpha)
        );
        x += titleWidth;

        float scale = config.iconSize / 16f;
        int countColor = withAlpha(0xFFFFFF, alpha);
        for (int i = 0; i < visible.size(); i++) {
            Hint hint = visible.get(i);
            x += gap;
            FadingItemDrawer.draw(context, HintIcons.stackFor(hint), x, y + (rowHeight - config.iconSize) / 2, scale, alpha);
            x += config.iconSize;

            if (countWidths[i] > 0) {
                context.drawTextWithShadow(
                        textRenderer,
                        String.valueOf(hint.count()),
                        x + 1,
                        y + (rowHeight - textRenderer.fontHeight) / 2,
                        countColor
                );
                x += countWidths[i] + 1;
            }
        }
    }

    /// Traveler's Titles draws its own title in the same screen area, so its detail lines are dropped instead.
    private static boolean skipDetails(HudConfig config) {
        if (!config.avoidTravelersTitlesOverlap) {
            return false;
        }

        if (travelersTitlesLoaded == null) {
            travelersTitlesLoaded = ModPresence.isLoaded("travelerstitles");
        }

        return travelersTitlesLoaded;
    }

    /// Each icon carries its count with a short word below it, for example "3 traps", not a bare number.
    private static int renderIcons(
            DrawContext context,
            TextRenderer textRenderer,
            List<Hint> visible,
            HudConfig config,
            int centerX,
            int y,
            float alpha
    ) {
        int gap = 6;
        Text[] labels = new Text[visible.size()];
        int[] itemWidths = new int[visible.size()];
        int totalWidth = -gap;
        for (int i = 0; i < visible.size(); i++) {
            Hint hint = visible.get(i);
            int labelWidth = 0;

            if (hint.count() > 0) {
                labels[i] = HintWords.forCount(hint);
                labelWidth = Math.round(textRenderer.getWidth(labels[i]) * LABEL_SCALE);
            }

            itemWidths[i] = Math.max(config.iconSize, labelWidth);
            totalWidth += itemWidths[i] + gap;
        }

        int x = centerX - totalWidth / 2;
        int textColor = withAlpha(0xFFFFFF, alpha);
        float scale = config.iconSize / 16f;

        for (int i = 0; i < visible.size(); i++) {
            int itemCenterX = x + itemWidths[i] / 2;
            FadingItemDrawer.draw(context, HintIcons.stackFor(visible.get(i)), itemCenterX - config.iconSize / 2, y, scale, alpha);

            if (labels[i] != null) {
                Matrix3x2fStack matrices = context.getMatrices();
                matrices.pushMatrix();
                matrices.translate(itemCenterX, y + config.iconSize + 1);
                matrices.scale(LABEL_SCALE, LABEL_SCALE);
                context.drawCenteredTextWithShadow(textRenderer, labels[i], 0, 0, textColor);
                matrices.popMatrix();
            }

            x += itemWidths[i] + gap;
        }
        return y + config.iconSize + Math.round(textRenderer.fontHeight * LABEL_SCALE) + 3;
    }

    /// Spells out what a hint's icon only hints at, such as the biome name or the monster types.
    private static void renderDetails(
            DrawContext context,
            TextRenderer textRenderer,
            List<Hint> visible,
            int centerX,
            int y,
            float alpha
    ) {
        int color = withAlpha(0xE0E0E0, alpha);
        for (Hint hint : visible) {
            if (hint.detail().isEmpty()) {
                continue;
            }

            Text label = Text.translatable("wayfarers_landmarks.hint." + hint.type().name().toLowerCase(Locale.ROOT));
            Text detail = hint.type() == HintType.BIOME ? BiomeCategoryNames.titleFor(hint.detail()) : Text.literal(hint.detail());
            Text line = label.copy().append(": ")
                    .append(detail);
            context.drawCenteredTextWithShadow(textRenderer, line, centerX, y, color);
            y += textRenderer.fontHeight + 1;
        }
    }

    private static int withAlpha(int rgb, float alpha) {
        return ((int) (alpha * 255f) << 24) | (rgb & 0xFFFFFF);
    }
}
