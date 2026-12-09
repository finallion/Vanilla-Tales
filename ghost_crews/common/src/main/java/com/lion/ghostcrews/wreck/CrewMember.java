package com.lion.ghostcrews.wreck;

import net.minecraft.nbt.NbtCompound;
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
            nbt.putUuid("Uuid", entityUuid);
        }

        nbt.putLong("LastDeath", lastDeathTick);
        nbt.putLong("LastChunk", lastKnownChunk);
    }

    static CrewMember fromNbt(NbtCompound nbt) {
        CrewMember member = new CrewMember(nbt.getInt("Index"));

        if (nbt.containsUuid("Uuid")) {
            member.entityUuid = nbt.getUuid("Uuid");
        }

        member.lastDeathTick = nbt.contains("LastDeath") ? nbt.getLong("LastDeath") : NEVER_DIED;
        member.lastKnownChunk = nbt.contains("LastChunk") ? nbt.getLong("LastChunk") : 0L;
        return member;
    }
}
