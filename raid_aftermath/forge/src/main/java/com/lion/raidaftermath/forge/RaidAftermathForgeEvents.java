package com.lion.raidaftermath.forge;

import com.lion.raidaftermath.RaidAftermath;
import com.lion.raidaftermath.command.RaidAftermathCommand;
import com.lion.raidaftermath.tick.RaidAftermathTicker;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RaidAftermath.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RaidAftermathForgeEvents {
    private RaidAftermathForgeEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        RaidAftermathCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
            RaidAftermathTicker.onWorldTick(world);
        }
    }
}
