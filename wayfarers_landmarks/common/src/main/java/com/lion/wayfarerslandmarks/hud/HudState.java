package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.minecraft.util.Identifier;

public final class HudState {
    private static volatile LandmarkPayload current;
    private static volatile long shownAtNanos;
    private static volatile long leftAtNanos = -1;

    private HudState() {}

    public static void show(LandmarkPayload payload) {
        current = payload;
        shownAtNanos = System.nanoTime();
        leftAtNanos = -1;
    }

    /// Ignored once the player has already moved on to a different structure than the one that is leaving.
    public static void leave(Identifier structureId) {
        if (current == null || !current.structureId().equals(structureId)) return;
        leftAtNanos = System.nanoTime();
    }

    /// Drops any shown or fading structure at once, so a stale line never survives into a new session.
    public static void reset() {
        current = null;
        leftAtNanos = -1;
    }

    public static LandmarkPayload current() {
        return current;
    }

    public static boolean isLeaving() {
        return leftAtNanos >= 0;
    }

    public static float ticksElapsed() {
        return current == null ? 0f : (System.nanoTime() - shownAtNanos) / 50_000_000f;
    }

    public static float ticksSinceLeft() {
        return leftAtNanos < 0 ? 0f : (System.nanoTime() - leftAtNanos) / 50_000_000f;
    }
}
