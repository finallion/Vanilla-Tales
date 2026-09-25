package com.lion.occupiedvillages.village;

import com.lion.occupiedvillages.OccupiedVillages;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;

public final class GarrisonTags {
    public static final TagKey<EntityType<?>> GARRISON = of("garrison");
    public static final TagKey<EntityType<?>> GARRISON_HARD = of("garrison_hard");
    public static final TagKey<EntityType<?>> CAPTIVES = of("captives");

    private GarrisonTags() {}

    private static TagKey<EntityType<?>> of(String path) {
        return TagKey.of(RegistryKeys.ENTITY_TYPE, new Identifier(OccupiedVillages.MOD_ID, path));
    }
}
