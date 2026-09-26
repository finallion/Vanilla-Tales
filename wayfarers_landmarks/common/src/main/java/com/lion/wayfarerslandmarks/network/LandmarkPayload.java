package com.lion.wayfarerslandmarks.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;

public record LandmarkPayload(Identifier structureId, Text title, Text subtitle, List<Hint> hints) {
    private static final int MAX_HINTS = 32;
    private static final int MAX_DETAIL_LENGTH = 256;
    private static final int MAX_COUNT = 999_999;

    public void write(PacketByteBuf buf) {
        buf.writeIdentifier(structureId);
        buf.writeText(title);
        buf.writeText(subtitle);
        buf.writeVarInt(hints.size());
        for (Hint hint : hints) {
            buf.writeEnumConstant(hint.type());
            buf.writeVarInt(hint.count());
            buf.writeString(StringUtils.truncate(hint.detail(), MAX_DETAIL_LENGTH));
        }
    }

    public static LandmarkPayload read(PacketByteBuf buf) {
        Identifier structureId = buf.readIdentifier();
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
        return new LandmarkPayload(structureId, title, subtitle, hints);
    }

    private static int clamp(int value, int max) {
        return Math.min(Math.max(value, 0), max);
    }
}
