package com.lion.occupiedvillages.fabric;

import com.lion.occupiedvillages.OccupiedVillages;
import net.fabricmc.api.ModInitializer;

public class OccupiedVillagesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        OccupiedVillages.init();
    }
}