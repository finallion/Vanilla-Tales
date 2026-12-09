package com.lion.newtenants;

import com.lion.newtenants.config.NewTenantsConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NewTenants {
    public static final String MOD_ID = "new_tenants";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private NewTenants() {}

    public static void init() {
        NewTenantsConfig.load();
    }
}
