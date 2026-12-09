package com.lion.newtenants.site;

import com.lion.newtenants.story.TenantStory;
import com.lion.newtenants.tenant.TenantNames;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

public record Site(
        ServerWorld world,
        long key,
        Identifier structureId,
        TenantStory story,
        StructureStart start,
        BlockBox box,
        BlockBox bounds
) {
    private static final long KEY_MIX = 0x9E3779B97F4A7C15L;

    /// The same site and salt give the same rolls on every call.
    public static Random seeded(ServerWorld world, long key, long salt) {
        return Random.create(world.getSeed() ^ (key * KEY_MIX) ^ salt);
    }

    public Random random(long salt) {
        return seeded(world, key, salt);
    }

    public BlockPos anchor() {
        return story.anchor(this);
    }

    public String name() {
        return TenantNames.pick(key, 0);
    }
}
