package com.lion.sherdstories.mixin;

import com.lion.sherdstories.story.PotFinds;
import com.lion.sherdstories.story.StoryDisplay;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.DecoratedPotRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Carries the four ingredient sherds' finds onto the crafted pot and applies its story display.
@Mixin(DecoratedPotRecipe.class)
public abstract class CraftingDecoratedPotRecipeMixin {

    @Inject(
        method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;)Lnet/minecraft/world/item/ItemStack;",
        at = @At("RETURN")
    )
    private void sherdstories$applyStory(CraftingInput input, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack pot = cir.getReturnValue();
        ListTag finds = PotFinds.fromIngredients(
                input.getItem(1),
                input.getItem(3),
                input.getItem(5),
                input.getItem(7)
        );
        CompoundTag blockEntityNbt = PotFinds.readBlockEntityNbt(pot);

        if (blockEntityNbt == null) {
            blockEntityNbt = new CompoundTag();
        }

        PotFinds.write(blockEntityNbt, finds);
        PotFinds.writeBlockEntityNbt(pot, blockEntityNbt);
        StoryDisplay.apply(pot);
    }
}
