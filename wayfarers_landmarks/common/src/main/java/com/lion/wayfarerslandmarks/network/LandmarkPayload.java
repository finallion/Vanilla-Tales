package com.lion.wayfarerslandmarks.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

public record LandmarkPayload(Identifier structureId, Text title, Text subtitle, List<Hint> hints, Kind kind) {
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

    /// The kind is the last field. A buffer without it reads as INTRO.
    public void write(PacketByteBuf buf) {
        buf.writeIdentifier(structureId);
        buf.writeBoolean(kind == Kind.LEAVE);
        buf.writeText(title);
        buf.writeText(subtitle);
        buf.writeVarInt(hints.size());
        for (Hint hint : hints) {
            buf.writeEnumConstant(hint.type());
            buf.writeVarInt(hint.count());
            buf.writeString(StringUtils.truncate(hint.detail(), MAX_DETAIL_LENGTH));
        }
        buf.writeEnumConstant(kind);
    }

    public static LandmarkPayload read(PacketByteBuf buf) {
        Identifier structureId = buf.readIdentifier();
        boolean leave = buf.isReadable() && buf.readBoolean();
        Text title = buf.readText();
        Text subtitle = buf.readText();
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
