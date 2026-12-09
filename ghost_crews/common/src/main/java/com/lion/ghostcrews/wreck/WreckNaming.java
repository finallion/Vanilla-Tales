package com.lion.ghostcrews.wreck;

import com.lion.ghostcrews.config.GhostCrewsConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

public final class WreckNaming {
    private WreckNaming() {}

    public static WreckIdentity generate(long seed, long key) {
        GhostCrewsConfig config = GhostCrewsConfig.get();
        RandomSource random = RandomSource.create(seed ^ (key * 0x9E3779B97F4A7C15L));
        String shipName = config.shipNamePrefix + " " + pick(random, config.adjectives) + " " + pick(random, config.nouns);
        int crewSize = config.crewSizeMin + random.nextInt(config.crewSizeMax - config.crewSizeMin + 1);
        String surname = pick(random, config.surnames);
        List<String> crewNames = new ArrayList<>(crewSize);
        for (int i = 0; i < crewSize; i++) {
            crewNames.add(pick(random, config.crewFirstNames));
        }
        int capColor = GhostCrewsConfig.parseColorOrDefault(pick(random, config.capColors));
        String origin = pick(random, config.ports);
        String destination = pick(random, config.ports);
        List<String> cargo = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) {
            cargo.add(pick(random, config.cargo));
        }
        String lastEntry = pick(random, config.lastLogEntries);
        lastEntry = lastEntry.replace("%s", shipName);
        return new WreckIdentity(shipName, crewSize, surname, crewNames, capColor, origin, destination, cargo, lastEntry);
    }

    private static String pick(RandomSource random, List<String> pool) {
        return pool.get(random.nextInt(pool.size()));
    }
}
