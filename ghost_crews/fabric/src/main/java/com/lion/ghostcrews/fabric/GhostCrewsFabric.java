package com.lion.ghostcrews.fabric;

import com.lion.ghostcrews.GhostCrews;
import net.fabricmc.api.ModInitializer;

public class GhostCrewsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        GhostCrews.init();
    }
}