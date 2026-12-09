package com.lion.villagerpockets;

import com.lion.villagerpockets.config.VillagerPocketsConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;

public final class PocketsInteraction {
    private PocketsInteraction() {}

    public static InteractionResult onUse(Player player, Level world, InteractionHand hand, Entity entity) {
        if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }

        if (player.isSpectator() || usesItemOnEntity(player.getItemInHand(hand))) {
            return InteractionResult.PASS;
        }

        if (!(entity instanceof AbstractVillager merchant) || !merchant.isAlive() || merchant.isSleeping()) {
            return InteractionResult.PASS;
        }

        VillagerPocketsConfig config = VillagerPocketsConfig.get();

        if (!config.enabled) {
            return InteractionResult.PASS;
        }

        if (!(merchant instanceof Villager) && !config.includeWanderingTrader) {
            return InteractionResult.PASS;
        }

        Component title = Component.translatableWithFallback("villager_pockets.title", "%s's pockets", merchant.getDisplayName());
        player.openMenu(new SimpleMenuProvider(
                (syncId, inventory, ignored) -> new PocketsScreenHandler(syncId, inventory, merchant),
                title
        ));
        return InteractionResult.SUCCESS;
    }

    private static boolean usesItemOnEntity(ItemStack stack) {
        return stack.is(Items.NAME_TAG) || stack.getItem() instanceof SpawnEggItem;
    }
}
