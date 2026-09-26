package com.lion.wayfarerslandmarks.platform.fabric;

import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.platform.NetworkSender;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;

public final class NetworkSenderImpl {
    private NetworkSenderImpl() {}

    public static boolean canSend(ServerPlayerEntity player) {
        return ServerPlayNetworking.canSend(player, NetworkSender.CHANNEL);
    }

    public static void send(ServerPlayerEntity player, LandmarkPayload payload) {
        PacketByteBuf buf = PacketByteBufs.create();
        payload.write(buf);
        ServerPlayNetworking.send(player, NetworkSender.CHANNEL, buf);
    }
}
