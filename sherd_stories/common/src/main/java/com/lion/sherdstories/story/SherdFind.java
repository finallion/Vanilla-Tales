package com.lion.sherdstories.story;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtLong;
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
        NbtCompound find = nbt.getCompoundOrEmpty(NBT_KEY);
        return isValid(find) ? find : null;
    }

    public static boolean isValid(@Nullable NbtCompound find) {
        return find != null
            && find.getString(STRUCTURE).map(Identifier::tryParse).isPresent()
            && find.get(START) instanceof NbtLong
            && find.get(POS) instanceof NbtLong;
    }

    public static boolean sameOrigin(NbtCompound a, NbtCompound b) {
        return a.getString(STRUCTURE, "").equals(b.getString(STRUCTURE, "")) && a.getLong(START, 0L) == b.getLong(START, 0L);
    }

    public static boolean inDimension(NbtCompound find, Identifier dimension) {
        return find.getString(DIM, dimension.toString()).equals(dimension.toString());
    }

    public static Identifier structureId(NbtCompound find) {
        return Identifier.of(find.getString(STRUCTURE, ""));
    }

    public static BlockPos pos(NbtCompound find) {
        return BlockPos.fromLong(find.getLong(POS, 0L));
    }
}
