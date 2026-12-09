package com.lion.sherdstories.story;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jetbrains.annotations.Nullable;

/// The four sherd finds carried by a pot, in the vanilla side order back, left, right, front.
public final class PotFinds {
    public static final String NBT_KEY = "sherd_stories:finds";

    private PotFinds() {}

    @Nullable
    public static CompoundTag readBlockEntityNbt(ItemStack pot) {
        TypedEntityData<BlockEntityType<?>> component = pot.get(DataComponents.BLOCK_ENTITY_DATA);
        return component != null ? component.copyTagWithoutId() : null;
    }

    public static void writeBlockEntityNbt(ItemStack pot, CompoundTag blockEntityNbt) {
        TagValueOutput view = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        view.buildResult().merge(blockEntityNbt);
        BlockItem.setBlockEntityData(pot, BlockEntityTypes.DECORATED_POT, view);
    }

    public static ListTag empty() {
        ListTag list = new ListTag();
        for (int i = 0; i < 4; i++) {
            list.add(new CompoundTag());
        }
        return list;
    }

    public static ListTag fromIngredients(ItemStack back, ItemStack left, ItemStack right, ItemStack front) {
        ListTag list = new ListTag();
        for (ItemStack ingredient : new ItemStack[] {back, left, right, front}) {
            CompoundTag find = SherdFind.read(ingredient);
            list.add(find != null ? find.copy() : new CompoundTag());
        }
        return list;
    }

    public static ListTag read(@Nullable CompoundTag root) {
        if (root != null) {
            ListTag list = root.getListOrEmpty(NBT_KEY);

            if (list.size() == 4) {
                return list.copy();
            }
        }

        return empty();
    }

    public static void write(CompoundTag root, ListTag finds) {
        if (isAllEmpty(finds)) {
            root.remove(NBT_KEY);
        } else {
            root.put(NBT_KEY, finds.copy());
        }
    }

    public static boolean isAllEmpty(ListTag finds) {
        for (int i = 0; i < finds.size(); i++) {
            if (!finds.getCompoundOrEmpty(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static boolean isComplete(ListTag finds) {
        if (finds.size() != 4) {
            return false;
        }

        CompoundTag first = finds.getCompoundOrEmpty(0);

        if (!SherdFind.isValid(first)) {
            return false;
        }

        for (int i = 1; i < 4; i++) {
            CompoundTag find = finds.getCompoundOrEmpty(i);

            if (!SherdFind.isValid(find) || !SherdFind.sameOrigin(first, find)) {
                return false;
            }
        }
        return true;
    }
}
