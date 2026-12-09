package com.lion.wayfarerslandmarks.fabric.client;

import com.lion.wayfarerslandmarks.client.FadingItemDrawer;
import com.lion.wayfarerslandmarks.client.LandmarkHudRenderer;
import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.HudState;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.resources.Identifier;

public class WayfarersLandmarksClientFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HudConfig.load();
        PictureInPictureRendererRegistry.register(context -> FadingItemDrawer.newRenderer(context.bufferSource()));
        ClientPlayNetworking.registerGlobalReceiver(LandmarkPayload.ID, (payload, context) -> HudState.accept(payload));
        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("wayfarers_landmarks", "title"),
                (context, tickCounter) -> LandmarkHudRenderer.render(context)
        );
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> HudState.reset());
    }
}
