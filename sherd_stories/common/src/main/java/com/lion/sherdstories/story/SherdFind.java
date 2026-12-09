package com.lion.sherdstories.story;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

public final class SherdFind {
    public static final String NBT_KEY = "sherd_stories:find";
    private static final String STRUCTURE = "structure";
    private static final String START = "start";
    private static final String POS = "pos";
    private static final String DIM = "dim";

    private SherdFind() {}

    public static void tag(ItemStack sherd, ServerWorld world, BlockPos pos) {
        StructureLookup.Result result = StructureLookup.find(world, pos);

        if (result == null) {
            return;
        }

        NbtCompound find = new NbtCompound();
        find.putString(STRUCTURE, result.id().toString());
        find.putLong(START, result.start().asLong());
        find.putLong(POS, pos.asLong());
        find.putString(DIM, world.getRegistryKey().getValue().toString());
        apply(sherd, find);
    }

    public static void apply(ItemStack sherd, NbtCompound find) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, sherd, nbt -> nbt.put(NBT_KEY, find.copy()));
    }

    @Nullable
    public static NbtCompound read(ItemStack sherd) {
        NbtComponent custom = sherd.get(DataComponentTypes.CUSTOM_DATA);

        if (custom == null) {
            return null;
        }

        NbtCompound nbt = custom.copyNbt();

        if (!nbt.contains(NBT_KEY, NbtElement.COMPOUND_TYPE)) {
            return null;
        }

        NbtCompound find = nbt.getCompound(NBT_KEY);
        return isValid(find) ? find : null;
    }

    public static boolean isValid(@Nullable NbtCompound find) {
        return find != null
            && find.contains(STRUCTURE, NbtElement.STRING_TYPE)
            && Identifier.tryParse(find.getString(STRUCTURE)) != null
            && find.contains(START, NbtElement.LONG_TYPE)
            && find.contains(POS, NbtElement.LONG_TYPE);
    }

    public static boolean sameOrigin(NbtCompound a, NbtCompound b) {
        return a.getString(STRUCTURE).equals(b.getString(STRUCTURE)) && a.getLong(START) == b.getLong(START);
    }

    public static boolean inDimension(NbtCompound find, Identifier dimension) {
        return !find.contains(DIM, NbtElement.STRING_TYPE) || find.getString(DIM).equals(dimension.toString());
    }

    public static Identifier structureId(NbtCompound find) {
        return Identifier.of(find.getString(STRUCTURE));
    }

    public static BlockPos pos(NbtCompound find) {
        return BlockPos.fromLong(find.getLong(POS));
    }
}
