package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.network.HintType;
import net.minecraft.util.Identifier;

public final class IconAtlas {
    public static final Identifier TEXTURE = new Identifier(WayfarersLandmarks.MOD_ID, "textures/gui/hints.png");
    public static final int CELL_SIZE = 16;
    public static final int COLUMNS = HintType.values().length;

    private IconAtlas() {}

    public static int u(HintType type) {
        return type.ordinal() * CELL_SIZE;
    }
}
