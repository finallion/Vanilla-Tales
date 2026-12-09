package com.lion.newtenants.advancement;

import com.lion.newtenants.NewTenants;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class Advancements {
    private static final String ROOT = "root";

    private Advancements() {}

    public static void grant(ServerPlayer player, String advancementId) {
        MinecraftServer server = player.level().getServer();

        if (server == null) {
            return;
        }

        AdvancementHolder advancement = server.getAdvancements().get(Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, advancementId));

        if (advancement == null) {
            return;
        }

        player.getAdvancements().award(advancement, "trigger");
        AdvancementHolder root = server.getAdvancements().get(Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, ROOT));

        if (root != null) {
            player.getAdvancements().award(root, "trigger");
        }
    }
}
