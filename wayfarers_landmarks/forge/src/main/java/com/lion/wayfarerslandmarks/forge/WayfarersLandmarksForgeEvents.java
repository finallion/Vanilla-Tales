package com.lion.wayfarerslandmarks.forge;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraftforge.event.TickEvent;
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
}
