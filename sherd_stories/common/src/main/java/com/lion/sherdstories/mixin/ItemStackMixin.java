package com.lion.sherdstories.mixin;

import com.lion.sherdstories.SherdStories;
import com.lion.sherdstories.story.PotFinds;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Grants the complete-story advancement when a player takes a four-of-one-ruin pot from a crafting grid.
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {

    @Inject(method = "onCraftedBy", at = @At("TAIL"))
    private void sherdstories$grantCompleteStory(Player player, int amount, CallbackInfo ci) {
        ItemStack self = (ItemStack) (Object) this;

        if (player.level().isClientSide() || !self.is(Items.DECORATED_POT) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        CompoundTag blockEntityNbt = PotFinds.readBlockEntityNbt(self);
        ListTag finds = PotFinds.read(blockEntityNbt);

        if (!PotFinds.isComplete(finds)) {
            return;
        }

        MinecraftServer server = serverPlayer.level().getServer();

        if (server == null) {
            return;
        }

        AdvancementHolder advancement = server.getAdvancements().get(SherdStories.COMPLETE_STORY_ADVANCEMENT);

        if (advancement != null) {
            serverPlayer.getAdvancements().award(advancement, "crafted");
        }
    }
}
