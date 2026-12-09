package com.lion.sherdstories.mixin;

import com.lion.sherdstories.story.PotFinds;
import com.lion.sherdstories.story.StoryDisplay;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.inventory.RecipeInputInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.recipe.CraftingDecoratedPotRecipe;
import net.minecraft.registry.DynamicRegistryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Carries the four ingredient sherds' finds onto the crafted pot and applies its story display.
@Mixin(CraftingDecoratedPotRecipe.class)
public abstract class CraftingDecoratedPotRecipeMixin {

    @Inject(
        method = "craft(Lnet/minecraft/inventory/RecipeInputInventory;Lnet/minecraft/registry/DynamicRegistryManager;)Lnet/minecraft/item/ItemStack;",
        at = @At("RETURN")
    )
    private void sherdstories$applyStory(
            RecipeInputInventory input,
            DynamicRegistryManager registryManager,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        ItemStack pot = cir.getReturnValue();
        NbtList finds = PotFinds.fromIngredients(input.getStack(1), input.getStack(3), input.getStack(5), input.getStack(7));
        NbtCompound blockEntityNbt = BlockItem.getBlockEntityNbt(pot);

        if (blockEntityNbt == null) {
            blockEntityNbt = new NbtCompound();
        }

        PotFinds.write(blockEntityNbt, finds);
        BlockItem.setBlockEntityNbt(pot, BlockEntityType.DECORATED_POT, blockEntityNbt);
        StoryDisplay.apply(pot);
    }
}
