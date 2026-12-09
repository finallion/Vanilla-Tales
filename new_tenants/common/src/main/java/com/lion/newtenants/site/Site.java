package com.lion.newtenants.site;

import com.lion.newtenants.story.TenantStory;
import com.lion.newtenants.tenant.TenantNames;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public record Site(
        ServerLevel world,
        long key,
        Identifier structureId,
        TenantStory story,
        StructureStart start,
        BoundingBox box,
        BoundingBox bounds
) {
    private static final long KEY_MIX = 0x9E3779B97F4A7C15L;

    /// The same site and salt give the same rolls on every call.
    public static RandomSource seeded(ServerLevel world, long key, long salt) {
        return RandomSource.create(world.getSeed() ^ (key * KEY_MIX) ^ salt);
    }

    public RandomSource random(long salt) {
        return seeded(world, key, salt);
    }

    public BlockPos anchor() {
        return story.anchor(this);
    }

    public String name() {
        return TenantNames.pick(key, 0);
    }
}
