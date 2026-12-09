package com.lion.pacifiedoutposts.state;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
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
            nbt.putUuid("ClaimedBy", claimedBy);
        }

        if (contested) {
            nbt.putBoolean("Contested", true);
        }

        if (contestedBy != null) {
            nbt.putUuid("ContestedBy", contestedBy);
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
        record.pacified = nbt.getBoolean("Pacified");

        if (nbt.containsUuid("ClaimedBy")) {
            record.claimedBy = nbt.getUuid("ClaimedBy");
        }

        record.contested = nbt.getBoolean("Contested");

        if (nbt.containsUuid("ContestedBy")) {
            record.contestedBy = nbt.getUuid("ContestedBy");
        }

        if (nbt.contains("RetakeSince", NbtElement.LONG_TYPE)) {
            record.retakeSince = nbt.getLong("RetakeSince");
        }

        int[] box = nbt.getIntArray("Box");

        if (box.length == 6) {
            record.box = new BlockBox(box[0], box[1], box[2], box[3], box[4], box[5]);
        }

        return record;
    }
}
