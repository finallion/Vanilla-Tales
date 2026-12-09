package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;

/// Client-thread only: packets and HUD rendering both run there.
public final class HudState {
    private static LandmarkPayload current;
    private static boolean withIntro;
    private static long shownAtNanos;
    private static long leftAtNanos = -1;
    private static float ticksElapsedAtLeave;

    private HudState() {}

    public static void accept(LandmarkPayload payload) {
        switch (payload.kind()) {
            case INTRO -> show(payload, true);
            case PINNED -> show(payload, false);
            case UPDATE -> update(payload);
            case LEAVE -> leave();
        }
    }

    private static void show(LandmarkPayload payload, boolean intro) {
        current = payload;
        withIntro = intro;
        shownAtNanos = System.nanoTime();
        leftAtNanos = -1;
    }

    /// Swaps the hint counts in place, so a running fade or intro does not start again.
    private static void update(LandmarkPayload payload) {
        if (current == null || isLeaving() || !current.structureId().equals(payload.structureId())) {
            show(payload, false);
            return;
        }

        current = payload;
    }

    /// Freezes the pinned text. The renderer fades it out.
    private static void leave() {
        if (current == null || isLeaving()) {
            return;
        }

        ticksElapsedAtLeave = ticksElapsed();
        leftAtNanos = System.nanoTime();
    }

    public static void reset() {
        current = null;
        leftAtNanos = -1;
    }

    public static LandmarkPayload current() {
        return current;
    }

    public static boolean hasIntro() {
        return withIntro;
    }

    public static boolean isLeaving() {
        return leftAtNanos >= 0;
    }

    public static float ticksElapsed() {
        if (isLeaving()) {
            return ticksElapsedAtLeave;
        }

        return current == null ? 0f : (System.nanoTime() - shownAtNanos) / 50_000_000f;
    }

    /// The intro keeps its own clock after a leave, so it always plays to the end.
    public static float introTicks() {
        return current == null ? 0f : (System.nanoTime() - shownAtNanos) / 50_000_000f;
    }

    public static float ticksSinceLeft() {
        return leftAtNanos < 0 ? 0f : (System.nanoTime() - leftAtNanos) / 50_000_000f;
    }
}
