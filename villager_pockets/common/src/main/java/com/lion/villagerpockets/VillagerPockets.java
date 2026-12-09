package com.lion.villagerpockets;

import com.lion.villagerpockets.config.VillagerPocketsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VillagerPockets {
    public static final String MOD_ID = "villager_pockets";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private VillagerPockets() {}

    public static void init() {
        VillagerPocketsConfig.load();
    }
}
