package com.lion.creaturecatalogue.command;

import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import com.lion.creaturecatalogue.catalogue.CatalogueGroup;
import com.lion.creaturecatalogue.catalogue.CatalogueGroups;
import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

public final class CatalogueCommand {
    private CatalogueCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("creaturecatalogue")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("list").executes(CatalogueCommand::list)));
    }

    private static int list(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        int listed = 0;
        for (CatalogueGroup group : CatalogueGroups.all()) {
            if (!CreatureCatalogueConfig.get().isGroupEnabled(group)) {
                continue;
            }

            String line = (group.rare() ? "rare/" : "") + group.id() + ": " + group.criteria().apply(source.getRegistryManager()).size() + " criteria";
            source.sendFeedback(() -> Text.literal(line), false);
            listed++;
        }
        return listed;
    }
}
