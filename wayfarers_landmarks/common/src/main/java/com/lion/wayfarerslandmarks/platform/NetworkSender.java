package com.lion.wayfarerslandmarks.platform;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class NetworkSender {
    public static final Identifier CHANNEL = new Identifier(WayfarersLandmarks.MOD_ID, "title");

    private NetworkSender() {}

    @ExpectPlatform
    public static boolean canSend(ServerPlayerEntity player) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void send(ServerPlayerEntity player, LandmarkPayload payload) {
        throw new AssertionError();
    }
}
