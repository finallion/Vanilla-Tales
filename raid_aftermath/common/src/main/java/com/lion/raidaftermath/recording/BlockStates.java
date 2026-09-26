package com.lion.raidaftermath.recording;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;

public final class BlockStates {
    private BlockStates() {}

    public static boolean isAirOrFire(BlockState state) {
        return state.isAir() || state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE);
    }

    public static boolean isFreeForRepair(BlockState state) {
        return isAirOrFire(state) || state.isOf(Blocks.WATER);
    }

    /// TNT is never a drop, so a blast priming it cannot be suppressed; recording it would rebuild live TNT.
    public static boolean isNeverRecorded(BlockState state) {
        return isAirOrFire(state) || state.isOf(Blocks.TNT);
    }
}
