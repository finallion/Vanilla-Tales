package com.lion.sherdstories.mixin;

import com.lion.sherdstories.SherdStories;
import com.lion.sherdstories.story.PotFinds;
import net.minecraft.advancement.Advancement;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Grants the complete-story advancement when a player takes a four-of-one-ruin pot from a crafting grid.
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @Inject(method = "onCraft", at = @At("TAIL"))
    private void sherdstories$grantCompleteStory(World world, PlayerEntity player, int amount, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;

        if (world.isClient() || !self.isOf(Items.DECORATED_POT) || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        NbtCompound blockEntityNbt = BlockItem.getBlockEntityNbt(self);
        NbtList finds = PotFinds.read(blockEntityNbt);

        if (!PotFinds.isComplete(finds)) {
            return;
        }

        MinecraftServer server = serverPlayer.getServer();

        if (server == null) {
            return;
        }

        Advancement advancement = server.getAdvancementLoader().get(SherdStories.COMPLETE_STORY_ADVANCEMENT);

        if (advancement != null) {
            serverPlayer.getAdvancementTracker().grantCriterion(advancement, "crafted");
        }
    }
}
