package com.lion.tombcurses.curse;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class MummySpots {
    private static final int ATTEMPTS = 24;
    private static final int VERTICAL_RANGE = 8;

    private MummySpots() {}

    @Nullable
    public static BlockPos near(
            ServerLevel world,
            ServerPlayer player,
            int minDistance,
            int maxDistance,
            boolean surfaceFallback
    ) {
        RandomSource random = world.getRandom();
        Vec3 look = player.getLookAngle();
        BlockPos anywhere = null;
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
            double offsetX = Math.cos(angle) * distance;
            double offsetZ = Math.sin(angle) * distance;
            BlockPos column = BlockPos.containing(player.getX() + offsetX, player.getY(), player.getZ() + offsetZ);

            if (world.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null) {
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
    private static BlockPos surface(ServerLevel world, ServerPlayer player, int minDistance, int maxDistance) {
        RandomSource random = world.getRandom();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
            BlockPos column = BlockPos.containing(
                    player.getX() + Math.cos(angle) * distance,
                    0,
                    player.getZ() + Math.sin(angle) * distance
            );

            if (world.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null) {
                continue;
            }

            BlockPos top = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);

            if (isStandable(world, top)) {
                return top;
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos standableInColumn(ServerLevel world, BlockPos column) {
        for (int y = column.getY() + VERTICAL_RANGE; y >= column.getY() - VERTICAL_RANGE; y--) {
            BlockPos pos = new BlockPos(column.getX(), y, column.getZ());

            if (isStandable(world, pos)) {
                return pos;
            }
        }
        return null;
    }

    private static boolean isStandable(ServerLevel world, BlockPos pos) {
        return isFree(world, pos)
                && isFree(world, pos.above())
                && !world.getBlockState(pos.below()).getCollisionShape(world, pos.below()).isEmpty()
                && !hasPressurePlateNear(world, pos);
    }

    private static boolean isFree(ServerLevel world, BlockPos pos) {
        return world.getBlockState(pos).getCollisionShape(world, pos).isEmpty() && world.getFluidState(pos).isEmpty();
    }

    private static boolean hasPressurePlateNear(ServerLevel world, BlockPos pos) {
        for (BlockPos neighbor : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (world.getBlockState(neighbor).getBlock() instanceof BasePressurePlateBlock) {
                return true;
            }
        }
        return false;
    }
}
