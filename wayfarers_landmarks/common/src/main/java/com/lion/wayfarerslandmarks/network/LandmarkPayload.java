package com.lion.wayfarerslandmarks.network;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.Text;
import net.minecraft.text.TextCodecs;
import net.minecraft.util.Identifier;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

public record LandmarkPayload(Identifier structureId, Text title, Text subtitle, List<Hint> hints, Kind kind) implements CustomPayload {
    public static final CustomPayload.Id<LandmarkPayload> ID = new CustomPayload.Id<>(Identifier.of(WayfarersLandmarks.MOD_ID, "title"));
    public static final PacketCodec<PacketByteBuf, LandmarkPayload> CODEC = PacketCodec.of(LandmarkPayload::write, LandmarkPayload::read);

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
        return new LandmarkPayload(structureId, Text.empty(), Text.empty(), List.of(), Kind.LEAVE);
    }

    @Override
    public CustomPayload.Id<LandmarkPayload> getId() {
        return ID;
    }

    /// The kind is the last field. A buffer without it reads as INTRO.
    private void write(PacketByteBuf buf) {
        buf.writeIdentifier(structureId);
        buf.writeBoolean(kind == Kind.LEAVE);
        TextCodecs.PACKET_CODEC.encode(buf, title);
        TextCodecs.PACKET_CODEC.encode(buf, subtitle);
        buf.writeVarInt(hints.size());
        for (Hint hint : hints) {
            buf.writeEnumConstant(hint.type());
            buf.writeVarInt(hint.count());
            buf.writeString(StringUtils.truncate(hint.detail(), MAX_DETAIL_LENGTH));
        }
        buf.writeEnumConstant(kind);
    }

    private static LandmarkPayload read(PacketByteBuf buf) {
        Identifier structureId = buf.readIdentifier();
        boolean leave = buf.isReadable() && buf.readBoolean();
        Text title = TextCodecs.PACKET_CODEC.decode(buf);
        Text subtitle = TextCodecs.PACKET_CODEC.decode(buf);
        int count = clamp(buf.readVarInt(), MAX_HINTS);
        List<Hint> hints = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            HintType type = buf.readEnumConstant(HintType.class);
            int hintCount = clamp(buf.readVarInt(), MAX_COUNT);
            String detail = buf.readString(MAX_DETAIL_LENGTH);
            hints.add(new Hint(type, hintCount, detail));
        }
        Kind kind = buf.isReadable() ? buf.readEnumConstant(Kind.class) : Kind.INTRO;

        if (leave) {
            kind = Kind.LEAVE;
        }

        return new LandmarkPayload(structureId, title, subtitle, hints, kind);
    }

    private static int clamp(int value, int max) {
        return Math.min(Math.max(value, 0), max);
    }
}
