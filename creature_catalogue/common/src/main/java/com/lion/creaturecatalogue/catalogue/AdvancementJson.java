package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import net.minecraft.advancement.Advancement;
import net.minecraft.advancement.AdvancementCriterion;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementFrame;
import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.advancement.criterion.ImpossibleCriterion;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AdvancementJson {
    public static final Identifier ROOT = Identifier.of(CreatureCatalogue.MOD_ID, "root");
    public static final Identifier RARE_ROOT = Identifier.of(CreatureCatalogue.MOD_ID, "rare/root");

    private static final String ROOT_CRITERION = "root";

    private AdvancementJson() {}

    public static Map<Identifier, Advancement> generate(RegistryWrapper.WrapperLookup registries) {
        AdvancementEntry root = root(
                ROOT,
                "root",
                Items.TROPICAL_FISH_BUCKET,
                "Creature Catalogue",
                "Catalogue every animal variant.",
                "minecraft:block/sand"
        );
        AdvancementEntry rareRoot = root(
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

    private static AdvancementEntry root(
            Identifier id,
            String keyId,
            Item icon,
            String title,
            String description,
            String background
    ) {
        String base = CreatureCatalogue.MOD_ID + ".advancement." + keyId;
        return Advancement.Builder.createUntelemetered()
                .display(
                        new ItemStack(icon),
                        Text.translatableWithFallback(base + ".title", title),
                        Text.translatableWithFallback(base + ".description", description),
                        Identifier.of(background),
                        AdvancementFrame.TASK,
                        false,
                        false,
                        false
                )
                .criterion(ROOT_CRITERION, impossible())
                .build(id);
    }

    private static AdvancementEntry group(
            CatalogueGroup group,
            AdvancementEntry parent,
            RegistryWrapper.WrapperLookup registries
    ) {
        Advancement.Builder builder = Advancement.Builder.createUntelemetered()
                .parent(parent)
                .display(
                        new ItemStack(group.icon()),
                        Text.translatableWithFallback(group.titleKey(), group.title()),
                        Text.translatableWithFallback(group.descriptionKey(), group.description()),
                        null,
                        AdvancementFrame.TASK,
                        true,
                        true,
                        false
                );
        for (String key : group.criteria().apply(registries)) {
            builder.criterion(key, impossible());
        }
        return builder.build(group.advancementId());
    }

    private static AdvancementCriterion<ImpossibleCriterion.Conditions> impossible() {
        return Criteria.IMPOSSIBLE.create(new ImpossibleCriterion.Conditions());
    }

}
