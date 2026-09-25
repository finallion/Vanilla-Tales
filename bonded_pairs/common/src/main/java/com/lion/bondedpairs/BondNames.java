package com.lion.bondedpairs;

import net.minecraft.util.math.random.Random;

import java.util.List;

public final class BondNames {
    private static final List<String> NAMES = List.of(
            "Alex", "Sam", "Jordan", "Riley", "Casey", "Morgan", "Taylor", "Jamie", "Avery", "Quinn",
            "Charlie", "Drew", "Reese", "Skyler", "Rowan", "Blake", "Cameron", "Emerson", "Hayden", "Kendall",
            "Logan", "Parker", "Peyton", "Sage", "Shawn", "Sydney", "Bailey", "Dakota", "Finley", "Harper",
            "Jesse", "Kai", "Lane", "Marlowe", "Noel", "Oakley", "Remy", "Robin", "Tatum", "Wren"
    );

    private BondNames() {}

    public static String random(Random random) {
        return NAMES.get(random.nextInt(NAMES.size()));
    }
}
