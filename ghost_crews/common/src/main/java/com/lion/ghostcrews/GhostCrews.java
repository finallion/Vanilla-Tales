package com.lion.ghostcrews;

import com.lion.ghostcrews.config.GhostCrewsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GhostCrews {
    public static final String MOD_ID = "ghost_crews";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private GhostCrews() {}

    public static void init() {
        GhostCrewsConfig.load();
    }
}