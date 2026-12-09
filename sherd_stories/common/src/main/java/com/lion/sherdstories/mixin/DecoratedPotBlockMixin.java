package com.lion.sherdstories.mixin;

import com.lion.sherdstories.access.SherdFindsAccess;
import com.lion.sherdstories.story.PotFinds;
import com.lion.sherdstories.story.SherdFind;
import com.lion.sherdstories.story.StoryDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/// Carries a broken pot's finds onto its drops: the whole pot when picked up, the four sherds when shattered.
@Mixin(DecoratedPotBlock.class)
public abstract class DecoratedPotBlockMixin {

    @Inject(method = "getDrops", at = @At("RETURN"))
    private void sherdstories$carryFinds(
            BlockState state,
            LootParams.Builder builder,
            CallbackInfoReturnable<List<ItemStack>> cir
    ) {
        BlockEntity blockEntity = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);

        if (!(blockEntity instanceof DecoratedPotBlockEntity pot)) {
            return;
        }

        ListTag finds = ((SherdFindsAccess) pot).sherdstories$getFinds();

        List<ItemStack> drops = cir.getReturnValue();

        if (drops.size() == 4 && !PotFinds.isAllEmpty(finds)) {
            sherdstories$tagShatteredSherds(drops, finds);
        } else if (drops.size() == 1 && drops.get(0).is(Items.DECORATED_POT)) {
            sherdstories$tagWholePot(drops.get(0), finds);
        }
    }

    @Unique
    private static void sherdstories$tagShatteredSherds(List<ItemStack> drops, ListTag finds) {
        for (int i = 0; i < 4; i++) {
            CompoundTag find = finds.getCompoundOrEmpty(i);

            if (SherdFind.isValid(find)) {
                SherdFind.apply(drops.get(i), find);
            }
        }
    }

    @Unique
    private static void sherdstories$tagWholePot(ItemStack pot, ListTag finds) {
        CompoundTag blockEntityNbt = PotFinds.readBlockEntityNbt(pot);

        if (blockEntityNbt == null) {
            blockEntityNbt = new CompoundTag();
        }

        PotFinds.write(blockEntityNbt, finds);
        PotFinds.writeBlockEntityNbt(pot, blockEntityNbt);
        StoryDisplay.apply(pot);
    }
}
