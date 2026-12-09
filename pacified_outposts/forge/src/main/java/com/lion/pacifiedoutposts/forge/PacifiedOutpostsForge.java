package com.lion.pacifiedoutposts.forge;

import com.lion.pacifiedoutposts.PacifiedOutposts;
import com.lion.pacifiedoutposts.command.PacifiedOutpostsCommand;
import com.lion.pacifiedoutposts.outpost.OutpostManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(PacifiedOutposts.MOD_ID)
public class PacifiedOutpostsForge {
    public PacifiedOutpostsForge() {
        PacifiedOutposts.init();
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                PacifiedOutpostsCommand.register(event.getDispatcher()));
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
                OutpostManager.tick(world);
            }
        });
    }
}
