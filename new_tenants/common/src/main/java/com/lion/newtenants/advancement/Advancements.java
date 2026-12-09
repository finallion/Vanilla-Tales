package com.lion.newtenants.advancement;

import com.lion.newtenants.NewTenants;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class Advancements {
    private static final String ROOT = "root";

    private Advancements() {}

    public static void grant(ServerPlayerEntity player, String advancementId) {
        MinecraftServer server = player.getEntityWorld().getServer();

        if (server == null) {
            return;
        }

        AdvancementEntry advancement = server.getAdvancementLoader().get(Identifier.of(NewTenants.MOD_ID, advancementId));

        if (advancement == null) {
            return;
        }

        player.getAdvancementTracker().grantCriterion(advancement, "trigger");
        AdvancementEntry root = server.getAdvancementLoader().get(Identifier.of(NewTenants.MOD_ID, ROOT));

        if (root != null) {
            player.getAdvancementTracker().grantCriterion(root, "trigger");
        }
    }
}
