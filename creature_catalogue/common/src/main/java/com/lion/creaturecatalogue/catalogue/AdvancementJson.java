package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.ImpossibleTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class AdvancementJson {
    public static final Identifier ROOT = Identifier.fromNamespaceAndPath(CreatureCatalogue.MOD_ID, "root");
    public static final Identifier RARE_ROOT = Identifier.fromNamespaceAndPath(CreatureCatalogue.MOD_ID, "rare/root");

    private static final String ROOT_CRITERION = "root";

    private AdvancementJson() {}

    public static Map<Identifier, Advancement> generate(HolderLookup.Provider registries) {
        AdvancementHolder root = root(
                ROOT,
                "root",
                Items.TROPICAL_FISH_BUCKET,
                "Creature Catalogue",
                "Catalogue every animal variant.",
                "minecraft:block/sand"
        );
        AdvancementHolder rareRoot = root(
                RARE_ROOT,
                "rare_root",
                Items.BROWN_MUSHROOM,
                "Rarities",
                "Catalogue the rare animals.",
                "minecraft:block/moss_block"
        );
        Map<Identifier, Advancement> advancements = new LinkedHashMap<>();
        advancements.put(ROOT, root.value());
        advancements.put(RARE_ROOT, rareRoot.value());
        for (CatalogueGroup group : CatalogueGroups.all()) {
            if (!CreatureCatalogueConfig.get().isGroupEnabled(group)) {
                continue;
            }

            advancements.put(group.advancementId(), group(group, group.rare() ? rareRoot : root, registries).value());
        }
        return advancements;
    }

    private static AdvancementHolder root(
            Identifier id,
            String keyId,
            Item icon,
            String title,
            String description,
            String background
    ) {
        String base = CreatureCatalogue.MOD_ID + ".advancement." + keyId;
        return Advancement.Builder.recipeAdvancement()
                .display(
                        icon,
                        Component.translatableWithFallback(base + ".title", title),
                        Component.translatableWithFallback(base + ".description", description),
                        Identifier.parse(background),
                        AdvancementType.TASK,
                        false,
                        false,
                        false
                )
                .addCriterion(ROOT_CRITERION, impossible())
                .build(id);
    }

    private static AdvancementHolder group(
            CatalogueGroup group,
            AdvancementHolder parent,
            HolderLookup.Provider registries
    ) {
        Advancement.Builder builder = Advancement.Builder.recipeAdvancement()
                .parent(parent)
                .display(
                        group.icon(),
                        Component.translatableWithFallback(group.titleKey(), group.title()),
                        Component.translatableWithFallback(group.descriptionKey(), group.description()),
                        null,
                        AdvancementType.TASK,
                        true,
                        true,
                        false
                );
        for (String key : group.criteria().apply(registries)) {
            builder.addCriterion(key, impossible());
        }
        return builder.build(group.advancementId());
    }

    private static Criterion<ImpossibleTrigger.TriggerInstance> impossible() {
        return CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance());
    }

}
