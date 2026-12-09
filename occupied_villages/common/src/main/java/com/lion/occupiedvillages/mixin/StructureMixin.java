package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.StructureStartMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.OccupationRoll;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/// Rolls the occupation once, when a village structure start is created.
@Mixin(Structure.class)
public abstract class StructureMixin {

    @Inject(method = "generate", at = @At("RETURN"))
    private void occupiedVillages$rollOccupation(
            Holder<Structure> structure,
            ResourceKey<Level> dimension,
            RegistryAccess registryManager,
            ChunkGenerator chunkGenerator,
            BiomeSource biomeSource,
            Climate.Sampler climateSampler,
            RandomState noiseConfig,
            StructureTemplateManager structureTemplateManager,
            long seed,
            ChunkPos chunkPos,
            int references,
            LevelHeightAccessor world,
            Predicate<Holder<Biome>> validBiomes,
            CallbackInfoReturnable<StructureStart> cir
    ) {
        StructureStart start = cir.getReturnValue();

        if (start == null || !start.isValid()) {
            return;
        }

        if (!structure.is(StructureTags.VILLAGE)) {
            return;
        }

        boolean occupied = OccupationRoll.shouldOccupy(seed, chunkPos, OccupiedVillagesConfig.get().occupiedChance);
        ((StructureStartMark) (Object) start).occupiedVillages$setMarked(occupied);
    }
}
