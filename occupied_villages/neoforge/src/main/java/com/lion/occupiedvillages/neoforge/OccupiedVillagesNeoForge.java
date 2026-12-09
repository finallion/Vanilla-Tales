package com.lion.occupiedvillages.neoforge;

import com.lion.occupiedvillages.OccupiedVillages;
import com.lion.occupiedvillages.command.OccupiedVillagesCommand;
import com.lion.occupiedvillages.village.CaptiveInteraction;
import com.lion.occupiedvillages.village.GarrisonDeathEvents;
import com.lion.occupiedvillages.village.PlayerDeathEvents;
import com.lion.occupiedvillages.village.VillageOccupier;
import com.lion.occupiedvillages.village.VillageTicker;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

@Mod(OccupiedVillages.MOD_ID)
public class OccupiedVillagesNeoForge {
    public OccupiedVillagesNeoForge() {
        OccupiedVillages.init();
        NeoForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        OccupiedVillagesCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onWorldTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerWorld world) {
            VillageTicker.tick(world);
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerWorld world) {
            VillageOccupier.onEntityLoad(world, event.getEntity());
        }
    }

    // LOWEST so a revive mod that cancels the death first keeps this handler from running.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayerEntity player) {
            PlayerDeathEvents.onDeath(player);
        }

        GarrisonDeathEvents.onDeath(event.getEntity(), event.getSource());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClient()) {
            return;
        }

        if (CaptiveInteraction.blocks(event.getEntity(), event.getTarget())) {
            event.setCancellationResult(ActionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClient()) {
            return;
        }

        if (CaptiveInteraction.blocks(event.getEntity(), event.getTarget())) {
            event.setCancellationResult(ActionResult.FAIL);
            event.setCanceled(true);
        }
    }
}
