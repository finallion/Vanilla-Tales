package com.lion.raidaftermath.advancement;

import com.lion.raidaftermath.RaidAftermath;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class Advancements {
    private Advancements() {}

    public static void grant(ServerPlayerEntity player, String advancementId) {
        MinecraftServer server = player.getEntityWorld().getServer();

        if (server == null) {
            return;
        }

        AdvancementEntry advancement = server.getAdvancementLoader().get(Identifier.of(RaidAftermath.MOD_ID, advancementId));

        if (advancement == null) {
            return;
        }

        player.getAdvancementTracker().grantCriterion(advancement, "trigger");
    }
}
