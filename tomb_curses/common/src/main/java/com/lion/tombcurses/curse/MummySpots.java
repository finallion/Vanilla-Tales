package com.lion.tombcurses.curse;

import net.minecraft.block.AbstractPressurePlateBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

public final class MummySpots {
    private static final int ATTEMPTS = 24;
    private static final int VERTICAL_RANGE = 8;

    private MummySpots() {}

    @Nullable
    public static BlockPos near(
            ServerWorld world,
            ServerPlayerEntity player,
            int minDistance,
            int maxDistance,
            boolean surfaceFallback
    ) {
        Random random = world.getRandom();
        Vec3d look = player.getRotationVector();
        BlockPos anywhere = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            BlockPos column = BlockPos.ofFloored(player.getX() + offsetX, player.getY(), player.getZ() + offsetZ);

            if (world.getChunkManager().getWorldChunk(column.getX() >> 4, column.getZ() >> 4) == null) {
                continue;
            }

            BlockPos spot = standableInColumn(world, column);

            if (spot == null) {
                continue;
            }

            if (look.x * offsetX + look.z * offsetZ < 0.0) {
                return spot;
            }

            if (anywhere == null) {
                anywhere = spot;
            }
        }

        if (!surfaceFallback) {
            return null;
        }

        return anywhere != null ? anywhere : surface(world, player, minDistance, maxDistance);
    }

    @Nullable
    private static BlockPos surface(ServerWorld world, ServerPlayerEntity player, int minDistance, int maxDistance) {
        Random random = world.getRandom();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
            BlockPos column = BlockPos.ofFloored(
                    player.getX() + Math.cos(angle) * distance,
                    0,
                    player.getZ() + Math.sin(angle) * distance
            );

            if (world.getChunkManager().getWorldChunk(column.getX() >> 4, column.getZ() >> 4) == null) {
                continue;
            }

            BlockPos top = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column);

            if (isStandable(world, top)) {
                return top;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos standableInColumn(ServerWorld world, BlockPos column) {
        for (int y = column.getY() + VERTICAL_RANGE; y >= column.getY() - VERTICAL_RANGE; y--) {
            BlockPos pos = new BlockPos(column.getX(), y, column.getZ());

            if (isStandable(world, pos)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean isStandable(ServerWorld world, BlockPos pos) {
        return isFree(world, pos)
                && isFree(world, pos.up())
                && !world.getBlockState(pos.down()).getCollisionShape(world, pos.down()).isEmpty()
                && !hasPressurePlateNear(world, pos);
    }

    private static boolean isFree(ServerWorld world, BlockPos pos) {
        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty() && world.getFluidState(pos).isEmpty();
    }

    private static boolean hasPressurePlateNear(ServerWorld world, BlockPos pos) {
        for (BlockPos neighbor : BlockPos.iterate(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
            if (world.getBlockState(neighbor).getBlock() instanceof AbstractPressurePlateBlock) {
                return true;
            }
        }
        return false;
    }
}
