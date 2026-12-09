package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.config.HudConfig;
import net.minecraft.util.math.MathHelper;

public final class FadeTimer {
    private FadeTimer() {}

    public static float introAlpha(HudConfig config, float ticksElapsed) {
        if (ticksElapsed < config.fadeInTicks) {
            return config.fadeInTicks <= 0 ? 1f : ticksElapsed / config.fadeInTicks;
        }

        float afterHold = ticksElapsed - config.fadeInTicks - config.holdTicks;

        if (afterHold <= 0) {
            return 1f;
        }

        if (config.fadeOutTicks <= 0) {
            return 0f;
        }

        return Math.max(0f, 1f - afterHold / config.fadeOutTicks);
    }

    public static float pinnedAlpha(HudConfig config, float ticksElapsed, boolean afterIntro) {
        float start = afterIntro ? config.fadeInTicks + config.holdTicks + config.fadeOutTicks : 0f;

        if (config.fadeInTicks <= 0) {
            return ticksElapsed >= start ? 1f : 0f;
        }

        return MathHelper.clamp((ticksElapsed - start) / config.fadeInTicks, 0f, 1f);
    }

    public static float leaveAlpha(HudConfig config, float ticksSinceLeft) {
        if (config.fadeOutTicks <= 0) {
            return 0f;
        }

        return Math.max(0f, 1f - ticksSinceLeft / config.fadeOutTicks);
    }
}
