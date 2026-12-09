package com.lion.hermithuts.structure;

import com.lion.hermithuts.mixin.VillagerEntityInvoker;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.VillagerData;

public final class HermitTrades {
    private HermitTrades() {}

    public static void prepareIfPending(VillagerEntity villager) {
        if (!(villager.getEntityWorld() instanceof ServerWorld world)) {
            return;
        }

        if (!villager.getCommandTags().contains(HermitHutPiece.PENDING_TAG)) {
            return;
        }

        makeMaster(villager, world);
        villager.getCommandTags().remove(HermitHutPiece.PENDING_TAG);
        villager.addCommandTag(HermitHutPiece.HERMIT_TAG);
    }

    private static void makeMaster(VillagerEntity villager, ServerWorld world) {
        VillagerData data = villager.getVillagerData();
        villager.setVillagerData(data.withLevel(1));
        villager.getOffers();
        for (int level = 2; level <= VillagerData.MAX_LEVEL; level++) {
            villager.setVillagerData(data.withLevel(level));
            ((VillagerEntityInvoker) villager).hermitHuts$fillRecipes(world);
        }
        villager.setExperience(VillagerData.getUpperLevelExperience(VillagerData.MAX_LEVEL - 1));
    }
}
