package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import java.util.Optional;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class CatalogueRecorder {
    private static final Set<Item> PARROT_TAMING_ITEMS = Set.of(
            Items.WHEAT_SEEDS,
            Items.MELON_SEEDS,
            Items.PUMPKIN_SEEDS,
            Items.BEETROOT_SEEDS,
            Items.TORCHFLOWER_SEEDS,
            Items.PITCHER_POD
    );

    private static final String ANNOUNCEMENT_SEPARATOR = " | ";

    private CatalogueRecorder() {}

    public static void onUseEntity(Player player, Level world, InteractionHand hand, Entity entity) {
        if (world.isClientSide() || hand != InteractionHand.MAIN_HAND || player.isSpectator()) {
            return;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        if (!CreatureCatalogueConfig.get().enabled) {
            return;
        }

        if (!isCatalogingTool(serverPlayer, serverPlayer.getItemInHand(hand), entity)) {
            return;
        }

        MutableComponent announcement = null;

        for (CatalogueGroup group : CatalogueGroups.all()) {
            if (!CreatureCatalogueConfig.get().isGroupEnabled(group)) {
                continue;
            }

            Optional<String> key = group.keyOf().apply(entity);

            if (key.isEmpty()) {
                continue;
            }

            Component line = record(serverPlayer, group, key.get());

            if (line == null) {
                continue;
            }

            if (announcement == null) {
                announcement = Component.empty().append(line);
            } else {
                announcement.append(ANNOUNCEMENT_SEPARATOR).append(line);
            }
        }

        if (announcement != null) {
            serverPlayer.sendOverlayMessage(announcement);
        }
    }

    private static boolean isCatalogingTool(ServerPlayer player, ItemStack stack, Entity entity) {
        if (stack.is(Items.LEAD) && entity instanceof Mob mob && mob.canBeLeashed() && !mob.isLeashed()) {
            return true;
        }

        if (stack.is(Items.WATER_BUCKET) && entity instanceof Bucketable) {
            return true;
        }

        if (entity instanceof TamableAnimal tameable && !tameable.isTame() && isTamingItem(tameable, stack)) {
            return true;
        }

        if (entity instanceof Animal animal && animal.isFood(stack)) {
            return true;
        }

        return entity instanceof Villager && stack.is(Items.EMERALD);
    }

    private static boolean isTamingItem(TamableAnimal tameable, ItemStack stack) {
        if (tameable instanceof Wolf) {
            return stack.is(Items.BONE);
        }

        if (tameable instanceof Parrot) {
            return PARROT_TAMING_ITEMS.contains(stack.getItem());
        }

        return tameable instanceof Cat && tameable.isFood(stack);
    }

    private static Component record(ServerPlayer player, CatalogueGroup group, String criterion) {
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(group.advancementId());

        if (advancement == null || !advancement.value().criteria().containsKey(criterion)) {
            return null;
        }

        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(advancement);
        CriterionProgress criterionProgress = progress.getCriterion(criterion);

        if (criterionProgress == null || criterionProgress.isDone()) {
            return null;
        }

        grantRoot(player, group.rare() ? AdvancementJson.RARE_ROOT : AdvancementJson.ROOT);
        player.getAdvancements().award(advancement, criterion);

        if (!CreatureCatalogueConfig.get().actionBar) {
            return null;
        }

        return announcement(group, criterion, progress, advancement.value().criteria().size());
    }

    private static Component announcement(
            CatalogueGroup group,
            String criterion,
            AdvancementProgress progress,
            int total
    ) {
        int obtained = 0;
        for (String ignored : progress.getCompletedCriteria()) {
            obtained++;
        }
        Component groupTitle = group.rare()
                ? Component.translatableWithFallback("creature_catalogue.advancement.rare_root.title", "Rarities")
                : Component.translatableWithFallback(group.titleKey(), group.title());
        Component label = group.rare()
                ? Component.translatableWithFallback(group.titleKey(), group.title())
                : group.label().apply(criterion);
        return Component.translatableWithFallback(
                "creature_catalogue.catalogued",
                "%s: %s (%s)",
                groupTitle,
                label,
                obtained + "/" + total
        );
    }

    /// Vanilla shows a tab only when one of its advancements is done.
    private static void grantRoot(ServerPlayer player, Identifier rootId) {
        AdvancementHolder root = player.level().getServer().getAdvancements().get(rootId);

        if (root == null || player.getAdvancements().getOrStartProgress(root).isDone()) {
            return;
        }

        for (String criterion : root.value().criteria().keySet()) {
            player.getAdvancements().award(root, criterion);
        }
    }
}
