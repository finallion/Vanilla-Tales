package com.lion.newtenants.site;

import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class SiteState extends PersistentState {
    public static final String ID = "new_tenants_sites";
    private static final Codec<SiteState> CODEC = NbtCompound.CODEC.xmap(SiteState::fromNbt, SiteState::toNbt);
    private static final PersistentStateType<SiteState> TYPE =
            new PersistentStateType<>(ID, SiteState::new, CODEC, null);

    private final Map<Long, SiteRecord> sites = new LinkedHashMap<>();
    private List<BlockBox> witchFreeBoxes = new ArrayList<>();
    private boolean witchFreeBoxesStale = true;

    public static SiteState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE);
    }

    @Nullable
    public SiteRecord peek(long key) {
        return sites.get(key);
    }

    public SiteRecord create(Site site, Variant variant) {
        SiteRecord record = new SiteRecord();
        record.structure = site.structureId().toString();
        record.variant = variant;
        record.box = site.box();
        sites.put(site.key(), record);
        markDirty();
        return record;
    }

    public void remove(long key) {
        if (sites.remove(key) != null) {
            markDirty();
        }
    }

    @Nullable
    public SiteRecord findByTenant(UUID uuid) {
        for (SiteRecord record : sites.values()) {
            if (record.tenants.contains(uuid)) {
                return record;
            }
        }
        return null;
    }

    public boolean keepsWitchesOut(ServerWorld world, BlockPos pos) {
        if (witchFreeBoxesStale) {
            rebuildWitchFreeBoxes(world);
        }

        for (BlockBox box : witchFreeBoxes) {
            if (box.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void markDirty() {
        witchFreeBoxesStale = true;
        super.markDirty();
    }

    private void rebuildWitchFreeBoxes(ServerWorld world) {
        List<BlockBox> boxes = new ArrayList<>();
        for (SiteRecord record : sites.values()) {
            if (!record.empty && record.box != null && keepsWitchesOut(world, record)) {
                boxes.add(record.box);
            }
        }
        witchFreeBoxes = boxes;
        witchFreeBoxesStale = false;
    }

    private static boolean keepsWitchesOut(ServerWorld world, SiteRecord record) {
        TenantStory story = TenantStories.forStructure(world, record.structure);
        return story != null && story.keepsWitchesOut(record.variant);
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        NbtList list = new NbtList();
        for (Map.Entry<Long, SiteRecord> entry : sites.entrySet()) {
            NbtCompound siteNbt = new NbtCompound();
            siteNbt.putLong("Key", entry.getKey());
            entry.getValue().writeNbt(siteNbt);
            list.add(siteNbt);
        }
        nbt.put("Sites", list);
        return nbt;
    }

    public static SiteState fromNbt(NbtCompound nbt) {
        SiteState state = new SiteState();
        NbtList list = nbt.getListOrEmpty("Sites");
        for (int i = 0; i < list.size(); i++) {
            NbtCompound siteNbt = list.getCompoundOrEmpty(i);
            Optional<Long> key = siteNbt.getLong("Key");

            if (key.isEmpty()) {
                continue;
            }

            state.sites.put(key.get(), SiteRecord.fromNbt(siteNbt));
        }
        return state;
    }
}
