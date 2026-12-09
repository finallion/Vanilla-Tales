package com.lion.newtenants.command;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteFinder;
import com.lion.newtenants.site.SiteManager;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.tenant.Interior;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

public final class NewTenantsCommand {
    private static final int SEARCH_RANGE = 64;

    private NewTenantsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("newtenants")
                .requires(source -> source.permissions().hasPermission(new Permission.HasCommandLevel(PermissionLevel.GAMEMASTERS)))
                .then(Commands.literal("info").executes(NewTenantsCommand::info))
                .then(Commands.literal("spawn").executes(NewTenantsCommand::spawn))
                .then(Commands.literal("reset").executes(NewTenantsCommand::reset)));
    }

    private static int info(CommandContext<CommandSourceStack> context) {
        Site site = nearest(context.getSource());

        if (site == null) {
            return 0;
        }

        SiteRecord record = SiteState.get(site.world()).peek(site.key());
        CommandSourceStack source = context.getSource();

        String prefix = site.structureId() + ": ";
        String text;

        if (record == null) {
            text = SiteManager.rollTenants(site)
                    ? prefix + "no tenants have moved in yet (would be " + SiteManager.rollVariant(site).id() + ")"
                    : prefix + "stays empty";
        } else if (record.empty) {
            text = prefix + "stays empty";
        } else if (!record.spawned) {
            text = prefix + "no tenants have moved in yet (would be " + record.variant.id() + ")";
        } else if (record.tenants.isEmpty() && record.resolved) {
            text = record.leader == null ? prefix + "site finished, nobody moved in"
                    : prefix + "all tenants dead, site finished";
        } else {
            text = prefix + "tenants alive " + SiteManager.countAlive(site, record) + "/" + record.movedIn()
                    + ", " + record.variant.id();
        }

        String message = text;
        source.sendSuccess(() -> Component.literal(message), true);
        return 1;
    }

    private static int spawn(CommandContext<CommandSourceStack> context) {
        Site site = nearest(context.getSource());

        if (site == null) {
            return 0;
        }

        if (!isFullyLoaded(context, site)) {
            return 0;
        }

        if (!SiteManager.forceSpawn(site)) {
            context.getSource().sendFailure(Component.literal("No tenant could spawn at " + site.structureId()));
            return 0;
        }

        context.getSource().sendSuccess(() -> Component.literal("Tenants spawned at " + site.structureId()), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context) {
        Site site = nearest(context.getSource());

        if (site == null) {
            return 0;
        }

        if (!isFullyLoaded(context, site)) {
            return 0;
        }

        SiteManager.reset(site);
        context.getSource().sendSuccess(() -> Component.literal("Record removed for " + site.structureId()), true);
        return 1;
    }

    /// Block changes need loaded chunks, so every command that resets checks the whole site first.
    private static boolean isFullyLoaded(CommandContext<CommandSourceStack> context, Site site) {
        if (Interior.isLoaded(site.world(), site.bounds())) {
            return true;
        }

        context.getSource().sendFailure(Component.literal("The site is not fully loaded"));
        return false;
    }

    private static Site nearest(CommandSourceStack source) {
        Site site = SiteFinder.nearestByBounds(source.getLevel(), source.getPosition(), SEARCH_RANGE);

        if (site == null) {
            source.sendFailure(Component.literal("No site within " + SEARCH_RANGE + " blocks"));
        }

        return site;
    }
}
