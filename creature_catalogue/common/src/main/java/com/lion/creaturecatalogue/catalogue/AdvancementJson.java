package com.lion.creaturecatalogue.catalogue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.lion.creaturecatalogue.CreatureCatalogue;
import com.lion.creaturecatalogue.config.CreatureCatalogueConfig;
import net.minecraft.advancement.Advancement;
import net.minecraft.advancement.AdvancementFrame;
import net.minecraft.advancement.criterion.ImpossibleCriterion;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AdvancementJson {
    public static final Identifier ROOT = new Identifier(CreatureCatalogue.MOD_ID, "root");
    public static final Identifier RARE_ROOT = new Identifier(CreatureCatalogue.MOD_ID, "rare/root");

    private static final String ROOT_CRITERION = "root";

    private AdvancementJson() {}

    public static Map<Identifier, JsonElement> generate() {
        Map<Identifier, JsonElement> advancements = new LinkedHashMap<>();
        advancements.put(
                ROOT,
                root(
                        "root",
                        Items.TROPICAL_FISH_BUCKET,
                        "Creature Catalogue",
                        "Catalogue every animal variant.",
                        "minecraft:textures/block/sand.png"
                )
        );
        advancements.put(
                RARE_ROOT,
                root(
                        "rare_root",
                        Items.BROWN_MUSHROOM,
                        "Rarities",
                        "Catalogue the rare animals.",
                        "minecraft:textures/block/moss_block.png"
                )
        );
        for (CatalogueGroup group : CatalogueGroups.all()) {
            if (!CreatureCatalogueConfig.get().isGroupEnabled(group)) {
                continue;
            }

            advancements.put(group.advancementId(), group(group));
        }
        return advancements;
    }

    private static JsonElement root(String keyId, Item icon, String title, String description, String background) {
        String base = CreatureCatalogue.MOD_ID + ".advancement." + keyId;
        return withoutNulls(Advancement.Builder.createUntelemetered()
                .display(
                        new ItemStack(icon),
                        Text.translatableWithFallback(base + ".title", title),
                        Text.translatableWithFallback(base + ".description", description),
                        new Identifier(background),
                        AdvancementFrame.TASK,
                        false,
                        false,
                        false
                )
                .criterion(ROOT_CRITERION, new ImpossibleCriterion.Conditions())
                .toJson());
    }

    private static JsonElement group(CatalogueGroup group) {
        Advancement.Builder builder = Advancement.Builder.createUntelemetered()
                .parent(group.rare() ? RARE_ROOT : ROOT)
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
        for (String key : group.criteria().get()) {
            builder.criterion(key, new ImpossibleCriterion.Conditions());
        }
        return withoutNulls(builder.toJson());
    }

    /// The advancement loader fails on a JSON null member.
    private static JsonObject withoutNulls(JsonObject json) {
        json.entrySet().removeIf(entry -> entry.getValue().isJsonNull());
        return json;
    }
}
