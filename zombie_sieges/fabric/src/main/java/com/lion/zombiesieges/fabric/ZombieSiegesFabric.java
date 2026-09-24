package com.lion.zombiesieges.fabric;

import com.lion.zombiesieges.ZombieSieges;
import net.fabricmc.api.ModInitializer;

public class ZombieSiegesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ZombieSieges.init();
    }
}