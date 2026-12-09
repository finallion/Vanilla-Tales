package com.lion.sherdstories.mixin;

import com.lion.sherdstories.story.PotFinds;
import com.lion.sherdstories.story.StoryDisplay;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.recipe.CraftingDecoratedPotRecipe;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Carries the four ingredient sherds' finds onto the crafted pot and applies its story display.
@Mixin(CraftingDecoratedPotRecipe.class)
public abstract class CraftingDecoratedPotRecipeMixin {

    @Inject(
        method = "craft(Lnet/minecraft/recipe/input/CraftingRecipeInput;Lnet/minecraft/registry/RegistryWrapper$WrapperLookup;)Lnet/minecraft/item/ItemStack;",
        at = @At("RETURN")
    )
    private void sherdstories$applyStory(
            CraftingRecipeInput input,
            RegistryWrapper.WrapperLookup wrapperLookup,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        ItemStack pot = cir.getReturnValue();
        NbtList finds = PotFinds.fromIngredients(
                input.getStackInSlot(1),
                input.getStackInSlot(3),
                input.getStackInSlot(5),
                input.getStackInSlot(7)
        );
        NbtCompound blockEntityNbt = PotFinds.readBlockEntityNbt(pot);

        if (blockEntityNbt == null) {
            blockEntityNbt = new NbtCompound();
        }

        PotFinds.write(blockEntityNbt, finds);
        PotFinds.writeBlockEntityNbt(pot, blockEntityNbt);
        StoryDisplay.apply(pot);
    }
}
