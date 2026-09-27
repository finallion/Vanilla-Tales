package com.lion.wayfarerslandmarks.mixin;

import com.lion.wayfarerslandmarks.access.HeldStacksAccess;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DispenserBlockEntity.class)
public interface DispenserBlockEntityAccessor extends HeldStacksAccess {
    @Override
    @Invoker("getHeldStacks")
    DefaultedList<ItemStack> wayfarersLandmarks$getInvStackList();
}
