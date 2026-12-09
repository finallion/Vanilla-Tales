package com.lion.hermithuts.structure;

import com.lion.hermithuts.mixin.VillagerEntityInvoker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;

public final class HermitTrades {
    private HermitTrades() {}

    public static void prepareIfPending(Villager villager) {
        if (!(villager.level() instanceof ServerLevel world)) {
            return;
        }

        if (!villager.entityTags().contains(HermitHutPiece.PENDING_TAG)) {
            return;
        }

        makeMaster(villager, world);
        villager.entityTags().remove(HermitHutPiece.PENDING_TAG);
        villager.addTag(HermitHutPiece.HERMIT_TAG);
    }

    private static void makeMaster(Villager villager, ServerLevel world) {
        VillagerData data = villager.getVillagerData();
        villager.setVillagerData(data.withLevel(1));
        villager.getOffers();
        for (int level = 2; level <= VillagerData.MAX_VILLAGER_LEVEL; level++) {
            villager.setVillagerData(data.withLevel(level));
            ((VillagerEntityInvoker) villager).hermitHuts$fillRecipes(world);
        }
        villager.setVillagerXp(VillagerData.getMaxXpPerLevel(VillagerData.MAX_VILLAGER_LEVEL - 1));
    }
}
