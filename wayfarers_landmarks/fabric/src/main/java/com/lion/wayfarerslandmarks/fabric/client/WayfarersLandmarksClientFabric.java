package com.lion.wayfarerslandmarks.fabric.client;

import com.lion.wayfarerslandmarks.client.FadingItemDrawer;
import com.lion.wayfarerslandmarks.client.LandmarkHudRenderer;
import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.HudState;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;

public class WayfarersLandmarksClientFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudConfig.load();
        SpecialGuiElementRegistry.register(context -> FadingItemDrawer.newRenderer(context.vertexConsumers()));
        ClientPlayNetworking.registerGlobalReceiver(LandmarkPayload.ID, (payload, context) -> HudState.accept(payload));
        HudRenderCallback.EVENT.register((context, tickCounter) -> LandmarkHudRenderer.render(context));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> HudState.reset());
    }
}
