package com.lion.ghostcrews.wreck;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.Uuids;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/// One crew slot of a wreck. Index 0 is the captain, 1 the helmsman, the rest sailors.
public class CrewMember {
    /// Old enough to skip the respawn cooldown for a slot that never had a death.
    public static final long NEVER_DIED = Long.MIN_VALUE / 2;

    public final int index;
    @Nullable public UUID entityUuid;
    public long lastDeathTick = NEVER_DIED;
    public long lastKnownChunk;

    public CrewMember(int index) {
        this.index = index;
    }

    void writeNbt(NbtCompound nbt) {
        nbt.putInt("Index", index);

        if (entityUuid != null) {
            nbt.put("Uuid", Uuids.INT_STREAM_CODEC, entityUuid);
        }

        nbt.putLong("LastDeath", lastDeathTick);
        nbt.putLong("LastChunk", lastKnownChunk);
    }

    static CrewMember fromNbt(NbtCompound nbt) {
        CrewMember member = new CrewMember(nbt.getInt("Index", 0));
        member.entityUuid = nbt.get("Uuid", Uuids.INT_STREAM_CODEC).orElse(null);
        member.lastDeathTick = nbt.getLong("LastDeath", NEVER_DIED);
        member.lastKnownChunk = nbt.getLong("LastChunk", 0L);
        return member;
    }
}
