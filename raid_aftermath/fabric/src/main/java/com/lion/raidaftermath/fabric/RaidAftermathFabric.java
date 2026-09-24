package com.lion.raidaftermath.fabric;

import com.lion.raidaftermath.RaidAftermath;
import net.fabricmc.api.ModInitializer;

public class RaidAftermathFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        RaidAftermath.init();
    }
}