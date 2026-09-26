package com.lion.wayfarerslandmarks.forge;

import com.lion.wayfarerslandmarks.WayfarersLandmarks;
import com.lion.wayfarerslandmarks.platform.forge.WayfarersNetwork;
import net.minecraftforge.fml.common.Mod;

@Mod(WayfarersLandmarks.MOD_ID)
public class WayfarersLandmarksForge {
    public WayfarersLandmarksForge() {
        WayfarersLandmarks.init();
        WayfarersNetwork.register();
    }
}
