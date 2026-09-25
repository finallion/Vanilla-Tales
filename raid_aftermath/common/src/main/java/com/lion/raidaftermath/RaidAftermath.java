package com.lion.raidaftermath;

import com.lion.raidaftermath.config.RaidAftermathConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RaidAftermath {
    public static final String MOD_ID = "raid_aftermath";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private RaidAftermath() {}

    public static void init() {
        RaidAftermathConfig.load();
    }
}
