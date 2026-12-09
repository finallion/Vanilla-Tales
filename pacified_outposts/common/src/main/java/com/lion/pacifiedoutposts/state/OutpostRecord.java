package com.lion.pacifiedoutposts.state;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Uuids;
import net.minecraft.util.math.BlockBox;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class OutpostRecord {
    public static final long NONE = -1L;

    public boolean pacified;
    @Nullable public UUID claimedBy;
    public long retakeSince = NONE;
    @Nullable public BlockBox box;
    public boolean contested;
    @Nullable public UUID contestedBy;

    public void writeNbt(NbtCompound nbt) {
        nbt.putBoolean("Pacified", pacified);

        if (claimedBy != null) {
            nbt.put("ClaimedBy", Uuids.INT_STREAM_CODEC, claimedBy);
        }

        if (contested) {
            nbt.putBoolean("Contested", true);
        }

        if (contestedBy != null) {
            nbt.put("ContestedBy", Uuids.INT_STREAM_CODEC, contestedBy);
        }

        if (retakeSince != NONE) {
            nbt.putLong("RetakeSince", retakeSince);
        }

        if (box != null) {
            nbt.putIntArray("Box", new int[] {
                    box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ()});
        }
    }

    public static OutpostRecord fromNbt(NbtCompound nbt) {
        OutpostRecord record = new OutpostRecord();
        record.pacified = nbt.getBoolean("Pacified", false);
        record.claimedBy = nbt.get("ClaimedBy", Uuids.INT_STREAM_CODEC).orElse(null);
        record.contested = nbt.getBoolean("Contested", false);
        record.contestedBy = nbt.get("ContestedBy", Uuids.INT_STREAM_CODEC).orElse(null);
        record.retakeSince = nbt.getLong("RetakeSince").orElse(NONE);
        int[] box = nbt.getIntArray("Box").orElse(new int[0]);

        if (box.length == 6) {
            record.box = new BlockBox(box[0], box[1], box[2], box[3], box[4], box[5]);
        }

        return record;
    }
}
