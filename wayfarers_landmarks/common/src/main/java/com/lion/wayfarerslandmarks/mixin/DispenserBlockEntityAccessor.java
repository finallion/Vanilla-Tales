package com.lion.wayfarerslandmarks.mixin;

import com.lion.wayfarerslandmarks.access.HeldStacksAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(DispenserBlockEntity.class)
public interface DispenserBlockEntityAccessor extends HeldStacksAccess {
    @Override
    @Invoker("getItems")
    NonNullList<ItemStack> wayfarersLandmarks$getInvStackList();
}
