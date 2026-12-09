package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.CreatureCatalogue;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public record CatalogueGroup(
        String id,
        boolean rare,
        Item icon,
        String title,
        String description,
        Function<RegistryWrapper.WrapperLookup, List<String>> criteria,
        Function<Entity, Optional<String>> keyOf,
        Function<String, Text> label
) {
    public Identifier advancementId() {
        return Identifier.of(CreatureCatalogue.MOD_ID, (rare ? "rare/" : "") + id);
    }

    public String titleKey() {
        return CreatureCatalogue.MOD_ID + ".advancement." + id + ".title";
    }

    public String descriptionKey() {
        return CreatureCatalogue.MOD_ID + ".advancement." + id + ".description";
    }
}
