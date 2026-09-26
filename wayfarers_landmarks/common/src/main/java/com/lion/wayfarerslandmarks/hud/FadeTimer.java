package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.config.HudConfig;
import net.minecraft.util.math.MathHelper;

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

    /// How far the pinned line has glided from the intro's spot to the top edge, 0 to 1, over the same fade-out.
    public static float glideProgress(HudConfig config, float ticksElapsed) {
        float glideStart = config.fadeInTicks + config.holdTicks;
        if (config.fadeOutTicks <= 0) return ticksElapsed >= glideStart ? 1f : 0f;
        return MathHelper.clamp((ticksElapsed - glideStart) / config.fadeOutTicks, 0f, 1f);
    }

    public static float leaveAlpha(HudConfig config, float ticksSinceLeft) {
        if (config.fadeOutTicks <= 0) return 0f;
        return Math.max(0f, 1f - ticksSinceLeft / config.fadeOutTicks);
    }
}
