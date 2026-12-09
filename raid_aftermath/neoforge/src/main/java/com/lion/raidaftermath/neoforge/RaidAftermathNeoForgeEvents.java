package com.lion.raidaftermath.neoforge;

import com.lion.raidaftermath.RaidAftermath;
import com.lion.raidaftermath.command.RaidAftermathCommand;
import com.lion.raidaftermath.tick.RaidAftermathTicker;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = RaidAftermath.MOD_ID)
public final class RaidAftermathNeoForgeEvents {
    private RaidAftermathNeoForgeEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        RaidAftermathCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onWorldTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel world) {
            RaidAftermathTicker.onWorldTick(world);
        }
    }
}
