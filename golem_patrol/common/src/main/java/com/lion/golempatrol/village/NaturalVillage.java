package com.lion.golempatrol.village;

import it.unimi.dsi.fastutil.longs.LongSet;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

/// Finds the naturally generated village around a position, from loaded chunks only.
public final class NaturalVillage {
    private static final int GOLEM_SEARCH_MARGIN_Y = 8;

    private NaturalVillage() {}

    /// The start chunk of the village whose outer bounds hold the position's column, or null.
    @Nullable
    public static ChunkPos villageId(ServerLevel world, BlockPos pos) {
        StructureStart start = findStart(world, pos);
        return start == null ? null : start.getChunkPos();
    }

    @Nullable
    public static BoundingBox villageBox(ServerLevel world, BlockPos pos) {
        StructureStart start = findStart(world, pos);
        return start == null ? null : start.getBoundingBox();
    }

    public static AABB searchBox(BoundingBox villageBox) {
        return AABB.of(villageBox).inflate(0, GOLEM_SEARCH_MARGIN_Y, 0);
    }

    /// Pieces added by other mods do not count.
    @Nullable
    public static StructurePiece pieceAt(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece && piece.getBoundingBox().isInside(pos)) {
                return piece;
            }
        }
        return null;
    }

    @Nullable
    public static StructureStart findStart(ServerLevel world, BlockPos pos) {
        if (world.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
            return null;
        }

        Registry<Structure> registry = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Map<Structure, LongSet> references = world.structureManager().getAllStructuresAt(pos);
        for (Map.Entry<Structure, LongSet> entry : references.entrySet()) {
            if (!isVillage(registry, entry.getKey())) {
                continue;
            }

            for (long startChunk : entry.getValue()) {
                if (world.getChunkSource().getChunkNow(ChunkPos.getX(startChunk), ChunkPos.getZ(startChunk)) == null) {
                    return null;
                }
            }
        }
        for (StructureStart start : world.structureManager().startsForStructure(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), structure -> isVillage(registry, structure))) {
            BoundingBox box = start.getBoundingBox();

            if (pos.getX() >= box.minX() && pos.getX() <= box.maxX()
                && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) {
                return start;
            }
        }
        return null;
    }

    private static boolean isVillage(Registry<Structure> registry, Structure structure) {
        return registry.wrapAsHolder(structure).is(StructureTags.VILLAGE);
    }
}
