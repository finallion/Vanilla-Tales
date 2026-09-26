package com.lion.wayfarerslandmarks.fabric;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class WayfarersLandmarksFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        WayfarersLandmarks.init();
        ServerTickEvents.END_WORLD_TICK.register(LandmarkManager::tick);
    }
}
