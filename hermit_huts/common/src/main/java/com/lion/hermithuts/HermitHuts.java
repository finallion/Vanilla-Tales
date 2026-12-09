package com.lion.hermithuts;

import com.lion.hermithuts.config.HermitHutsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class HermitHuts {
    public static final String MOD_ID = "hermit_huts";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private HermitHuts() {}

    public static void init() {
        HermitHutsConfig.load();
    }
}
