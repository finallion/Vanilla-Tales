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
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

public class OccupiedVillagesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        OccupiedVillages.init();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            OccupiedVillagesCommand.register(dispatcher));

        ServerTickEvents.END_LEVEL_TICK.register(VillageTicker::tick);
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> VillageOccupier.onEntityLoad(world, entity));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                PlayerDeathEvents.onDeath(player);
            }

            GarrisonDeathEvents.onDeath(entity, source);
        });

        // Runs before the default phase, so another mod's pickup or trade hook never sees a captive first.
        Identifier earlyPhase = Identifier.fromNamespaceAndPath(OccupiedVillages.MOD_ID, "captive_interaction");
        UseEntityCallback.EVENT.addPhaseOrdering(earlyPhase, Event.DEFAULT_PHASE);
        UseEntityCallback.EVENT.register(earlyPhase, (player, world, hand, entity, hitResult) -> {
            if (world.isClientSide()) {
                return InteractionResult.PASS;
            }

            return CaptiveInteraction.blocks(player, entity) ? InteractionResult.FAIL : InteractionResult.PASS;
        });
    }
}
