package com.lion.raidaftermath.recording;

import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.TwoBlockStates;
import com.lion.raidaftermath.village.VillageLookup;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/// Only the first state of a position counts, so later damage never replaces the original block.
public final class DamageRecorder {
    private DamageRecorder() {}

    /// Positions inside a village piece that this blast affects, whether newly recorded or already open.
    public static Set<Long> recordExplosion(ServerWorld world, List<BlockPos> affectedBlocks) {
        Set<Long> recordedPositions = new HashSet<>();
        Map<Long, List<StructureStart>> startsByChunk = new HashMap<>();
        for (BlockPos pos : affectedBlocks) {
            long chunkKey = new ChunkPos(pos).toLong();
            List<StructureStart> starts = startsByChunk.computeIfAbsent(chunkKey, key -> VillageLookup.startsInChunk(world, pos));
            StructureStart start = containingStart(starts, pos);
            if (start != null) recordIfHouse(world, start, pos, world.getBlockState(pos), recordedPositions);
        }
        return recordedPositions;
    }

    private static StructureStart containingStart(List<StructureStart> starts, BlockPos pos) {
        for (StructureStart start : starts) {
            if (VillageLookup.pieceIndex(start, pos).isPresent()) return start;
        }
        return null;
    }

    public static void recordRaidWindowBlock(ServerWorld world, BlockPos pos) {
        if (world.getRaidAt(pos) == null) return;
        VillageLookup.findStart(world, pos).ifPresent(start -> recordIfHouse(world, start, pos, world.getBlockState(pos), null));
    }

    public static void recordDoorBreak(ServerWorld world, BlockPos pos) {
        recordRaidWindowBlock(world, pos);
    }

    private static void recordIfHouse(ServerWorld world, StructureStart start, BlockPos pos, BlockState state, Set<Long> recordedPositions) {
        recordSingle(world, start, pos, state, recordedPositions);
        BlockPos paired = TwoBlockStates.pairedPosition(pos, state);
        if (paired != null) recordSingle(world, start, paired, world.getBlockState(paired), recordedPositions);
    }

    private static void recordSingle(ServerWorld world, StructureStart start, BlockPos pos, BlockState state, Set<Long> recordedPositions) {
        if (BlockStates.isAirOrFire(state)) return;
        OptionalInt houseId = VillageLookup.pieceIndex(start, pos);
        if (houseId.isEmpty()) return;
        RaidAftermathState.get(world).recordFirst(state, VillageLookup.villageKey(start), pos, houseId.getAsInt());
        if (recordedPositions != null) recordedPositions.add(pos.asLong());
    }
}
