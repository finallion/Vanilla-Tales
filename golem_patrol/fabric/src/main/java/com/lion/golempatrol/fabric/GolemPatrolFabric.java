package com.lion.golempatrol.fabric;

import com.lion.golempatrol.GolemPatrol;
import net.fabricmc.api.ModInitializer;

public class GolemPatrolFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        GolemPatrol.init();
    }
}