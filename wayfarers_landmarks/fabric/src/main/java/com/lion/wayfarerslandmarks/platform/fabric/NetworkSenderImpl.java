package com.lion.wayfarerslandmarks.platform.fabric;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

public final class NetworkSenderImpl {
    private NetworkSenderImpl() {}

    public static boolean canSend(ServerPlayerEntity player) {
        return ServerPlayNetworking.canSend(player, LandmarkPayload.ID);
    }

    public static void send(ServerPlayerEntity player, LandmarkPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }
}
