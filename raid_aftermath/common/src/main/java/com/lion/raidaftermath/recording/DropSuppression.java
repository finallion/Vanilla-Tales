package com.lion.raidaftermath.recording;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

/// Positions a raid_aftermath event just recorded, exempt from item and XP drops for the rest of
/// that world's current tick. begin() pushes a scope and end() pops it, so an explosion that
/// triggers another explosion keeps both scopes active. isSuppressed(BlockPos) checks only the
/// top scope, and only while its tick still matches, so a scope a skipped RETURN left open goes
/// inert on the next tick even before the world-tick handler clears the stack.
public final class DropSuppression {
    private static final ThreadLocal<Deque<Scope>> ACTIVE = ThreadLocal.withInitial(ArrayDeque::new);

    private DropSuppression() {}

    public static void begin(ServerWorld world) {
        ACTIVE.get().push(new Scope(world, world.getTime()));
    }

    public static void add(BlockPos pos) {
        Scope scope = ACTIVE.get().peek();
        if (scope != null) scope.positions.add(pos.asLong());
    }

    public static void addAll(Set<Long> positions) {
        Scope scope = ACTIVE.get().peek();
        if (scope != null) scope.positions.addAll(positions);
    }

    public static void end() {
        Deque<Scope> stack = ACTIVE.get();
        if (!stack.isEmpty()) stack.pop();
    }

    /// Drops every scope on this thread, a safety net for one a mixin's RETURN never reached.
    public static void clear() {
        ACTIVE.get().clear();
    }

    /// For a check made inside the same call that began the scope, where the world is already implied.
    public static boolean isSuppressed(BlockPos pos) {
        Scope scope = ACTIVE.get().peek();
        return scope != null && scope.time == scope.world.getTime() && scope.positions.contains(pos.asLong());
    }

    /// For a check reachable from any code path; suppresses only for a scope's own world and tick.
    public static boolean isSuppressed(ServerWorld world, BlockPos pos) {
        for (Scope scope : ACTIVE.get()) {
            if (scope.world == world && scope.time == world.getTime() && scope.positions.contains(pos.asLong())) return true;
        }
        return false;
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
