package com.lion.raidaftermath.recording;

import com.lion.raidaftermath.RaidAftermath;
import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.BrewingStandBlock;
import net.minecraft.block.LecternBlock;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

public final class BlockStates {
    private static final TagKey<Block> REBUILDABLE = TagKey.of(RegistryKeys.BLOCK, new Identifier(RaidAftermath.MOD_ID, "rebuildable"));
    private static final TagKey<Block> BLAST_REBUILDABLE = TagKey.of(RegistryKeys.BLOCK, new Identifier(RaidAftermath.MOD_ID, "blast_rebuildable"));

    private BlockStates() {}

    private static boolean isAirOrFire(BlockState state) {
        return state.isAir() || state.isOf(Blocks.FIRE) || state.isOf(Blocks.SOUL_FIRE);
    }

    /// True when nothing occupies the spot and the recorded block has not come back on its own.
    public static boolean isFreeToPlace(BlockState current, BlockState recorded) {
        return (current.isAir() || current.isReplaceable()) && !current.equals(recorded);
    }

    public static boolean isBlastRebuildable(BlockState state) {
        return state.isIn(BLAST_REBUILDABLE);
    }

    /// TNT and an untagged block entity are never recorded, so a blast never suppresses their drop.
    public static boolean isNeverRecorded(BlockState state) {
        return isAirOrFire(state) || state.isOf(Blocks.TNT) || isNature(state) || (state.hasBlockEntity() && !state.isIn(REBUILDABLE));
    }

    /// Grass, ferns, flowers, saplings and crops regrow on their own; a raid record would only stall a worker on them.
    private static boolean isNature(BlockState state) {
        return state.isIn(BlockTags.REPLACEABLE) || state.isIn(BlockTags.FLOWERS) || state.isIn(BlockTags.SAPLINGS) || state.isIn(BlockTags.CROPS);
    }

    public static BlockState withSnowFromAbove(BlockView world, BlockPos pos, BlockState state) {
        if (!state.contains(Properties.SNOWY)) {
            return state;
        }

        return state.with(Properties.SNOWY, world.getBlockState(pos.up()).isIn(BlockTags.SNOW));
    }

    /// Clears the ghost content flags a freshly placed job site would never start with on its own.
    public static BlockState resetTransientState(BlockState state) {
        Block block = state.getBlock();

        if (block instanceof AbstractFurnaceBlock && state.contains(Properties.LIT)) {
            state = state.with(Properties.LIT, false);
        }

        if (block instanceof LecternBlock && state.contains(Properties.HAS_BOOK)) {
            state = state.with(Properties.HAS_BOOK, false);
        }

        if (block instanceof BrewingStandBlock) {
            if (state.contains(Properties.HAS_BOTTLE_0)) {
                state = state.with(Properties.HAS_BOTTLE_0, false);
            }

            if (state.contains(Properties.HAS_BOTTLE_1)) {
                state = state.with(Properties.HAS_BOTTLE_1, false);
            }

            if (state.contains(Properties.HAS_BOTTLE_2)) {
                state = state.with(Properties.HAS_BOTTLE_2, false);
            }
        }

        return state;
    }
}
