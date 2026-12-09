package com.lion.newtenants.advancement;

import com.lion.newtenants.NewTenants;
import net.minecraft.advancement.Advancement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class Advancements {
    private static final String ROOT = "root";

    private Advancements() {}

    public static void grant(ServerPlayerEntity player, String advancementId) {
        MinecraftServer server = player.getServer();

        if (server == null) {
            return;
        }

        Advancement advancement = server.getAdvancementLoader().get(new Identifier(NewTenants.MOD_ID, advancementId));

        if (advancement == null) {
            return;
        }

        player.getAdvancementTracker().grantCriterion(advancement, "trigger");
        Advancement root = server.getAdvancementLoader().get(new Identifier(NewTenants.MOD_ID, ROOT));

        if (root != null) {
            player.getAdvancementTracker().grantCriterion(root, "trigger");
        }
    }
}
