package com.lion.newtenants.site;

import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import com.mojang.serialization.Codec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public class SiteState extends SavedData {
    public static final String ID = "new_tenants_sites";

    private static final Codec<SiteState> CODEC = CompoundTag.CODEC.xmap(SiteState::fromNbt, SiteState::toNbt);
    private static final SavedDataType<SiteState> TYPE =
            new SavedDataType<>(Identifier.fromNamespaceAndPath("new_tenants", ID), SiteState::new, CODEC, null);

    private final Map<Long, SiteRecord> sites = new LinkedHashMap<>();
    private List<BoundingBox> witchFreeBoxes = new ArrayList<>();
    private boolean witchFreeBoxesStale = true;

    public static SiteState get(ServerLevel world) {
        return LegacyStateFile.getOrCreate(world, TYPE, ID);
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
        setDirty();
        return record;
    }

    public void remove(long key) {
        if (sites.remove(key) != null) {
            setDirty();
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

    public boolean keepsWitchesOut(ServerLevel world, BlockPos pos) {
        if (witchFreeBoxesStale) {
            rebuildWitchFreeBoxes(world);
        }

        for (BoundingBox box : witchFreeBoxes) {
            if (box.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void setDirty() {
        witchFreeBoxesStale = true;
        super.setDirty();
    }

    private void rebuildWitchFreeBoxes(ServerLevel world) {
        List<BoundingBox> boxes = new ArrayList<>();
        for (SiteRecord record : sites.values()) {
            if (!record.empty && record.box != null && keepsWitchesOut(world, record)) {
                boxes.add(record.box);
            }
        }
        witchFreeBoxes = boxes;
        witchFreeBoxesStale = false;
    }

    private static boolean keepsWitchesOut(ServerLevel world, SiteRecord record) {
        TenantStory story = TenantStories.forStructure(world, record.structure);
        return story != null && story.keepsWitchesOut(record.variant);
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        ListTag list = new ListTag();
        for (Map.Entry<Long, SiteRecord> entry : sites.entrySet()) {
            CompoundTag siteNbt = new CompoundTag();
            siteNbt.putLong("Key", entry.getKey());
            entry.getValue().writeNbt(siteNbt);
            list.add(siteNbt);
        }
        nbt.put("Sites", list);
        return nbt;
    }

    public static SiteState fromNbt(CompoundTag nbt) {
        SiteState state = new SiteState();
        ListTag list = nbt.getListOrEmpty("Sites");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag siteNbt = list.getCompoundOrEmpty(i);
            Optional<Long> key = siteNbt.getLong("Key");

            if (key.isEmpty()) {
                continue;
            }

            state.sites.put(key.get(), SiteRecord.fromNbt(siteNbt));
        }
        return state;
    }
}
