package com.lion.wayfarerslandmarks.fabric;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import net.fabricmc.api.ModInitializer;

public class WayfarersLandmarksFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        WayfarersLandmarks.init();
    }
}
