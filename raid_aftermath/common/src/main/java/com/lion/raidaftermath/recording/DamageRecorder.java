package com.lion.raidaftermath.recording;

import com.lion.raidaftermath.state.RaidAftermathState;
import com.lion.raidaftermath.village.VillageLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureStart;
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

    public static void recordExplosion(ServerLevel world, List<BlockPos> affectedBlocks) {
        Set<Long> recordedPositions = new HashSet<>();
        Map<Long, List<StructureStart>> startsByChunk = new HashMap<>();
        for (BlockPos pos : affectedBlocks) {
            long chunkKey = ChunkPos.pack(pos);
            List<StructureStart> starts = startsByChunk.computeIfAbsent(chunkKey, key -> VillageLookup.startsInChunk(world, pos));
            StructureStart start = containingStart(starts, pos);
            BlockState state = world.getBlockState(pos);

            if (start != null && BlockStates.isBlastRebuildable(state)) {
                recordIfHouse(world, start, pos, state, recordedPositions);
            }
        }
    }

    private static StructureStart containingStart(List<StructureStart> starts, BlockPos pos) {
        for (StructureStart start : starts) {
            if (VillageLookup.pieceIndex(start, pos).isPresent()) {
                return start;
            }
        }
        return null;
    }

    /// Shared by the ravager break and the door-break goal; both destroy a block during an active raid.
    public static void recordRaidWindowBlock(ServerLevel world, BlockPos pos) {
        if (world.getRaidAt(pos) == null) {
            return;
        }

        VillageLookup.findStart(world, pos).ifPresent(start -> recordIfHouse(world, start, pos, world.getBlockState(pos), null));
    }

    /// The other half of a burning tall plant drops on its own, so fire never records a two-part block.
    public static void recordFireBlock(ServerLevel world, BlockPos pos) {
        if (TwoBlockStates.pairedPosition(pos, world.getBlockState(pos)) != null) {
            return;
        }

        recordRaidWindowBlock(world, pos);
    }

    private static void recordIfHouse(
            ServerLevel world,
            StructureStart start,
            BlockPos pos,
            BlockState state,
            @Nullable Set<Long> recordedPositions
    ) {
        BlockPos paired = TwoBlockStates.pairedPosition(pos, state);
        // A pair is recorded as a whole or not at all, so the cap never splits a door or bed.
        if (paired != null && !RaidAftermathState.get(world).hasRoomFor(VillageLookup.villageKey(start), pos, paired)) {
            return;
        }

        recordSingle(world, start, pos, state, recordedPositions);

        if (paired != null) {
            recordSingle(world, start, paired, world.getBlockState(paired), recordedPositions);
        }
    }

    private static void recordSingle(
            ServerLevel world,
            StructureStart start,
            BlockPos pos,
            BlockState state,
            @Nullable Set<Long> recordedPositions
    ) {
        if (recordedPositions != null && recordedPositions.contains(pos.asLong())) {
            return;
        }

        if (BlockStates.isNeverRecorded(state)) {
            return;
        }

        OptionalInt houseId = VillageLookup.pieceIndex(start, pos);

        if (houseId.isEmpty()) {
            return;
        }

        RaidAftermathState raidState = RaidAftermathState.get(world);
        long villageKey = VillageLookup.villageKey(start);
        int house = houseId.getAsInt();
        boolean recorded = raidState.recordFirst(state, villageKey, pos, house);

        if (!recorded && raidState.matchesRecordedState(pos, state)) {
            raidState.replaceRebuiltRecord(state, villageKey, pos, house);
            recorded = true;
        }

        if (recorded && recordedPositions != null) {
            recordedPositions.add(pos.asLong());
        }
    }
}
