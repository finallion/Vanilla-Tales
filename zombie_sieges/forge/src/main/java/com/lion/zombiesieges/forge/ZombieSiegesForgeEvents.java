package com.lion.zombiesieges.forge;

import com.lion.zombiesieges.ZombieSieges;
import com.lion.zombiesieges.command.ZombieSiegesCommand;
import com.lion.zombiesieges.siege.SiegeManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ZombieSieges.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ZombieSiegesForgeEvents {
    private ZombieSiegesForgeEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        ZombieSiegesCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
            SiegeManager.onWorldTick(world);
        }
    }
}
