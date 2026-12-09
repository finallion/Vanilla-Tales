package com.lion.ghostcrews.api;

import com.lion.ghostcrews.wreck.WreckRecord;
import com.lion.ghostcrews.wreck.WreckState;
import net.minecraft.server.world.ServerWorld;

/// Read-only view for other mods, called by reflection. The key is the wreck start chunk as ChunkPos.toLong.
public final class WreckInfo {
    private WreckInfo() {}

    public static boolean isPacified(ServerWorld world, long wreckKey) {
        WreckRecord record = WreckState.get(world).peek(wreckKey);
        return record != null && record.pacified;
    }
}
