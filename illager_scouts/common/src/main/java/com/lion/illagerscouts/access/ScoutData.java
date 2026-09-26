package com.lion.illagerscouts.access;

import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

public interface ScoutData {
    @Nullable
    BlockPos illagerScouts$getBell();

    void illagerScouts$setBell(@Nullable BlockPos bell);

    @Nullable
    BlockPos illagerScouts$getPost();

    void illagerScouts$setPost(@Nullable BlockPos post);

    long illagerScouts$getReturnCooldownUntil();

    void illagerScouts$setReturnCooldownUntil(long tick);
}
