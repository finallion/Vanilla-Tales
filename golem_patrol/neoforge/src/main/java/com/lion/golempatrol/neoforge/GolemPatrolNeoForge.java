package com.lion.golempatrol.neoforge;

import com.lion.golempatrol.GolemPatrol;
import net.neoforged.fml.common.Mod;

@Mod(GolemPatrol.MOD_ID)
public class GolemPatrolNeoForge {
    public GolemPatrolNeoForge() {
        GolemPatrol.init();
    }
}