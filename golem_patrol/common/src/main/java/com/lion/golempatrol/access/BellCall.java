package com.lion.golempatrol.access;

import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public record BellCall(@Nullable UUID ringerUuid, BlockPos bellPos, long expiryTick) {
}
