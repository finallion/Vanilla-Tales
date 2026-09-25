package com.lion.bondedpairs;

import com.lion.bondedpairs.config.BondedPairsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BondedPairs {
    public static final String MOD_ID = "bonded_pairs";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private BondedPairs() {}

    public static void init() {
        BondedPairsConfig.load();
    }
}