package com.lion.creaturecatalogue.command;

import com.lion.creaturecatalogue.catalogue.CatalogueGroup;
import com.lion.creaturecatalogue.catalogue.CatalogueGroups;
import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

public final class CatalogueCommand {
    private CatalogueCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("creaturecatalogue")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("list").executes(CatalogueCommand::list)));
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        int listed = 0;
        for (CatalogueGroup group : CatalogueGroups.all()) {
            if (!CreatureCatalogueConfig.get().isGroupEnabled(group)) {
                continue;
            }

            String line = (group.rare() ? "rare/" : "") + group.id() + ": " + group.criteria().apply(source.registryAccess()).size() + " criteria";
            source.sendSuccess(() -> Component.literal(line), false);
            listed++;
        }
        return listed;
    }
}
