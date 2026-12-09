package com.lion.wayfarerslandmarks.hud;

import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import java.util.Locale;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HintIcons {
    private HintIcons() {}

    public static ItemStack stackFor(Hint hint) {
        return new ItemStack(hint.type() == HintType.BIOME ? biomeItem(hint.detail()) : itemFor(hint.type()));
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

    /// The detail is a category slug such as "ocean", or a biome's readable name such as "Snowy Plains".
    private static Item biomeItem(String detail) {
        String name = detail.toLowerCase(Locale.ROOT);

        if (name.contains("nether")) {
            return Items.NETHERRACK;
        }

        if (name.contains("the_end") || name.startsWith("end")) {
            return Items.END_STONE;
        }

        if (name.contains("deep_ocean")) {
            return Items.PRISMARINE;
        }

        if (name.contains("ocean")) {
            return Items.WATER_BUCKET;
        }

        if (name.contains("river")) {
            return Items.SALMON;
        }

        if (name.contains("beach") || name.contains("desert")) {
            return Items.SAND;
        }

        if (name.contains("badlands")) {
            return Items.RED_SAND;
        }

        if (name.contains("jungle")) {
            return Items.JUNGLE_SAPLING;
        }

        if (name.contains("taiga")) {
            return Items.SPRUCE_SAPLING;
        }

        if (name.contains("savanna")) {
            return Items.ACACIA_SAPLING;
        }

        if (name.contains("cherry")) {
            return Items.CHERRY_SAPLING;
        }

        if (name.contains("forest")) {
            return Items.OAK_SAPLING;
        }

        if (name.contains("swamp") || name.contains("mangrove")) {
            return Items.LILY_PAD;
        }

        if (name.contains("snow") || name.contains("frozen") || name.contains("ice")) {
            return Items.SNOW_BLOCK;
        }

        if (name.contains("mushroom")) {
            return Items.RED_MUSHROOM;
        }

        if (name.contains("mountain") || name.contains("peak") || name.contains("hill")) {
            return Items.STONE;
        }

        return Items.GRASS_BLOCK;
    }
}
