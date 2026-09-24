package com.lion.illagerscouts.fabric;

import com.lion.illagerscouts.IllagerScouts;
import net.fabricmc.api.ModInitializer;

public class IllagerScoutsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        IllagerScouts.init();
    }
}