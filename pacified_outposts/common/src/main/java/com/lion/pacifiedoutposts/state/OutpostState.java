package com.lion.pacifiedoutposts.state;

import com.mojang.serialization.Codec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class OutpostState extends SavedData {
    public static final String ID = "pacified_outposts_outposts";

    private static final Codec<OutpostState> CODEC = CompoundTag.CODEC.xmap(OutpostState::fromNbt, OutpostState::toNbt);
    private static final SavedDataType<OutpostState> TYPE =
            new SavedDataType<>(Identifier.fromNamespaceAndPath("pacified_outposts", ID), OutpostState::new, CODEC, null);

    private final Map<Long, OutpostRecord> outposts = new LinkedHashMap<>();
    private List<BoundingBox> spawnFreeBoxes = new ArrayList<>();
    private boolean spawnFreeBoxesStale = true;

    public static OutpostState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world, TYPE, ID);
    }

    public OutpostRecord record(long key) {
        return outposts.computeIfAbsent(key, k -> {
            setDirty();
            return new OutpostRecord();
        });
    }

    @Nullable
    public OutpostRecord peek(long key) {
        return outposts.get(key);
    }

    public Collection<OutpostRecord> records() {
        return Collections.unmodifiableCollection(outposts.values());
    }

    public void remove(long key) {
        if (outposts.remove(key) != null) {
            spawnFreeBoxesChanged();
        }
    }

    public void spawnFreeBoxesChanged() {
        spawnFreeBoxesStale = true;
        setDirty();
    }

    public boolean blocksRaiderSpawnsAt(BlockPos pos) {
        if (spawnFreeBoxesStale) {
            rebuildSpawnFreeBoxes();
        }

        for (BoundingBox box : spawnFreeBoxes) {
            if (box.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    private void rebuildSpawnFreeBoxes() {
        List<BoundingBox> boxes = new ArrayList<>();
        for (OutpostRecord record : outposts.values()) {
            if ((record.pacified || record.contested) && record.box != null) {
                boxes.add(record.box);
            }
        }
        spawnFreeBoxes = boxes;
        spawnFreeBoxesStale = false;
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (Map.Entry<Long, OutpostRecord> entry : outposts.entrySet()) {
            CompoundTag outpostNbt = new CompoundTag();
            outpostNbt.putLong("Key", entry.getKey());
            entry.getValue().writeNbt(outpostNbt);
            list.add(outpostNbt);
        }
        nbt.put("Outposts", list);
        return nbt;
    }

    public static OutpostState fromNbt(CompoundTag nbt) {
        OutpostState state = new OutpostState();
        ListTag list = nbt.getListOrEmpty("Outposts");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag outpostNbt = list.getCompoundOrEmpty(i);
            Optional<Long> key = outpostNbt.getLong("Key");

            if (key.isEmpty()) {
                continue;
            }

            state.outposts.put(key.get(), OutpostRecord.fromNbt(outpostNbt));
        }
        return state;
    }
}
