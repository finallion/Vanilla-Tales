package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;

public final class LandmarkTags {
    public static final TagKey<Structure> TITLED = TagKey.of(RegistryKeys.STRUCTURE,
            new Identifier(WayfarersLandmarks.MOD_ID, "titled"));

    private LandmarkTags() {}
}
