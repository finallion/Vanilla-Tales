package com.lion.sherdstories.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

public final class SherdFind {
    public static final String NBT_KEY = "sherd_stories:find";
    private static final String STRUCTURE = "structure";
    private static final String START = "start";
    private static final String POS = "pos";
    private static final String DIM = "dim";

    private SherdFind() {}

    public static void tag(ItemStack sherd, ServerLevel world, BlockPos pos) {
        StructureLookup.Result result = StructureLookup.find(world, pos);

        if (result == null) {
            return;
        }

        CompoundTag find = new CompoundTag();
        find.putString(STRUCTURE, result.id().toString());
        find.putLong(START, result.start().asLong());
        find.putLong(POS, pos.asLong());
        find.putString(DIM, world.dimension().identifier().toString());
        apply(sherd, find);
    }

    public static void apply(ItemStack sherd, CompoundTag find) {
        CustomData.update(DataComponents.CUSTOM_DATA, sherd, nbt -> nbt.put(NBT_KEY, find.copy()));
    }

    @Nullable
    public static CompoundTag read(ItemStack sherd) {
        CustomData custom = sherd.get(DataComponents.CUSTOM_DATA);

        if (custom == null) {
            return null;
        }

        CompoundTag nbt = custom.copyTag();
        CompoundTag find = nbt.getCompoundOrEmpty(NBT_KEY);
        return isValid(find) ? find : null;
    }

    public static boolean isValid(@Nullable CompoundTag find) {
        return find != null
            && find.getString(STRUCTURE).map(Identifier::tryParse).isPresent()
            && find.get(START) instanceof LongTag
            && find.get(POS) instanceof LongTag;
    }

    public static boolean sameOrigin(CompoundTag a, CompoundTag b) {
        return a.getStringOr(STRUCTURE, "").equals(b.getStringOr(STRUCTURE, "")) && a.getLongOr(START, 0L) == b.getLongOr(START, 0L);
    }

    public static boolean inDimension(CompoundTag find, Identifier dimension) {
        return find.getStringOr(DIM, dimension.toString()).equals(dimension.toString());
    }

    public static Identifier structureId(CompoundTag find) {
        return Identifier.parse(find.getStringOr(STRUCTURE, ""));
    }

    public static BlockPos pos(CompoundTag find) {
        return BlockPos.of(find.getLongOr(POS, 0L));
    }
}
