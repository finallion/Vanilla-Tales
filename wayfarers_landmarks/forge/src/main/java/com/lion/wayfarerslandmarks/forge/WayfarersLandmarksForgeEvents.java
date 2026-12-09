package com.lion.wayfarerslandmarks.forge;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WayfarersLandmarks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WayfarersLandmarksForgeEvents {
    private WayfarersLandmarksForgeEvents() {}

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerWorld world) {
            LandmarkManager.tick(world);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayerEntity player) {
            LandmarkManager.clearPin(player);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LandmarkManager.forgetPlayer(event.getEntity().getUuid());
    }
}
