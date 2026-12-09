package com.lion.wayfarerslandmarks.forge.client;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.client.LandmarkHudRenderer;
import com.lion.wayfarerslandmarks.config.HudConfig;
import com.lion.wayfarerslandmarks.hud.HudState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/// Forge loads this class only on the client, since the subscriber is restricted to Dist.CLIENT.
@Mod.EventBusSubscriber(modid = WayfarersLandmarks.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class WayfarersLandmarksHud {
    private WayfarersLandmarksHud() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        HudConfig.load();
        MinecraftForge.EVENT_BUS.addListener(WayfarersLandmarksHud::onLoggingOut);
    }

    @SubscribeEvent
    public static void onRegisterOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll(
                "title",
                (gui, context, partialTick, screenWidth, screenHeight) ->
                LandmarkHudRenderer.render(context)
        );
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        HudState.reset();
    }
}
