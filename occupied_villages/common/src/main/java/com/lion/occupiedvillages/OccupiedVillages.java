package com.lion.occupiedvillages;

import com.lion.occupiedvillages.config.OccupiedVillagesConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class OccupiedVillages {
    public static final String MOD_ID = "occupied_villages";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private OccupiedVillages() {}

    public static void init() {
        OccupiedVillagesConfig.load();
    }
}