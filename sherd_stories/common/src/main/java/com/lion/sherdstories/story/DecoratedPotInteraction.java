package com.lion.sherdstories.story;

import com.lion.sherdstories.config.SherdStoriesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.phys.BlockHitResult;

public final class DecoratedPotInteraction {

    private DecoratedPotInteraction() {}

    public static InteractionResult onUse(Player player, Level world, InteractionHand hand, BlockHitResult hitResult) {
        if (world.isClientSide() || !SherdStoriesConfig.get().chatOnUse) {
            return InteractionResult.PASS;
        }

        if (player.isSpectator() || hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().isEmpty()
                || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        BlockPos pos = hitResult.getBlockPos();

        if (!(world.getBlockState(pos).getBlock() instanceof DecoratedPotBlock) || !PotChatCooldown.ready(serverPlayer)) {
            return InteractionResult.PASS;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (blockEntity instanceof DecoratedPotBlockEntity pot && PotChat.sendStory(serverPlayer, pot)) {
            PotChatCooldown.markUsed(serverPlayer);
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }
}
