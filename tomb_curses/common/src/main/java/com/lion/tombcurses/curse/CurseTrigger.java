package com.lion.tombcurses.curse;

import com.lion.tombcurses.TombCurses;
import com.lion.tombcurses.config.TombCursesConfig;
import com.lion.tombcurses.mixin.LootableContainerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class CurseTrigger {
    private static final TagKey<Structure> CURSED_STRUCTURES = TagKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(TombCurses.MOD_ID, "cursed_structures")
    );
    private static final int DESERT_TEMPLE_DEPTH = 14;
    private static final int JUNGLE_TEMPLE_DEPTH = 4;

    private CurseTrigger() {}

    public static void onChestUsed(ServerPlayer player, ServerLevel world, BlockPos pos) {
        boolean handsEmpty = player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();

        if (player.isSecondaryUseActive() && !handsEmpty) {
            return;
        }

        touch(player, world, pos, true);
    }

    public static void onChestTouched(ServerPlayer player, ServerLevel world, BlockPos pos) {
        touch(player, world, pos, false);
    }

    private static void touch(ServerPlayer player, ServerLevel world, BlockPos pos, boolean opening) {
        if (!TombCursesConfig.get().enabled || world.dimension() != Level.OVERWORLD) {
            return;
        }

        if (player.isCreative() || player.isSpectator()) {
            return;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (!(blockEntity instanceof RandomizableContainerBlockEntity)) {
            return;
        }

        if (((LootableContainerAccessor) blockEntity).tombCurses$getLootTableId() == null) {
            return;
        }

        if (opening && blockEntity instanceof ChestBlockEntity && ChestBlock.isChestBlockedAt(world, pos)) {
            return;
        }

        StructureStart temple = templeAbove(world, pos);

        if (temple == null) {
            return;
        }

        CurseManager.curse(player, world, temple.getChunkPos().pack());
    }

    private static StructureStart templeAbove(ServerLevel world, BlockPos pos) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        int chunkX = SectionPos.blockToSectionCoord(pos.getX());
        int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());

        for (StructureStart start : world.structureManager()
                .startsForStructure(chunkX, chunkZ, structure -> structures.wrapAsHolder(structure).is(CURSED_STRUCTURES))) {
            for (StructurePiece piece : start.getPieces()) {
                if (pieceBox(piece).isInside(pos)) {
                    return start;
                }
            }
        }
        return null;
    }

    /// The depths match the vanilla temple generators, which build chest rooms below the piece box.
    private static BoundingBox pieceBox(StructurePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        int depth;

        if (piece.getType() == StructurePieceType.DESERT_PYRAMID_PIECE) {
            depth = DESERT_TEMPLE_DEPTH;
        } else if (piece.getType() == StructurePieceType.JUNGLE_PYRAMID_PIECE) {
            depth = JUNGLE_TEMPLE_DEPTH;
        } else {
            return box;
        }

        return new BoundingBox(
                box.minX(),
                box.minY() - depth,
                box.minZ(),
                box.maxX(),
                box.maxY(),
                box.maxZ()
        );
    }
}
