package com.lion.pacifiedoutposts;

import com.lion.pacifiedoutposts.config.PacifiedOutpostsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PacifiedOutposts {
    public static final String MOD_ID = "pacified_outposts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private PacifiedOutposts() {}

    public static void init() {
        PacifiedOutpostsConfig.load();
    }
}
