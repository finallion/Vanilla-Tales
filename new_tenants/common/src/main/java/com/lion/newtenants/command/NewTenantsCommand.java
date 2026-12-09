package com.lion.newtenants.command;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteFinder;
import com.lion.newtenants.site.SiteManager;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.tenant.Interior;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.command.permission.Permission;
import net.minecraft.command.permission.PermissionLevel;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

public final class NewTenantsCommand {
    private static final int SEARCH_RANGE = 64;

    private NewTenantsCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("newtenants")
                .requires(source -> source.getPermissions().hasPermission(new Permission.Level(PermissionLevel.GAMEMASTERS)))
                .then(CommandManager.literal("info").executes(NewTenantsCommand::info))
                .then(CommandManager.literal("spawn").executes(NewTenantsCommand::spawn))
                .then(CommandManager.literal("reset").executes(NewTenantsCommand::reset)));
    }

    private static int info(CommandContext<ServerCommandSource> context) {
        Site site = nearest(context.getSource());

        if (site == null) {
            return 0;
        }

        SiteRecord record = SiteState.get(site.world()).peek(site.key());
        ServerCommandSource source = context.getSource();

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
        source.sendFeedback(() -> Text.literal(message), true);
        return 1;
    }

    private static int spawn(CommandContext<ServerCommandSource> context) {
        Site site = nearest(context.getSource());

        if (site == null) {
            return 0;
        }

        if (!isFullyLoaded(context, site)) {
            return 0;
        }

        if (!SiteManager.forceSpawn(site)) {
            context.getSource().sendError(Text.literal("No tenant could spawn at " + site.structureId()));
            return 0;
        }

        context.getSource().sendFeedback(() -> Text.literal("Tenants spawned at " + site.structureId()), true);
        return 1;
    }

    private static int reset(CommandContext<ServerCommandSource> context) {
        Site site = nearest(context.getSource());

        if (site == null) {
            return 0;
        }

        if (!isFullyLoaded(context, site)) {
            return 0;
        }

        SiteManager.reset(site);
        context.getSource().sendFeedback(() -> Text.literal("Record removed for " + site.structureId()), true);
        return 1;
    }

    /// Block changes need loaded chunks, so every command that resets checks the whole site first.
    private static boolean isFullyLoaded(CommandContext<ServerCommandSource> context, Site site) {
        if (Interior.isLoaded(site.world(), site.bounds())) {
            return true;
        }

        context.getSource().sendError(Text.literal("The site is not fully loaded"));
        return false;
    }

    private static Site nearest(ServerCommandSource source) {
        Site site = SiteFinder.nearestByBounds(source.getWorld(), source.getPosition(), SEARCH_RANGE);

        if (site == null) {
            source.sendError(Text.literal("No site within " + SEARCH_RANGE + " blocks"));
        }

        return site;
    }
}
