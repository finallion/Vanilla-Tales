package com.lion.pacifiedoutposts.api;

import com.lion.pacifiedoutposts.state.OutpostRecord;
import com.lion.pacifiedoutposts.state.OutpostState;
import net.minecraft.server.world.ServerWorld;

/// Read-only view for other mods, called by reflection. The key is the outpost start chunk as ChunkPos.toLong.
public final class OutpostInfo {
    private OutpostInfo() {}

    public static boolean isPacified(ServerWorld world, long outpostKey) {
        OutpostRecord record = OutpostState.get(world).peek(outpostKey);
        return record != null && record.pacified;
    }
}
