package com.lion.tombcurses.curse;

import java.util.List;

public final class MummyNames {
    private static final List<String> NAMES = List.of(
            "Ankhet",
            "Sethra",
            "Nebka",
            "Khamet",
            "Userkaf",
            "Meritre",
            "Hatshen",
            "Amenkar",
            "Nefertem",
            "Sobekhotep",
            "Tuthmen",
            "Kemsa",
            "Ramenu",
            "Isetra",
            "Horakht",
            "Neferkar",
            "Senwosret",
            "Merneith",
            "Djedkar",
            "Anukhet",
            "Khaemwas",
            "Bakenra",
            "Taharqen",
            "Pepiset"
    );

    private MummyNames() {}

    public static String forTemple(long templeKey) {
        return NAMES.get(Math.floorMod(Long.hashCode(templeKey), NAMES.size()));
    }
}
