package com.lion.tombcurses.curse;

import com.lion.tombcurses.TombCurses;
import com.lion.tombcurses.config.TombCursesConfig;
import com.lion.tombcurses.mixin.LootableContainerAccessor;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;

public final class CurseTrigger {
    private static final TagKey<Structure> CURSED_STRUCTURES = TagKey.of(
            RegistryKeys.STRUCTURE,
            Identifier.of(TombCurses.MOD_ID, "cursed_structures")
    );
    private static final int DESERT_TEMPLE_DEPTH = 14;
    private static final int JUNGLE_TEMPLE_DEPTH = 4;

    private CurseTrigger() {}

    public static void onChestUsed(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        boolean handsEmpty = player.getMainHandStack().isEmpty() && player.getOffHandStack().isEmpty();

        if (player.shouldCancelInteraction() && !handsEmpty) {
            return;
        }

        touch(player, world, pos, true);
    }

    public static void onChestTouched(ServerPlayerEntity player, ServerWorld world, BlockPos pos) {
        touch(player, world, pos, false);
    }

    private static void touch(ServerPlayerEntity player, ServerWorld world, BlockPos pos, boolean opening) {
        if (!TombCursesConfig.get().enabled || world.getRegistryKey() != World.OVERWORLD) {
            return;
        }

        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (!(blockEntity instanceof LootableContainerBlockEntity)) {
            return;
        }

        if (((LootableContainerAccessor) blockEntity).tombCurses$getLootTableId() == null) {
            return;
        }

        if (opening && blockEntity instanceof ChestBlockEntity && ChestBlock.isChestBlocked(world, pos)) {
            return;
        }

        StructureStart temple = templeAbove(world, pos);

        if (temple == null) {
            return;
        }

        CurseManager.curse(player, world, temple.getPos().toLong());
    }

    private static StructureStart templeAbove(ServerWorld world, BlockPos pos) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);

        for (StructureStart start : world.getStructureAccessor()
                .getStructureStarts(new ChunkPos(pos), structure -> structures.getEntry(structure).isIn(CURSED_STRUCTURES))) {
            for (StructurePiece piece : start.getChildren()) {
                if (pieceBox(piece).contains(pos)) {
                    return start;
                }
            }
        }
        return null;
    }

    /// The depths match the vanilla temple generators, which build chest rooms below the piece box.
    private static BlockBox pieceBox(StructurePiece piece) {
        BlockBox box = piece.getBoundingBox();
        int depth;

        if (piece.getType() == StructurePieceType.DESERT_TEMPLE) {
            depth = DESERT_TEMPLE_DEPTH;
        } else if (piece.getType() == StructurePieceType.JUNGLE_TEMPLE) {
            depth = JUNGLE_TEMPLE_DEPTH;
        } else {
            return box;
        }

        return new BlockBox(
                box.getMinX(),
                box.getMinY() - depth,
                box.getMinZ(),
                box.getMaxX(),
                box.getMaxY(),
                box.getMaxZ()
        );
    }
}
