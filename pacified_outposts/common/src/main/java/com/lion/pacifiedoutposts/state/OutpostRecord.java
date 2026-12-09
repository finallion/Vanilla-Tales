package com.lion.pacifiedoutposts.state;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public class OutpostRecord {
    public static final long NONE = -1L;

    public boolean pacified;
    @Nullable public UUID claimedBy;
    public long retakeSince = NONE;
    @Nullable public BoundingBox box;
    public boolean contested;
    @Nullable public UUID contestedBy;

    public void writeNbt(CompoundTag nbt) {
        nbt.putBoolean("Pacified", pacified);

        if (claimedBy != null) {
            nbt.store("ClaimedBy", UUIDUtil.CODEC, claimedBy);
        }

        if (contested) {
            nbt.putBoolean("Contested", true);
        }

        if (contestedBy != null) {
            nbt.store("ContestedBy", UUIDUtil.CODEC, contestedBy);
        }

        if (retakeSince != NONE) {
            nbt.putLong("RetakeSince", retakeSince);
        }

        if (box != null) {
            nbt.putIntArray("Box", new int[] {
                    box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        }
    }

    public static OutpostRecord fromNbt(CompoundTag nbt) {
        OutpostRecord record = new OutpostRecord();
        record.pacified = nbt.getBooleanOr("Pacified", false);
        record.claimedBy = nbt.read("ClaimedBy", UUIDUtil.CODEC).orElse(null);
        record.contested = nbt.getBooleanOr("Contested", false);
        record.contestedBy = nbt.read("ContestedBy", UUIDUtil.CODEC).orElse(null);
        record.retakeSince = nbt.getLong("RetakeSince").orElse(NONE);
        int[] box = nbt.getIntArray("Box").orElse(new int[0]);

        if (box.length == 6) {
            record.box = new BoundingBox(box[0], box[1], box[2], box[3], box[4], box[5]);
        }

        return record;
    }
}
