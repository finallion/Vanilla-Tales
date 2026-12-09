package com.lion.villagerpockets;

import com.lion.villagerpockets.config.VillagerPocketsConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

public final class PocketsInteraction {
    private PocketsInteraction() {}

    public static ActionResult onUse(PlayerEntity player, World world, Hand hand, Entity entity) {
        if (world.isClient() || hand != Hand.MAIN_HAND || !player.shouldCancelInteraction()) {
            return ActionResult.PASS;
        }

        if (player.isSpectator() || usesItemOnEntity(player.getStackInHand(hand))) {
            return ActionResult.PASS;
        }

        if (!(entity instanceof MerchantEntity merchant) || !merchant.isAlive() || merchant.isSleeping()) {
            return ActionResult.PASS;
        }

        VillagerPocketsConfig config = VillagerPocketsConfig.get();

        if (!config.enabled) {
            return ActionResult.PASS;
        }

        if (!(merchant instanceof VillagerEntity) && !config.includeWanderingTrader) {
            return ActionResult.PASS;
        }

        Text title = Text.translatableWithFallback("villager_pockets.title", "%s's pockets", merchant.getDisplayName());
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                (syncId, inventory, ignored) -> new PocketsScreenHandler(syncId, inventory, merchant),
                title
        ));
        return ActionResult.SUCCESS;
    }

    private static boolean usesItemOnEntity(ItemStack stack) {
        return stack.isOf(Items.NAME_TAG) || stack.getItem() instanceof SpawnEggItem;
    }
}
