package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import java.util.List;
import net.minecraft.util.RandomSource;

public final class BondNames {
    public static final List<String> DEFAULT_NAMES = List.of(
            "Alex",
            "Sam",
            "Jordan",
            "Riley",
            "Casey",
            "Morgan",
            "Taylor",
            "Jamie",
            "Avery",
            "Quinn",
            "Charlie",
            "Drew",
            "Reese",
            "Skyler",
            "Rowan",
            "Blake",
            "Cameron",
            "Emerson",
            "Hayden",
            "Kendall",
            "Logan",
            "Parker",
            "Peyton",
            "Sage",
            "Shawn",
            "Sydney",
            "Bailey",
            "Dakota",
            "Finley",
            "Harper",
            "Jesse",
            "Kai",
            "Lane",
            "Marlowe",
            "Noel",
            "Oakley",
            "Remy",
            "Robin",
            "Tatum",
            "Wren"
    );

    private BondNames() {}

    public static String random(RandomSource random) {
        List<String> names = BondedPairsConfig.get().names;
        return names.get(random.nextInt(names.size()));
    }
}
