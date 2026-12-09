package com.lion.newtenants.forge;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.command.NewTenantsCommand;
import com.lion.newtenants.site.SiteManager;
import com.lion.newtenants.site.TenantEvents;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingConversionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

@Mod(NewTenants.MOD_ID)
public class NewTenantsForge {
    public NewTenantsForge() {
        NewTenants.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                NewTenantsCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
                SiteManager.tick(world);
            }
        });
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (LivingDeathEvent event) ->
                TenantEvents.onDeath(event.getEntity(), event.getSource())
        );
        MinecraftForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract event) ->
                TenantEvents.onInteract(event.getEntity(), event.getTarget()));
        MinecraftForge.EVENT_BUS.addListener((LivingConversionEvent.Post event) ->
                TenantEvents.onConversion(event.getEntity(), event.getOutcome()));
    }
}
