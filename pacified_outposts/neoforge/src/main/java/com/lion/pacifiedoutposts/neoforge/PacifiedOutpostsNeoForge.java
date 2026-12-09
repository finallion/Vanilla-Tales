package com.lion.pacifiedoutposts.neoforge;

import com.lion.pacifiedoutposts.PacifiedOutposts;
import com.lion.pacifiedoutposts.command.PacifiedOutpostsCommand;
import com.lion.pacifiedoutposts.outpost.OutpostManager;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@Mod(PacifiedOutposts.MOD_ID)
public class PacifiedOutpostsNeoForge {
    public PacifiedOutpostsNeoForge() {
        PacifiedOutposts.init();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                PacifiedOutpostsCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel world) {
                OutpostManager.tick(world);
            }
        });
    }
}
