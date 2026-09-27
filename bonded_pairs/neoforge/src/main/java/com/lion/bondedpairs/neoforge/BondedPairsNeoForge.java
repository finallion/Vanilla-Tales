package com.lion.bondedpairs.neoforge;

import com.lion.bondedpairs.BondedPairs;
import net.neoforged.fml.common.Mod;

@Mod(BondedPairs.MOD_ID)
public class BondedPairsNeoForge {
    public BondedPairsNeoForge() {
        BondedPairs.init();
    }
}