package com.lion.sherdstories.fabric;

import com.lion.sherdstories.SherdStories;
import net.fabricmc.api.ModInitializer;

public class SherdStoriesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        SherdStories.init();
    }
}