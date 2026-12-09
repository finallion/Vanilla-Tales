package com.lion.creaturecatalogue;

import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CreatureCatalogue {
    public static final String MOD_ID = "creature_catalogue";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private CreatureCatalogue() {}

    public static void init() {
        CreatureCatalogueConfig.load();
    }
}
