package com.lion.sherdstories.fabric;

import com.lion.sherdstories.SherdStories;
import com.lion.sherdstories.story.DecoratedPotInteraction;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;

public class SherdStoriesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        SherdStories.init();
        UseBlockCallback.EVENT.register(DecoratedPotInteraction::onUse);
    }
}