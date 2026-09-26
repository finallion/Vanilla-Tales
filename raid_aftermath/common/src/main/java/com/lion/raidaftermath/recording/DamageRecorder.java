package com.lion.raidaftermath.recording;

import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.TwoBlockStates;
import com.lion.raidaftermath.village.VillageLookup;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/// The first state of a position counts, unless its block comes back and a new blast starts a fresh record.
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
            if (start != null) recordIfHouse(world, start, pos, world.getBlockState(pos), recordedPositions, true);
        }
        return recordedPositions;
    }

    private static StructureStart containingStart(List<StructureStart> starts, BlockPos pos) {
        for (StructureStart start : starts) {
            if (VillageLookup.pieceIndex(start, pos).isPresent()) return start;
        }
        return null;
    }

    /// True when this position now needs a drop suppressed, whether freshly recorded, unchanged, or rebuilt.
    public static boolean recordRaidWindowBlock(ServerWorld world, BlockPos pos, boolean dropOwed) {
        if (world.getRaidAt(pos) == null) return false;
        return VillageLookup.findStart(world, pos)
            .map(start -> recordIfHouse(world, start, pos, world.getBlockState(pos), null, dropOwed))
            .orElse(false);
    }

    /// The door half the zombie keeps drops through a neighbour update, so both halves owe their drop.
    public static Set<Long> recordDoorBreak(ServerWorld world, BlockPos pos) {
        Set<Long> positions = new HashSet<>();
        if (world.getRaidAt(pos) == null) return positions;
        VillageLookup.findStart(world, pos)
            .ifPresent(start -> recordIfHouse(world, start, pos, world.getBlockState(pos), positions, true));
        return positions;
    }

    /// The other half of a burning tall plant drops on its own, so fire never records a two-part block.
    public static void recordFireBlock(ServerWorld world, BlockPos pos) {
        if (TwoBlockStates.pairedPosition(pos, world.getBlockState(pos)) != null) return;
        recordRaidWindowBlock(world, pos, false);
    }

    private static boolean recordIfHouse(ServerWorld world, StructureStart start, BlockPos pos, BlockState state, @Nullable Set<Long> recordedPositions, boolean dropOwed) {
        BlockPos paired = TwoBlockStates.pairedPosition(pos, state);
        // A pair is recorded as a whole or not at all, so the cap never splits a door or bed.
        if (paired != null && !RaidAftermathState.get(world).hasRoomFor(VillageLookup.villageKey(start), pos, paired)) return false;
        boolean suppress = recordSingle(world, start, pos, state, recordedPositions, dropOwed);
        if (paired != null) recordSingle(world, start, paired, world.getBlockState(paired), recordedPositions, dropOwed);
        return suppress;
    }

    /// Suppresses the drop for a newly recorded position, and replaces a record whose block reappeared.
    private static boolean recordSingle(ServerWorld world, StructureStart start, BlockPos pos, BlockState state, @Nullable Set<Long> recordedPositions, boolean dropOwed) {
        if (recordedPositions != null && recordedPositions.contains(pos.asLong())) return true;
        if (BlockStates.isNeverRecorded(state)) return false;
        OptionalInt houseId = VillageLookup.pieceIndex(start, pos);
        if (houseId.isEmpty()) return false;

        RaidAftermathState raidState = RaidAftermathState.get(world);
        long villageKey = VillageLookup.villageKey(start);
        int house = houseId.getAsInt();
        boolean suppress = raidState.recordFirst(state, villageKey, pos, house, dropOwed);
        if (!suppress && dropOwed && raidState.matchesRecordedState(world, pos, state)) {
            raidState.replaceRebuiltRecord(world, state, villageKey, pos, house, dropOwed);
            suppress = true;
        }
        if (suppress && recordedPositions != null) recordedPositions.add(pos.asLong());
        return suppress;
    }
}
