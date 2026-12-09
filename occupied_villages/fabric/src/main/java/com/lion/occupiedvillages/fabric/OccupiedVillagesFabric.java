package com.lion.occupiedvillages.fabric;

import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.command.OccupiedVillagesCommand;
import com.lion.occupiedvillages.village.CaptiveInteraction;
import com.lion.occupiedvillages.village.GarrisonDeathEvents;
import com.lion.occupiedvillages.village.PlayerDeathEvents;
import com.lion.occupiedvillages.village.VillageOccupier;
import com.lion.occupiedvillages.village.VillageTicker;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class OccupiedVillagesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        OccupiedVillages.init();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            OccupiedVillagesCommand.register(dispatcher));

        ServerTickEvents.END_WORLD_TICK.register(VillageTicker::tick);
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> VillageOccupier.onEntityLoad(world, entity));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) {
                PlayerDeathEvents.onDeath(player);
            }

            GarrisonDeathEvents.onDeath(entity, source);
        });

        // Runs before the default phase, so another mod's pickup or trade hook never sees a captive first.
        Identifier earlyPhase = Identifier.of(OccupiedVillages.MOD_ID, "captive_interaction");
        UseEntityCallback.EVENT.addPhaseOrdering(earlyPhase, Event.DEFAULT_PHASE);
        UseEntityCallback.EVENT.register(earlyPhase, (player, world, hand, entity, hitResult) -> {
            if (world.isClient()) {
                return ActionResult.PASS;
            }

            return CaptiveInteraction.blocks(player, entity) ? ActionResult.FAIL : ActionResult.PASS;
        });
    }
}
