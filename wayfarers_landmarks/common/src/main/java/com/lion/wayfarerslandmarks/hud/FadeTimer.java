package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.config.HudConfig;

public final class FadeTimer {
    private FadeTimer() {}

    public static boolean isFinished(HudConfig config, float ticksElapsed) {
        return ticksElapsed > config.fadeInTicks + config.holdTicks + config.fadeOutTicks;
    }

    public static float alpha(HudConfig config, float ticksElapsed) {
        if (ticksElapsed < config.fadeInTicks) {
            return config.fadeInTicks <= 0 ? 1f : ticksElapsed / config.fadeInTicks;
        }
        float afterHold = ticksElapsed - config.fadeInTicks - config.holdTicks;
        if (afterHold <= 0) return 1f;
        if (config.fadeOutTicks <= 0) return 0f;
        return Math.max(0f, 1f - afterHold / config.fadeOutTicks);
    }

    /// Only fades in, then stays fully visible; used while the intro is about to hand off to the pinned line.
    public static float fadeInAlpha(HudConfig config, float ticksElapsed) {
        if (ticksElapsed >= config.fadeInTicks) return 1f;
        return config.fadeInTicks <= 0 ? 1f : ticksElapsed / config.fadeInTicks;
    }

    public static float leaveAlpha(HudConfig config, float ticksSinceLeft) {
        if (config.fadeOutTicks <= 0) return 0f;
        return Math.max(0f, 1f - ticksSinceLeft / config.fadeOutTicks);
    }
}
