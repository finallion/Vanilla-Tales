package com.lion.golempatrol.goal;

/// Detects a golem that gets no closer to its target, so no goal pushes against an obstacle for long.
final class Progress {
    private static final int WINDOW = 60;
    private static final double MIN_GAIN = 1.0;

    private double bestDistance = Double.MAX_VALUE;
    private long bestTick;

    void reset(long time) {
        this.bestDistance = Double.MAX_VALUE;
        this.bestTick = time;
    }

    boolean isStuck(double distance, long time) {
        if (distance < this.bestDistance - MIN_GAIN) {
            this.bestDistance = distance;
            this.bestTick = time;
            return false;
        }

        return time - this.bestTick >= WINDOW;
    }
}
