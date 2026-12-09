package com.lion.wayfarerslandmarks.structure;

import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/// A titled place: a structure start, or a feature such as a desert well that has no start.
public record LandmarkSite(
        Identifier id,
        String key,
        List<BlockBox> boxes,
        BlockBox bounds,
        @Nullable Structure structure,
        @Nullable StructureStart start,
        boolean insideVillageArea
) {
}
