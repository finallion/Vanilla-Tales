package com.lion.zombiesieges.neoforge;

import com.lion.zombiesieges.ZombieSieges;
import com.lion.zombiesieges.command.ZombieSiegesCommand;
import com.lion.zombiesieges.siege.SiegeManager;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ZombieSieges.MOD_ID)
public final class ZombieSiegesNeoForgeEvents {
    private ZombieSiegesNeoForgeEvents() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        ZombieSiegesCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onWorldTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel world) {
            SiegeManager.onWorldTick(world);
        }
    }
}
