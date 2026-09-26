package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;

public final class HudState {
    private static volatile LandmarkPayload current;
    private static volatile long shownAtNanos;

    private HudState() {}

    public static void show(LandmarkPayload payload) {
        current = payload;
        shownAtNanos = System.nanoTime();
    }

    public static LandmarkPayload current() {
        return current;
    }

    public static float ticksElapsed() {
        return current == null ? 0f : (System.nanoTime() - shownAtNanos) / 50_000_000f;
    }
}
