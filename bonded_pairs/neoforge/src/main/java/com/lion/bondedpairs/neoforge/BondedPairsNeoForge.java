package com.lion.bondedpairs.forge;

import com.lion.bondedpairs.BondedPairs;
import net.minecraftforge.fml.common.Mod;

@Mod(BondedPairs.MOD_ID)
public class BondedPairsForge {
    public BondedPairsForge() {
        BondedPairs.init();
    }
}