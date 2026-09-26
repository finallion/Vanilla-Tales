package com.lion.occupiedvillages.mixin;

import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LootableContainerBlockEntity.class)
public interface LootableContainerAccessor {
    @Accessor("lootTableId")
    @Nullable
    Identifier occupiedVillages$getLootTableId();
}
