package com.lion.bondedpairs.fabric;

import com.lion.bondedpairs.BondedPairs;
import net.fabricmc.api.ModInitializer;

public class BondedPairsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        BondedPairs.init();
    }
}