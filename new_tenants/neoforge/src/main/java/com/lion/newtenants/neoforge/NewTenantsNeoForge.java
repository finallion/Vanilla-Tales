package com.lion.newtenants.neoforge;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.command.NewTenantsCommand;
import com.lion.newtenants.site.SiteManager;
import com.lion.newtenants.site.TenantEvents;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@Mod(NewTenants.MOD_ID)
public class NewTenantsNeoForge {
    public NewTenantsNeoForge() {
        NewTenants.init();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                NewTenantsCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel world) {
                SiteManager.tick(world);
            }
        });
        NeoForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (LivingDeathEvent event) ->
                TenantEvents.onDeath(event.getEntity(), event.getSource())
        );
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract event) ->
                TenantEvents.onInteract(event.getEntity(), event.getTarget()));
        NeoForge.EVENT_BUS.addListener((LivingConversionEvent.Post event) ->
                TenantEvents.onConversion(event.getEntity(), event.getOutcome()));
    }
}
