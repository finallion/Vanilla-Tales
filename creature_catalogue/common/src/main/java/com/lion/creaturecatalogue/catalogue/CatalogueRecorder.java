package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.advancement.criterion.CriterionProgress;
import net.minecraft.entity.Bucketable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.Optional;
import java.util.Set;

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

    public static void onUseEntity(PlayerEntity player, World world, Hand hand, Entity entity) {
        if (world.isClient() || hand != Hand.MAIN_HAND || player.isSpectator()) {
            return;
        }

        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        if (!CreatureCatalogueConfig.get().enabled) {
            return;
        }

        if (!isCatalogingTool(serverPlayer, serverPlayer.getStackInHand(hand), entity)) {
            return;
        }

        MutableText announcement = null;

        for (CatalogueGroup group : CatalogueGroups.all()) {
            if (!CreatureCatalogueConfig.get().isGroupEnabled(group)) {
                continue;
            }

            Optional<String> key = group.keyOf().apply(entity);

            if (key.isEmpty()) {
                continue;
            }

            Text line = record(serverPlayer, group, key.get());

            if (line == null) {
                continue;
            }

            if (announcement == null) {
                announcement = Text.empty().append(line);
            } else {
                announcement.append(ANNOUNCEMENT_SEPARATOR).append(line);
            }
        }

        if (announcement != null) {
            serverPlayer.sendMessage(announcement, true);
        }
    }

    private static boolean isCatalogingTool(ServerPlayerEntity player, ItemStack stack, Entity entity) {
        if (stack.isOf(Items.LEAD) && entity instanceof MobEntity mob && mob.canBeLeashed() && !mob.isLeashed()) {
            return true;
        }

        if (stack.isOf(Items.WATER_BUCKET) && entity instanceof Bucketable) {
            return true;
        }

        if (entity instanceof TameableEntity tameable && !tameable.isTamed() && isTamingItem(tameable, stack)) {
            return true;
        }

        if (entity instanceof AnimalEntity animal && animal.isBreedingItem(stack)) {
            return true;
        }

        return entity instanceof VillagerEntity && stack.isOf(Items.EMERALD);
    }

    private static boolean isTamingItem(TameableEntity tameable, ItemStack stack) {
        if (tameable instanceof WolfEntity) {
            return stack.isOf(Items.BONE);
        }

        if (tameable instanceof ParrotEntity) {
            return PARROT_TAMING_ITEMS.contains(stack.getItem());
        }

        return tameable instanceof CatEntity && tameable.isBreedingItem(stack);
    }

    private static Text record(ServerPlayerEntity player, CatalogueGroup group, String criterion) {
        AdvancementEntry advancement = player.getEntityWorld().getServer().getAdvancementLoader().get(group.advancementId());

        if (advancement == null || !advancement.value().criteria().containsKey(criterion)) {
            return null;
        }

        AdvancementProgress progress = player.getAdvancementTracker().getProgress(advancement);
        CriterionProgress criterionProgress = progress.getCriterionProgress(criterion);

        if (criterionProgress == null || criterionProgress.isObtained()) {
            return null;
        }

        grantRoot(player, group.rare() ? AdvancementJson.RARE_ROOT : AdvancementJson.ROOT);
        player.getAdvancementTracker().grantCriterion(advancement, criterion);

        if (!CreatureCatalogueConfig.get().actionBar) {
            return null;
        }

        return announcement(group, criterion, progress, advancement.value().criteria().size());
    }

    private static Text announcement(
            CatalogueGroup group,
            String criterion,
            AdvancementProgress progress,
            int total
    ) {
        int obtained = 0;
        for (String ignored : progress.getObtainedCriteria()) {
            obtained++;
        }
        Text groupTitle = group.rare()
                ? Text.translatableWithFallback("creature_catalogue.advancement.rare_root.title", "Rarities")
                : Text.translatableWithFallback(group.titleKey(), group.title());
        Text label = group.rare()
                ? Text.translatableWithFallback(group.titleKey(), group.title())
                : group.label().apply(criterion);
        return Text.translatableWithFallback(
                "creature_catalogue.catalogued",
                "%s: %s (%s)",
                groupTitle,
                label,
                obtained + "/" + total
        );
    }

    /// Vanilla shows a tab only when one of its advancements is done.
    private static void grantRoot(ServerPlayerEntity player, Identifier rootId) {
        AdvancementEntry root = player.getEntityWorld().getServer().getAdvancementLoader().get(rootId);

        if (root == null || player.getAdvancementTracker().getProgress(root).isDone()) {
            return;
        }

        for (String criterion : root.value().criteria().keySet()) {
            player.getAdvancementTracker().grantCriterion(root, criterion);
        }
    }
}
