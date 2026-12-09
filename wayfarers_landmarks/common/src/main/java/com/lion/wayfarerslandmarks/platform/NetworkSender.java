package com.lion.wayfarerslandmarks.platform;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.server.level.ServerPlayer;

public final class NetworkSender {
    private NetworkSender() {}

    @ExpectPlatform
    public static boolean canSend(ServerPlayer player) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void send(ServerPlayer player, LandmarkPayload payload) {
        throw new AssertionError();
    }
}
