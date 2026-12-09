package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

public final class GarrisonTags {
    public static final TagKey<EntityType<?>> GARRISON = of("garrison");
    public static final TagKey<EntityType<?>> GARRISON_HARD = of("garrison_hard");
    public static final TagKey<EntityType<?>> CAPTIVES = of("captives");

    private GarrisonTags() {}

    private static TagKey<EntityType<?>> of(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(OccupiedVillages.MOD_ID, path));
    }
}
