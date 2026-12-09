package com.lion.occupiedvillages.util;

import com.mojang.datafixers.DSL;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.DataFixers;

/// Upgrades vanilla-shaped NBT frozen inside our own PersistentState, which vanilla never datafixes on its own.
public final class DataFix {
    private DataFix() {}

    public static int currentVersion() {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

    public static CompoundTag update(DSL.TypeReference type, CompoundTag nbt, int fromVersion) {
        int to = currentVersion();

        if (fromVersion >= to) {
            return nbt;
        }

        return (CompoundTag) DataFixers.getDataFixer().update(type, new Dynamic<>(NbtOps.INSTANCE, nbt), fromVersion, to).getValue();
    }
}
