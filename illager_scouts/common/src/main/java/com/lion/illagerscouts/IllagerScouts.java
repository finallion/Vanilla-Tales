package com.lion.illagerscouts;

import com.lion.illagerscouts.config.IllagerScoutsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class IllagerScouts {
    public static final String MOD_ID = "illager_scouts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private IllagerScouts() {}

    public static void init() {
        IllagerScoutsConfig.load();
    }
}
