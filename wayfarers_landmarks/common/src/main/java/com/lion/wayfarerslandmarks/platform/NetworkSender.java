package com.lion.wayfarerslandmarks.platform;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.server.network.ServerPlayerEntity;

public final class NetworkSender {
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
