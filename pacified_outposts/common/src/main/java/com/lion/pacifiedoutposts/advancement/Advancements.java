package com.lion.pacifiedoutposts.advancement;

import com.lion.pacifiedoutposts.PacifiedOutposts;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class Advancements {
    private Advancements() {}

    public static void grant(ServerPlayer player, String advancementId) {
        MinecraftServer server = player.level().getServer();

        if (server == null) {
            return;
        }

        AdvancementHolder advancement = server.getAdvancements().get(Identifier.fromNamespaceAndPath(PacifiedOutposts.MOD_ID, advancementId));

        if (advancement == null) {
            return;
        }

        player.getAdvancements().award(advancement, "trigger");
    }
}
