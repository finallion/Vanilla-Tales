package com.lion.ghostcrews.neoforge;

import com.lion.ghostcrews.GhostCrews;
import com.lion.ghostcrews.command.GhostCrewsCommand;
import com.lion.ghostcrews.wreck.WreckManager;
import net.minecraft.server.world.ServerWorld;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;

@Mod(GhostCrews.MOD_ID)
public class GhostCrewsNeoForge {
    public GhostCrewsNeoForge() {
        GhostCrews.init();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                GhostCrewsCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerWorld world) {
                WreckManager.tick(world);
            }
        });
        // LOWEST: a cancelled death (a revive mod) must never reach the crew-death handler.
        NeoForge.EVENT_BUS.addListener(
                EventPriority.LOWEST,
                (LivingDeathEvent event) ->
                WreckManager.onCrewDeath(event.getEntity(), event.getSource())
        );
    }
}
