package com.lion.ghostcrews.wreck;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;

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

    void writeNbt(CompoundTag nbt) {
        nbt.putInt("Index", index);

        if (entityUuid != null) {
            nbt.store("Uuid", UUIDUtil.CODEC, entityUuid);
        }

        nbt.putLong("LastDeath", lastDeathTick);
        nbt.putLong("LastChunk", lastKnownChunk);
    }

    static CrewMember fromNbt(CompoundTag nbt) {
        CrewMember member = new CrewMember(nbt.getIntOr("Index", 0));
        member.entityUuid = nbt.read("Uuid", UUIDUtil.CODEC).orElse(null);
        member.lastDeathTick = nbt.getLongOr("LastDeath", NEVER_DIED);
        member.lastKnownChunk = nbt.getLongOr("LastChunk", 0L);
        return member;
    }
}
