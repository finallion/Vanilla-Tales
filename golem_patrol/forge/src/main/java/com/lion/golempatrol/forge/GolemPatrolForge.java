package com.lion.golempatrol.forge;

import com.lion.golempatrol.GolemPatrol;
import net.minecraftforge.fml.common.Mod;

@Mod(GolemPatrol.MOD_ID)
public class GolemPatrolForge {
    public GolemPatrolForge() {
        GolemPatrol.init();
    }
}