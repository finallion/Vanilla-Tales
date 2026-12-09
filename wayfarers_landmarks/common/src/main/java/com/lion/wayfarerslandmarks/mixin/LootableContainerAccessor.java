package com.lion.wayfarerslandmarks.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RandomizableContainerBlockEntity.class)
public interface LootableContainerAccessor {
    @Accessor("lootTable")
    @Nullable
    ResourceKey<LootTable> wayfarersLandmarks$getLootTable();
}
