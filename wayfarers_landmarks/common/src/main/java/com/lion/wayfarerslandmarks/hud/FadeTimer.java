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
}
