package com.lion.zombiesieges;

import com.lion.zombiesieges.config.ZombieSiegesConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ZombieSieges {
    public static final String MOD_ID = "zombie_sieges";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private ZombieSieges() {}

    public static void init() {
        ZombieSiegesConfig.load();
    }
}
