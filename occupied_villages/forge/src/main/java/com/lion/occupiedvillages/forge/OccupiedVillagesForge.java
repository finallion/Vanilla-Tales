package com.lion.occupiedvillages.forge;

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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(OccupiedVillages.MOD_ID)
public class OccupiedVillagesForge {
    public OccupiedVillagesForge() {
        OccupiedVillages.init();
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        OccupiedVillagesCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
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
        if (event.getLevel().isClient) {
            return;
        }

        if (CaptiveInteraction.blocks(event.getEntity(), event.getTarget())) {
            event.setCancellationResult(ActionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getLevel().isClient) {
            return;
        }

        if (CaptiveInteraction.blocks(event.getEntity(), event.getTarget())) {
            event.setCancellationResult(ActionResult.FAIL);
            event.setCanceled(true);
        }
    }
}
