package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.StructureStartMark;
import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import com.lion.occupiedvillages.village.OccupationRoll;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.HeightLimitView;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.source.BiomeSource;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/// Rolls the occupation once, when a village structure start is created.
@Mixin(Structure.class)
public abstract class StructureMixin {

    @Inject(method = "createStructureStart", at = @At("RETURN"))
    private void occupiedVillages$rollOccupation(
            RegistryEntry<Structure> structure,
            RegistryKey<World> dimension,
            DynamicRegistryManager registryManager,
            ChunkGenerator chunkGenerator,
            BiomeSource biomeSource,
            NoiseConfig noiseConfig,
            StructureTemplateManager structureTemplateManager,
            long seed,
            ChunkPos chunkPos,
            int references,
            HeightLimitView world,
            Predicate<RegistryEntry<Biome>> validBiomes,
            CallbackInfoReturnable<StructureStart> cir
    ) {
        StructureStart start = cir.getReturnValue();

        if (start == null || !start.hasChildren()) {
            return;
        }

        if (!structure.isIn(StructureTags.VILLAGE)) {
            return;
        }

        boolean occupied = OccupationRoll.shouldOccupy(seed, chunkPos, OccupiedVillagesConfig.get().occupiedChance);
        ((StructureStartMark) (Object) start).occupiedVillages$setMarked(occupied);
    }
}
