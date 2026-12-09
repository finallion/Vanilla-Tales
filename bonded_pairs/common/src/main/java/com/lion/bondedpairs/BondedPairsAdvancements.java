package com.lion.bondedpairs;

import net.minecraft.advancement.Advancement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class BondedPairsAdvancements {
    private BondedPairsAdvancements() {}

    public static void grant(ServerPlayerEntity player, String advancementId) {
        MinecraftServer server = player.getServer();

        if (server == null) {
            return;
        }

        Advancement advancement = server.getAdvancementLoader().get(new Identifier(BondedPairs.MOD_ID, advancementId));

        if (advancement == null) {
            return;
        }

        player.getAdvancementTracker().grantCriterion(advancement, "trigger");
    }
}
