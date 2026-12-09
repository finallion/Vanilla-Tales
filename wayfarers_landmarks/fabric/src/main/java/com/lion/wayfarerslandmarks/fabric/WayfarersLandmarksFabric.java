package com.lion.wayfarerslandmarks.fabric;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.structure.LandmarkManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public class WayfarersLandmarksFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        WayfarersLandmarks.init();
        PayloadTypeRegistry.clientboundPlay().register(LandmarkPayload.ID, LandmarkPayload.CODEC);
        ServerTickEvents.END_LEVEL_TICK.register(LandmarkManager::tick);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> LandmarkManager.clearPin(newPlayer));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LandmarkManager.forgetPlayer(handler.player.getUUID()));
    }
}
