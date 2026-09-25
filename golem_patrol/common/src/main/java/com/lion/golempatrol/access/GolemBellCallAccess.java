package com.lion.golempatrol.access;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/// Duck interface for the pending bell call a mixin stores on an iron golem.
public interface GolemBellCallAccess {
    void golempatrol$setBellCall(@Nullable Entity ringer, BlockPos bellPos, long expiryTick);

    @Nullable
    BellCall golempatrol$getBellCall();

    void golempatrol$clearBellCall();
}
