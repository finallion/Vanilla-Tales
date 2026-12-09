package com.lion.wayfarerslandmarks.structure;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/// A titled place: a structure start, or a feature such as a desert well that has no start.
public record LandmarkSite(
        Identifier id,
        String key,
        List<BoundingBox> boxes,
        BoundingBox bounds,
        @Nullable Structure structure,
        @Nullable StructureStart start,
        boolean insideVillageArea
) {
}
