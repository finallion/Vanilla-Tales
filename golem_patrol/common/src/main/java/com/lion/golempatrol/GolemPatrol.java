package com.lion.golempatrol;

import com.lion.golempatrol.config.GolemPatrolConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class GolemPatrol {
    public static final String MOD_ID = "golem_patrol";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private GolemPatrol() {}

    public static void init() {
        GolemPatrolConfig.load();
    }
}
