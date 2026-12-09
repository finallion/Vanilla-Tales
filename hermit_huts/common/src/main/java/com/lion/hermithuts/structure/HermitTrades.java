package com.lion.hermithuts.structure;

import com.lion.hermithuts.mixin.VillagerEntityInvoker;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.village.VillagerData;
import net.minecraft.world.gen.structure.Structure;

import java.util.List;

public final class HermitTrades {
    private HermitTrades() {}

    public static void prepareIfPending(VillagerEntity villager) {
        if (villager.getWorld() == null || villager.getWorld().isClient) {
            return;
        }

        if (villager.getCommandTags().contains(HermitHutPiece.PENDING_TAG)) {
            makeMaster(villager);
            villager.getCommandTags().remove(HermitHutPiece.PENDING_TAG);
            villager.addCommandTag(HermitHutPiece.HERMIT_TAG);
        }

        if (villager.getCommandTags().contains(HermitHutPiece.HERMIT_TAG)) {
            restoreHome(villager);
        }
    }

    /// Vanilla does not save the home position, so the hut start gives it back on every load.
    private static void restoreHome(VillagerEntity villager) {
        BlockPos pos = villager.getBlockPos();

        if (villager.hasPositionTarget() || !(villager.getWorld() instanceof ServerWorld world) || !world.isChunkLoaded(pos)) {
            return;
        }

        Structure hut = world.getRegistryManager()
                .get(RegistryKeys.STRUCTURE)
                .get(RegistryKey.of(RegistryKeys.STRUCTURE, HermitHutStructures.STRUCTURE_ID));

        if (hut == null) {
            return;
        }

        List<StructureStart> starts = world.getStructureAccessor().getStructureStarts(new ChunkPos(pos), hut::equals);
        for (StructureStart start : starts) {
            BlockBox box = start.getBoundingBox();
            int radius = HermitHutPiece.homeRadius(box);

            if (start.hasChildren() && isWithinHome(box, radius, pos)) {
                villager.setPositionTarget(box.getCenter(), radius);
                return;
            }
        }
    }

    private static boolean isWithinHome(BlockBox box, int radius, BlockPos pos) {
        return pos.getX() >= box.getMinX() - radius
                && pos.getX() <= box.getMaxX() + radius
                && pos.getZ() >= box.getMinZ() - radius
                && pos.getZ() <= box.getMaxZ() + radius;
    }

    private static void makeMaster(VillagerEntity villager) {
        VillagerData data = villager.getVillagerData();
        villager.setVillagerData(data.withLevel(1));
        villager.getOffers();
        for (int level = 2; level <= VillagerData.MAX_LEVEL; level++) {
            villager.setVillagerData(data.withLevel(level));
            ((VillagerEntityInvoker) villager).hermitHuts$fillRecipes();
        }
        villager.setExperience(VillagerData.getUpperLevelExperience(VillagerData.MAX_LEVEL - 1));
    }
}
