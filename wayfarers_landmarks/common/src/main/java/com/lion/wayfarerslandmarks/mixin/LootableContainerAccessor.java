package com.lion.wayfarerslandmarks.mixin;

import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.DefaultedList;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LootableContainerBlockEntity.class)
public interface LootableContainerAccessor {
    @Accessor("lootTableId")
    @Nullable
    Identifier wayfarersLandmarks$getLootTableId();

    @Invoker("getInvStackList")
    DefaultedList<ItemStack> wayfarersLandmarks$getInvStackList();
}
