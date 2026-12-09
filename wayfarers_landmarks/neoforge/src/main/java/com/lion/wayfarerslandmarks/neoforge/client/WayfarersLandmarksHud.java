package com.lion.wayfarerslandmarks.neoforge.client;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.client.FadingItemDrawer;
import com.lion.wayfarerslandmarks.client.LandmarkHudRenderer;
import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.HudState;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.common.NeoForge;

/// The mod entry point calls this only on the client, so a dedicated server never loads it.
public final class WayfarersLandmarksHud {
    private WayfarersLandmarksHud() {}

    public static void init(IEventBus modBus) {
        HudConfig.load();
        modBus.addListener(WayfarersLandmarksHud::onRegisterLayers);
        modBus.addListener(WayfarersLandmarksHud::onRegisterPictureInPictureRenderers);
        NeoForge.EVENT_BUS.addListener(WayfarersLandmarksHud::onLoggingOut);
    }

    private static void onRegisterLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                Identifier.fromNamespaceAndPath(WayfarersLandmarks.MOD_ID, "title"),
                (context, tickCounter) -> LandmarkHudRenderer.render(context)
        );
    }

    private static void onRegisterPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(FadingItemDrawer.stateClass(), FadingItemDrawer::newRenderer);
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        HudState.reset();
    }
}
