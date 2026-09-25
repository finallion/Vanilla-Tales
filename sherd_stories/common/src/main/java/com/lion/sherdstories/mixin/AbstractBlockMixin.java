package com.lion.sherdstories.mixin;

import com.lion.sherdstories.config.SherdStoriesConfig;
import com.lion.sherdstories.story.PotChat;
import com.lion.sherdstories.story.PotChatCooldown;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.DecoratedPotBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Answers an empty-hand right click on a decorated pot with its story in chat.
@Mixin(AbstractBlock.class)
public abstract class AbstractBlockMixin {

    @Inject(method = "onUse", at = @At("HEAD"), cancellable = true)
    private void sherdstories$useDecoratedPot(
        BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit,
        CallbackInfoReturnable<ActionResult> cir
    ) {
        if (world.isClient() || !SherdStoriesConfig.get().chatOnUse) return;
        if (hand != Hand.MAIN_HAND || !player.getMainHandStack().isEmpty()) return;
        if (!(state.getBlock() instanceof DecoratedPotBlock) || !(player instanceof ServerPlayerEntity serverPlayer)) return;
        if (!PotChatCooldown.ready(serverPlayer)) return;

        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof DecoratedPotBlockEntity pot && PotChat.sendStory(serverPlayer, pot)) {
            PotChatCooldown.markUsed(serverPlayer);
            cir.setReturnValue(ActionResult.SUCCESS);
        }
    }
}
