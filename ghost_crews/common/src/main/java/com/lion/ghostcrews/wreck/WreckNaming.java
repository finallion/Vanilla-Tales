package com.lion.ghostcrews.wreck;

import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class WreckNaming {
    private static final String[] ADJECTIVES = {"Pale", "Silent", "Crimson", "Weeping", "Hollow", "Salted",
            "Bitter", "Restless", "Drowned", "Forgotten", "Grim", "Wandering"};
    private static final String[] NOUNS = {"Gull", "Tern", "Maiden", "Lantern", "Heron", "Widow",
            "Albatross", "Mermaid", "Compass", "Tide", "Anchor", "Siren"};
    private static final String[] FIRST_NAMES = {"Jonas", "Silas", "Mara", "Fenwick", "Perrin",
            "Isolde", "Garrick", "Wren", "Cobb", "Thistle", "Vance", "Orla"};
    private static final String[] SURNAMES = {"Blackwood", "Hollis", "Marrow", "Vane", "Corwin",
            "Drummond", "Ashby", "Pell", "Sorrow", "Cutter"};
    private static final String[] PORTS = {"Port Nassau", "Kingsmouth", "Greywater", "Baytown",
            "Saltford", "Marrowgate"};
    private static final String[] CARGO = {"salted fish", "rum barrels", "bolts of cloth", "spice crates",
            "iron nails", "sugar cane", "coffee beans", "tobacco leaves"};
    private static final String[] LAST_ENTRIES = {
            "The storm took the mast. God help us.",
            "Water in the hold. We cannot pump fast enough.",
            "The crew is quiet tonight. Too quiet.",
            "Land was close. We did not reach it.",
            "The %s will not answer the helm.",
            "We should never have sailed."};
    private static final int[] CAP_COLORS = {0x6B4226, 0x4C6B3A, 0x8A2E2E, 0x3A5C6B, 0x6B5E3A, 0x5A3A6B, 0x2E5C4A, 0x6B3A4E};

    private WreckNaming() {}

    public static WreckIdentity generate(long seed, long key) {
        Random random = Random.create(seed ^ (key * 0x9E3779B97F4A7C15L));
        String shipName = "The " + pick(random, ADJECTIVES) + " " + pick(random, NOUNS);
        int crewSize = 3 + random.nextInt(4);
        String surname = pick(random, SURNAMES);
        List<String> crewNames = new ArrayList<>(crewSize);
        for (int i = 0; i < crewSize; i++) crewNames.add(pick(random, FIRST_NAMES));
        int capColor = CAP_COLORS[random.nextInt(CAP_COLORS.length)];
        String origin = pick(random, PORTS);
        String destination = pick(random, PORTS);
        List<String> cargo = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) cargo.add(pick(random, CARGO));
        String lastEntry = pick(random, LAST_ENTRIES);
        if (lastEntry.contains("%s")) lastEntry = String.format(Locale.ROOT, lastEntry, shipName);
        return new WreckIdentity(shipName, crewSize, surname, crewNames, capColor, origin, destination, cargo, lastEntry);
    }

    private static String pick(Random random, String[] pool) {
        return pool[random.nextInt(pool.length)];
    }
}
