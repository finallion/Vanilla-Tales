package com.lion.wayfarerslandmarks.network;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record LandmarkPayload(
        Identifier structureId,
        Component title,
        Component subtitle,
        List<Hint> hints,
        Kind kind
) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<LandmarkPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(WayfarersLandmarks.MOD_ID, "title"));
    public static final StreamCodec<FriendlyByteBuf, LandmarkPayload> CODEC = StreamCodec.ofMember(LandmarkPayload::write, LandmarkPayload::read);

    private static final int MAX_HINTS = 32;
    private static final int MAX_DETAIL_LENGTH = 256;
    private static final int MAX_COUNT = 999_999;

    public enum Kind {
        INTRO,
        PINNED,
        UPDATE,
        LEAVE
    }

    public static LandmarkPayload leave(Identifier structureId) {
        return new LandmarkPayload(structureId, Component.empty(), Component.empty(), List.of(), Kind.LEAVE);
    }

    @Override
    public CustomPacketPayload.Type<LandmarkPayload> type() {
        return ID;
    }

    /// The kind is the last field. A buffer without it reads as INTRO.
    private void write(FriendlyByteBuf buf) {
        buf.writeIdentifier(structureId);
        buf.writeBoolean(kind == Kind.LEAVE);
        ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buf, title);
        ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buf, subtitle);
        buf.writeVarInt(hints.size());
        for (Hint hint : hints) {
            buf.writeEnum(hint.type());
            buf.writeVarInt(hint.count());
            buf.writeUtf(StringUtils.truncate(hint.detail(), MAX_DETAIL_LENGTH));
        }
        buf.writeEnum(kind);
    }

    private static LandmarkPayload read(FriendlyByteBuf buf) {
        Identifier structureId = buf.readIdentifier();
        boolean leave = buf.isReadable() && buf.readBoolean();
        Component title = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buf);
        Component subtitle = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buf);
        int count = clamp(buf.readVarInt(), MAX_HINTS);
        List<Hint> hints = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            HintType type = buf.readEnum(HintType.class);
            int hintCount = clamp(buf.readVarInt(), MAX_COUNT);
            String detail = buf.readUtf(MAX_DETAIL_LENGTH);
            hints.add(new Hint(type, hintCount, detail));
        }
        Kind kind = buf.isReadable() ? buf.readEnum(Kind.class) : Kind.INTRO;

        if (leave) {
            kind = Kind.LEAVE;
        }

        return new LandmarkPayload(structureId, title, subtitle, hints, kind);
    }

    private static int clamp(int value, int max) {
        return Math.min(Math.max(value, 0), max);
    }
}
