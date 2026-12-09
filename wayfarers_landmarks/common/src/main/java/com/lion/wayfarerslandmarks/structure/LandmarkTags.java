package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import net.minecraft.block.Block;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;

public final class LandmarkTags {
    public static final TagKey<Structure> TITLED = TagKey.of(
            RegistryKeys.STRUCTURE,
            new Identifier(WayfarersLandmarks.MOD_ID, "titled")
    );

    public static final TagKey<Structure> UNTITLED = TagKey.of(
            RegistryKeys.STRUCTURE,
            new Identifier(WayfarersLandmarks.MOD_ID, "untitled")
    );
    public static final TagKey<Block> TRAPS = TagKey.of(
            RegistryKeys.BLOCK,
            new Identifier(WayfarersLandmarks.MOD_ID, "traps")
    );
    public static final TagKey<Block> REDSTONE_HINTS = TagKey.of(
            RegistryKeys.BLOCK,
            new Identifier(WayfarersLandmarks.MOD_ID, "redstone_hints")
    );

    private LandmarkTags() {}
}
