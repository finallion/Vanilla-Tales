package com.lion.sherdstories.mixin;

import com.lion.sherdstories.access.SherdFindsAccess;
import com.lion.sherdstories.story.PotFinds;
import com.lion.sherdstories.story.SherdFind;
import com.lion.sherdstories.story.StoryDisplay;
import net.minecraft.block.BlockState;
import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.item.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/// Carries a broken pot's finds onto its drops: the whole pot when picked up, the four sherds when shattered.
@Mixin(DecoratedPotBlock.class)
public abstract class DecoratedPotBlockMixin {

    @Inject(method = "getDroppedStacks", at = @At("RETURN"))
    private void sherdstories$carryFinds(
            BlockState state,
            LootContextParameterSet.Builder builder,
            CallbackInfoReturnable<List<ItemStack>> cir
    ) {
        BlockEntity blockEntity = builder.getOptional(LootContextParameters.BLOCK_ENTITY);

        if (!(blockEntity instanceof DecoratedPotBlockEntity pot)) {
            return;
        }

        NbtList finds = ((SherdFindsAccess) pot).sherdstories$getFinds();

        List<ItemStack> drops = cir.getReturnValue();

        if (drops.size() == 4 && !PotFinds.isAllEmpty(finds)) {
            sherdstories$tagShatteredSherds(drops, finds);
        } else if (drops.size() == 1 && drops.get(0).isOf(Items.DECORATED_POT)) {
            sherdstories$tagWholePot(drops.get(0), finds);
        }
    }

    @Unique
    private static void sherdstories$tagShatteredSherds(List<ItemStack> drops, NbtList finds) {
        for (int i = 0; i < 4; i++) {
            NbtCompound find = finds.getCompound(i);

            if (SherdFind.isValid(find)) {
                SherdFind.apply(drops.get(i), find);
            }
        }
    }

    @Unique
    private static void sherdstories$tagWholePot(ItemStack pot, NbtList finds) {
        NbtCompound blockEntityNbt = PotFinds.readBlockEntityNbt(pot);

        if (blockEntityNbt == null) {
            blockEntityNbt = new NbtCompound();
        }

        PotFinds.write(blockEntityNbt, finds);
        PotFinds.writeBlockEntityNbt(pot, blockEntityNbt);
        StoryDisplay.apply(pot);
    }
}
