package com.lion.hermithuts.structure;

import com.lion.hermithuts.mixin.VillagerEntityInvoker;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.village.VillagerData;

public final class HermitTrades {
    private HermitTrades() {}

    public static void prepareIfPending(VillagerEntity villager) {
        if (villager.getWorld() == null || villager.getWorld().isClient) {
            return;
        }

        if (!villager.getCommandTags().contains(HermitHutPiece.PENDING_TAG)) {
            return;
        }

        makeMaster(villager);
        villager.getCommandTags().remove(HermitHutPiece.PENDING_TAG);
        villager.addCommandTag(HermitHutPiece.HERMIT_TAG);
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
