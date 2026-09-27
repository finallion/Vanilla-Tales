package com.lion.occupiedvillages.mixin;

import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LockableContainerBlockEntity.class)
public interface LockableContainerBlockEntityAccessor {
    @Accessor("customName")
    void occupiedVillages$setCustomName(@Nullable Text customName);
}
