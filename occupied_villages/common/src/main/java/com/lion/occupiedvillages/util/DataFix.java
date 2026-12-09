package com.lion.occupiedvillages.util;

import com.mojang.datafixers.DSL;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.datafixer.Schemas;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;

/// Upgrades vanilla-shaped NBT frozen inside our own PersistentState, which vanilla never datafixes on its own.
public final class DataFix {
    private DataFix() {}

    public static int currentVersion() {
        return SharedConstants.getGameVersion().getSaveVersion().getId();
    }

    public static NbtCompound update(DSL.TypeReference type, NbtCompound nbt, int fromVersion) {
        int to = currentVersion();

        if (fromVersion >= to) {
            return nbt;
        }

        return (NbtCompound) Schemas.getFixer().update(type, new Dynamic<>(NbtOps.INSTANCE, nbt), fromVersion, to).getValue();
    }
}
