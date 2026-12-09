package com.lion.pacifiedoutposts.state;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OutpostState extends PersistentState {
    public static final String ID = "pacified_outposts_outposts";

    private static final PersistentState.Type<OutpostState> TYPE =
            new PersistentState.Type<>(OutpostState::new, OutpostState::fromNbt, null);

    private final Map<Long, OutpostRecord> outposts = new LinkedHashMap<>();
    private List<BlockBox> spawnFreeBoxes = new ArrayList<>();
    private boolean spawnFreeBoxesStale = true;

    public static OutpostState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, ID);
    }

    public OutpostRecord record(long key) {
        return outposts.computeIfAbsent(key, k -> {
            markDirty();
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
        markDirty();
    }

    public boolean blocksRaiderSpawnsAt(BlockPos pos) {
        if (spawnFreeBoxesStale) {
            rebuildSpawnFreeBoxes();
        }

        for (BlockBox box : spawnFreeBoxes) {
            if (box.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    private void rebuildSpawnFreeBoxes() {
        List<BlockBox> boxes = new ArrayList<>();
        for (OutpostRecord record : outposts.values()) {
            if ((record.pacified || record.contested) && record.box != null) {
                boxes.add(record.box);
            }
        }
        spawnFreeBoxes = boxes;
        spawnFreeBoxesStale = false;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        NbtList list = new NbtList();
        for (Map.Entry<Long, OutpostRecord> entry : outposts.entrySet()) {
            NbtCompound outpostNbt = new NbtCompound();
            outpostNbt.putLong("Key", entry.getKey());
            entry.getValue().writeNbt(outpostNbt);
            list.add(outpostNbt);
        }
        nbt.put("Outposts", list);
        return nbt;
    }

    public static OutpostState fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        OutpostState state = new OutpostState();
        NbtList list = nbt.getList("Outposts", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound outpostNbt = list.getCompound(i);

            if (!outpostNbt.contains("Key", NbtElement.LONG_TYPE)) {
                continue;
            }

            state.outposts.put(outpostNbt.getLong("Key"), OutpostRecord.fromNbt(outpostNbt));
        }
        return state;
    }
}
