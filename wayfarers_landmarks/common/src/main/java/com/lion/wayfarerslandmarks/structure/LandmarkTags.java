package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class LandmarkTags {
    public static final TagKey<Structure> TITLED = TagKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WayfarersLandmarks.MOD_ID, "titled")
    );

    public static final TagKey<Structure> UNTITLED = TagKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WayfarersLandmarks.MOD_ID, "untitled")
    );
    public static final TagKey<Block> TRAPS = TagKey.create(
            Registries.BLOCK,
            Identifier.fromNamespaceAndPath(WayfarersLandmarks.MOD_ID, "traps")
    );
    public static final TagKey<Block> REDSTONE_HINTS = TagKey.create(
            Registries.BLOCK,
            Identifier.fromNamespaceAndPath(WayfarersLandmarks.MOD_ID, "redstone_hints")
    );

    private LandmarkTags() {}
}
