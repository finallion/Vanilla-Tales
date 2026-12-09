package com.lion.newtenants.fabric;

import com.lion.newtenants.NewTenants;
import com.lion.newtenants.command.NewTenantsCommand;
import com.lion.newtenants.site.SiteManager;
import com.lion.newtenants.site.TenantEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.world.InteractionResult;

public class NewTenantsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        NewTenants.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                NewTenantsCommand.register(dispatcher));
        ServerTickEvents.END_LEVEL_TICK.register(SiteManager::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register(TenantEvents::onDeath);
        ServerLivingEntityEvents.MOB_CONVERSION.register((previous, converted, keepEquipment) ->
                TenantEvents.onConversion(previous, converted));
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            TenantEvents.onInteract(player, entity);
            return InteractionResult.PASS;
        });
    }
}
