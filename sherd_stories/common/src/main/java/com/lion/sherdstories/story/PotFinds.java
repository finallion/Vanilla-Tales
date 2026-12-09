package com.lion.sherdstories.story;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.TypedEntityData;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.util.ErrorReporter;
import org.jetbrains.annotations.Nullable;

/// The four sherd finds carried by a pot, in the vanilla side order back, left, right, front.
public final class PotFinds {
    public static final String NBT_KEY = "sherd_stories:finds";

    private PotFinds() {}

    @Nullable
    public static NbtCompound readBlockEntityNbt(ItemStack pot) {
        TypedEntityData<BlockEntityType<?>> component = pot.get(DataComponentTypes.BLOCK_ENTITY_DATA);
        return component != null ? component.copyNbtWithoutId() : null;
    }

    public static void writeBlockEntityNbt(ItemStack pot, NbtCompound blockEntityNbt) {
        NbtWriteView view = NbtWriteView.create(ErrorReporter.EMPTY);
        view.getNbt().copyFrom(blockEntityNbt);
        BlockItem.setBlockEntityData(pot, BlockEntityType.DECORATED_POT, view);
    }

    public static NbtList empty() {
        NbtList list = new NbtList();
        for (int i = 0; i < 4; i++) {
            list.add(new NbtCompound());
        }
        return list;
    }

    public static NbtList fromIngredients(ItemStack back, ItemStack left, ItemStack right, ItemStack front) {
        NbtList list = new NbtList();
        for (ItemStack ingredient : new ItemStack[] {back, left, right, front}) {
            NbtCompound find = SherdFind.read(ingredient);
            list.add(find != null ? find.copy() : new NbtCompound());
        }
        return list;
    }

    public static NbtList read(@Nullable NbtCompound root) {
        if (root != null) {
            NbtList list = root.getListOrEmpty(NBT_KEY);

            if (list.size() == 4) {
                return list.copy();
            }
        }

        return empty();
    }

    public static void write(NbtCompound root, NbtList finds) {
        if (isAllEmpty(finds)) {
            root.remove(NBT_KEY);
        } else {
            root.put(NBT_KEY, finds.copy());
        }
    }

    public static boolean isAllEmpty(NbtList finds) {
        for (int i = 0; i < finds.size(); i++) {
            if (!finds.getCompoundOrEmpty(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isComplete(NbtList finds) {
        if (finds.size() != 4) {
            return false;
        }

        NbtCompound first = finds.getCompoundOrEmpty(0);

        if (!SherdFind.isValid(first)) {
            return false;
        }

        for (int i = 1; i < 4; i++) {
            NbtCompound find = finds.getCompoundOrEmpty(i);

            if (!SherdFind.isValid(find) || !SherdFind.sameOrigin(first, find)) {
                return false;
            }
        }
        return true;
    }
}
