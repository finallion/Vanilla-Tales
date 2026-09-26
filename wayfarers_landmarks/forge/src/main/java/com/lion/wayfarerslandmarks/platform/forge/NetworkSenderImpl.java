package com.lion.wayfarerslandmarks.platform.forge;

import com.lion.wayfarerslandmarks.mixin.ServerPlayNetworkHandlerAccessor;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import net.minecraft.network.ClientConnection;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraftforge.network.PacketDistributor;

public final class NetworkSenderImpl {
    private NetworkSenderImpl() {}

    public static boolean canSend(ServerPlayerEntity player) {
        ClientConnection connection = ((ServerPlayNetworkHandlerAccessor) player.networkHandler).wayfarersLandmarks$getConnection();
        return WayfarersNetwork.CHANNEL.isRemotePresent(connection);
    }

    public static void send(ServerPlayerEntity player, LandmarkPayload payload) {
        WayfarersNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }
}
