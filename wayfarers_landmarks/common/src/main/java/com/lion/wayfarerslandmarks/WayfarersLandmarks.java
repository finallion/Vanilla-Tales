package com.lion.wayfarerslandmarks;

import com.lion.wayfarerslandmarks.config.WayfarersLandmarksConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class WayfarersLandmarks {
    public static final String MOD_ID = "wayfarers_landmarks";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private WayfarersLandmarks() {}

    public static void init() {
        WayfarersLandmarksConfig.load();
    }
}
