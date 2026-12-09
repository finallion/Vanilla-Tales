package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.CreatureCatalogue;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

public record CatalogueGroup(
        String id,
        boolean rare,
        Item icon,
        String title,
        String description,
        Function<HolderLookup.Provider, List<String>> criteria,
        Function<Entity, Optional<String>> keyOf,
        Function<String, Component> label
) {
    public Identifier advancementId() {
        return Identifier.fromNamespaceAndPath(CreatureCatalogue.MOD_ID, (rare ? "rare/" : "") + id);
    }

    public String titleKey() {
        return CreatureCatalogue.MOD_ID + ".advancement." + id + ".title";
    }

    public String descriptionKey() {
        return CreatureCatalogue.MOD_ID + ".advancement." + id + ".description";
    }
}
