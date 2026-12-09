package com.lion.wayfarerslandmarks.platform.neoforge;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NetworkSenderImpl {
    private NetworkSenderImpl() {}

    public static boolean canSend(ServerPlayer player) {
        return player.connection.hasChannel(LandmarkPayload.ID);
    }

    public static void send(ServerPlayer player, LandmarkPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
