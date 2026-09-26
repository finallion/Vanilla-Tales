package com.lion.raidaftermath.recording;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.HashSet;
import java.util.Set;

/// Positions a raid_aftermath event just recorded, exempt from item and XP drops for the rest of
/// that world's current tick. Explosions and the ravager never nest, so one scope per thread is
/// enough; a scope a skipped RETURN left open is inert once the tick or world no longer matches,
/// and the world-tick handler clears it as a safety net.
public final class DropSuppression {
    private static final ThreadLocal<Scope> ACTIVE = new ThreadLocal<>();

    private DropSuppression() {}

    public static void begin(ServerWorld world) {
        ACTIVE.set(new Scope(world, world.getTime()));
    }

    public static void add(BlockPos pos) {
        Scope scope = ACTIVE.get();
        if (scope != null) scope.positions.add(pos.asLong());
    }

    public static void addAll(Set<Long> positions) {
        Scope scope = ACTIVE.get();
        if (scope != null) scope.positions.addAll(positions);
    }

    public static void end() {
        ACTIVE.remove();
    }

    /// For a check made inside the same call that began the scope, where the world is already implied.
    public static boolean isSuppressed(BlockPos pos) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.positions.contains(pos.asLong());
    }

    /// For a check reachable from any code path; suppresses only for the scope's own world and tick.
    public static boolean isSuppressed(ServerWorld world, BlockPos pos) {
        Scope scope = ACTIVE.get();
        return scope != null && scope.world == world && scope.time == world.getTime() && scope.positions.contains(pos.asLong());
    }

    private static final class Scope {
        final ServerWorld world;
        final long time;
        final Set<Long> positions = new HashSet<>();

        Scope(ServerWorld world, long time) {
            this.world = world;
            this.time = time;
        }
    }
}
