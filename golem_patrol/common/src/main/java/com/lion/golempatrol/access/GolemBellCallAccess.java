package com.lion.golempatrol.access;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/// Duck interface for the pending bell call a mixin stores on an iron golem.
public interface GolemBellCallAccess {
    void golempatrol$setBellCall(@Nullable Entity ringer, BlockPos bellPos, long expiryTick);

    @Nullable
    BellCall golempatrol$getBellCall();

    void golempatrol$clearBellCall();
}
