package com.lion.newtenants.tenant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.List;

/// A passage is a door, a fence gate or an open gap of at most three cells.
public final class Doorways {
    private static final int MAX_GAP = 3;
    private static final double STEP_HEIGHT = 0.5;
    private static final int BED_REACH = MAX_GAP + 1;

    private Doorways() {}

    public static boolean isNearPassage(ServerLevel world, BlockPos pos) {
        if (isPassage(world, pos)) {
            return true;
        }

        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (isPassage(world, pos.relative(side))) {
                return true;
            }
        }
        return false;
    }

    /// A block placed near a bed can narrow a gap beside it into a passage.
    public static boolean isBedNearPassage(ServerLevel world, List<BlockPos> heads, BlockPos placed) {
        for (BlockPos head : heads) {
            if (Math.abs(head.getX() - placed.getX()) > BED_REACH || Math.abs(head.getZ() - placed.getZ()) > BED_REACH
                    || Math.abs(head.getY() - placed.getY()) > 2 || !Interior.isLoaded(world, head)) {
                continue;
            }

            BlockState bed = world.getBlockState(head);

            if (!(bed.getBlock() instanceof BedBlock) || bed.getValue(BedBlock.PART) != BedPart.HEAD) {
                continue;
            }

            BlockPos foot = head.relative(bed.getValue(BedBlock.FACING).getOpposite());

            if (isNearPassage(world, head) || isNearPassage(world, foot)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPassage(ServerLevel world, BlockPos pos) {
        if (!Interior.isLoaded(world, pos)) {
            return true;
        }

        if (isDoor(world.getBlockState(pos)) || isDoor(world.getBlockState(pos.above()))) {
            return true;
        }

        return isOpen(world, pos) && (isNarrow(world, pos, Direction.EAST) || isNarrow(world, pos, Direction.SOUTH));
    }

    private static boolean isNarrow(ServerLevel world, BlockPos pos, Direction axis) {
        return 1 + run(world, pos, axis) + run(world, pos, axis.getOpposite()) <= MAX_GAP;
    }

    private static int run(ServerLevel world, BlockPos pos, Direction direction) {
        BlockPos.MutableBlockPos cursor = pos.mutable();
        for (int count = 0; count < MAX_GAP; count++) {
            cursor.move(direction);

            if (!Interior.isLoaded(world, cursor) || !isOpen(world, cursor)) {
                return count;
            }
        }
        return MAX_GAP;
    }

    /// A villager walks over a carpet, a slab or a bed and through a door, so these cells are open.
    private static boolean isOpen(ServerLevel world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);

        if (isDoor(state) || state.getBlock() instanceof BedBlock) {
            return true;
        }

        return state.getFluidState().isEmpty()
                && state.getCollisionShape(world, pos).max(Direction.Axis.Y) <= STEP_HEIGHT
                && Interior.isPassable(world, pos.above());
    }

    private static boolean isDoor(BlockState state) {
        return state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES);
    }
}
