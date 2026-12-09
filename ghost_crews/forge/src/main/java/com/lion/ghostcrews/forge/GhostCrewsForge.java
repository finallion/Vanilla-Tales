package com.lion.ghostcrews.forge;

import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.command.GhostCrewsCommand;
import com.lion.ghostcrews.wreck.WreckManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;

@Mod(GhostCrews.MOD_ID)
public class GhostCrewsForge {
    public GhostCrewsForge() {
        GhostCrews.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                GhostCrewsCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
                WreckManager.tick(world);
            }
        });
        // LOWEST: a cancelled death (a revive mod) must never reach the crew-death handler.
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (LivingDeathEvent event) ->
                WreckManager.onCrewDeath(event.getEntity(), event.getSource())
        );
    }
}
