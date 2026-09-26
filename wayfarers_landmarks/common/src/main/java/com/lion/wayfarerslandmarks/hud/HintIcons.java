package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.network.HintType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class HintIcons {
    private HintIcons() {}

    public static ItemStack stackFor(HintType type) {
        return new ItemStack(itemFor(type));
    }

    private static Item itemFor(HintType type) {
        return switch (type) {
            case LOOT -> Items.CHEST;
            case LOOTED -> Items.BARREL;
            case TRAPS -> Items.TRIPWIRE_HOOK;
            case SPAWNERS -> Items.SPAWNER;
            case BIOME -> Items.GRASS_BLOCK;
            case MONSTERS -> Items.ZOMBIE_HEAD;
            case REDSTONE -> Items.REDSTONE;
            case HIDDEN_CONTAINERS -> Items.TRAPPED_CHEST;
            case ARCHAEOLOGY -> Items.BRUSH;
        };
    }
}
