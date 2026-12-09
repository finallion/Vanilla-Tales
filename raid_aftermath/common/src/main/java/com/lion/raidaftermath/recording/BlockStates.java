package com.lion.raidaftermath.recording;

import com.lion.raidaftermath.RaidAftermath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class BlockStates {
    private static final TagKey<Block> REBUILDABLE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(RaidAftermath.MOD_ID, "rebuildable"));
    private static final TagKey<Block> BLAST_REBUILDABLE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(RaidAftermath.MOD_ID, "blast_rebuildable"));
    private static final TagKey<Block> SAPLINGS = TagKey.create(Registries.BLOCK, Identifier.withDefaultNamespace("saplings"));

    private BlockStates() {}

    private static boolean isAirOrFire(BlockState state) {
        return state.isAir() || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE);
    }

    /// True when nothing occupies the spot and the recorded block has not come back on its own.
    public static boolean isFreeToPlace(BlockState current, BlockState recorded) {
        return (current.isAir() || current.canBeReplaced()) && !current.equals(recorded);
    }

    public static boolean isBlastRebuildable(BlockState state) {
        return state.is(BLAST_REBUILDABLE);
    }

    /// TNT and an untagged block entity are never recorded, so a blast never suppresses their drop.
    public static boolean isNeverRecorded(BlockState state) {
        return isAirOrFire(state) || state.is(Blocks.TNT) || isNature(state) || (state.hasBlockEntity() && !state.is(REBUILDABLE));
    }

    /// Grass, ferns, flowers, saplings and crops regrow on their own; a raid record would only stall a worker on them.
    private static boolean isNature(BlockState state) {
        return state.is(BlockTags.REPLACEABLE) || state.is(BlockTags.FLOWERS) || state.is(SAPLINGS) || state.is(BlockTags.CROPS);
    }

    public static BlockState withSnowFromAbove(BlockGetter world, BlockPos pos, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.SNOWY)) {
            return state;
        }

        return state.setValue(BlockStateProperties.SNOWY, world.getBlockState(pos.above()).is(BlockTags.SNOW));
    }

    /// Clears the ghost content flags a freshly placed job site would never start with on its own.
    public static BlockState resetTransientState(BlockState state) {
        Block block = state.getBlock();

        if (block instanceof AbstractFurnaceBlock && state.hasProperty(BlockStateProperties.LIT)) {
            state = state.setValue(BlockStateProperties.LIT, false);
        }

        if (block instanceof LecternBlock && state.hasProperty(BlockStateProperties.HAS_BOOK)) {
            state = state.setValue(BlockStateProperties.HAS_BOOK, false);
        }

        if (block instanceof BrewingStandBlock) {
            if (state.hasProperty(BlockStateProperties.HAS_BOTTLE_0)) {
                state = state.setValue(BlockStateProperties.HAS_BOTTLE_0, false);
            }

            if (state.hasProperty(BlockStateProperties.HAS_BOTTLE_1)) {
                state = state.setValue(BlockStateProperties.HAS_BOTTLE_1, false);
            }

            if (state.hasProperty(BlockStateProperties.HAS_BOTTLE_2)) {
                state = state.setValue(BlockStateProperties.HAS_BOTTLE_2, false);
            }
        }

        return state;
    }
}
