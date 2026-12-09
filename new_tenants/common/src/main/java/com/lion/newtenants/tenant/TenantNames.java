package com.lion.newtenants.tenant;

import java.util.List;

public final class TenantNames {
    private static final List<String> NAMES = List.of(
            "Alder",
            "Briar",
            "Cedar",
            "Dale",
            "Ember",
            "Fern",
            "Gale",
            "Harbor",
            "Indigo",
            "Juniper",
            "Kestrel",
            "Linden",
            "Marlow",
            "Nettle",
            "Onyx",
            "Pike",
            "Quill",
            "Rowan",
            "Sage",
            "Thorne",
            "Umber",
            "Vesper",
            "Wren",
            "Yarrow"
    );
    private static final List<String> PET_NAMES = List.of(
            "Biscuit",
            "Button",
            "Clover",
            "Ginger",
            "Misty",
            "Mittens",
            "Muffin",
            "Nutmeg",
            "Patches",
            "Pebble",
            "Pepper",
            "Pumpkin",
            "Shadow",
            "Smudge",
            "Socks",
            "Sooty",
            "Tabby",
            "Tigger",
            "Velvet",
            "Whiskers"
    );
    private static final int STEP = 7;

    private TenantNames() {}

    public static String pick(long key, int index) {
        return pick(NAMES, key, index);
    }

    public static String pickPet(long key, int index) {
        return pick(PET_NAMES, key, index);
    }

    private static String pick(List<String> names, long key, int index) {
        long mixed = key * 0x9E3779B97F4A7C15L;
        int base = (int) Math.floorMod(mixed ^ (mixed >>> 32), (long) names.size());
        return names.get((base + index * STEP) % names.size());
    }
}
