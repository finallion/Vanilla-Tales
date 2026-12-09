package com.lion.raidaftermath.recording;

import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

public final class TwoBlockStates {
    private TwoBlockStates() {}

    @Nullable
    public static BlockPos pairedPosition(BlockPos pos, BlockState state) {
        if (state.contains(Properties.DOUBLE_BLOCK_HALF)) {
            return state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.up() : pos.down();
        }

        if (state.contains(Properties.BED_PART) && state.contains(Properties.HORIZONTAL_FACING)) {
            var facing = state.get(Properties.HORIZONTAL_FACING);
            return state.get(Properties.BED_PART) == BedPart.FOOT ? pos.offset(facing) : pos.offset(facing.getOpposite());
        }

        return null;
    }

    /// The state the other half of a two-block position must have, or null when the block is not paired.
    @Nullable
    public static BlockState pairedState(BlockState state) {
        if (state.contains(Properties.DOUBLE_BLOCK_HALF)) {
            DoubleBlockHalf half = state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER;
            return state.with(Properties.DOUBLE_BLOCK_HALF, half);
        }

        if (state.contains(Properties.BED_PART)) {
            BedPart part = state.get(Properties.BED_PART) == BedPart.FOOT ? BedPart.HEAD : BedPart.FOOT;
            return state.with(Properties.BED_PART, part);
        }

        return null;
    }
}
