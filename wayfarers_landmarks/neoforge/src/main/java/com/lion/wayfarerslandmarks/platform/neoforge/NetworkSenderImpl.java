package com.lion.wayfarerslandmarks.platform.neoforge;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NetworkSenderImpl {
    private NetworkSenderImpl() {}

    public static boolean canSend(ServerPlayerEntity player) {
        return player.networkHandler.hasChannel(LandmarkPayload.ID);
    }

    public static void send(ServerPlayerEntity player, LandmarkPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
