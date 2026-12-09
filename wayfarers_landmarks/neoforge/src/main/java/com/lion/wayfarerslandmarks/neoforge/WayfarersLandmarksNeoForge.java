package com.lion.wayfarerslandmarks.neoforge;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.hud.HudState;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.neoforge.client.WayfarersLandmarksHud;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(WayfarersLandmarks.MOD_ID)
public class WayfarersLandmarksNeoForge {
    public WayfarersLandmarksNeoForge(IEventBus modBus, Dist dist) {
        WayfarersLandmarks.init();
        modBus.addListener(this::registerPayloads);

        if (dist == Dist.CLIENT) {
            WayfarersLandmarksHud.init(modBus);
        }
    }

    /// Optional so a vanilla client, which never opens this channel, can still join.
    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToClient(LandmarkPayload.ID, LandmarkPayload.CODEC, (payload, context) -> HudState.accept(payload));
    }
}
