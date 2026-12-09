package com.lion.sherdstories.story;

import com.lion.sherdstories.config.SherdStoriesConfig;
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

public final class DecoratedPotInteraction {

    private DecoratedPotInteraction() {}

    public static ActionResult onUse(PlayerEntity player, World world, Hand hand, BlockHitResult hitResult) {
        if (world.isClient() || !SherdStoriesConfig.get().chatOnUse) {
            return ActionResult.PASS;
        }

        if (player.isSpectator() || hand != Hand.MAIN_HAND || !player.getMainHandStack().isEmpty()
                || player.shouldCancelInteraction()) {
            return ActionResult.PASS;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.PASS;
        }

        BlockPos pos = hitResult.getBlockPos();

        if (!(world.getBlockState(pos).getBlock() instanceof DecoratedPotBlock) || !PotChatCooldown.ready(serverPlayer)) {
            return ActionResult.PASS;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (blockEntity instanceof DecoratedPotBlockEntity pot && PotChat.sendStory(serverPlayer, pot)) {
            PotChatCooldown.markUsed(serverPlayer);
            return ActionResult.SUCCESS;
        }

        return ActionResult.PASS;
    }
}
