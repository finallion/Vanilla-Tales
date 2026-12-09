package com.lion.creaturecatalogue.util;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

public final class Names {
    private static final String NAMESPACE_SEPARATOR = "__";
    private static final String NONE_WORD = "none";

    private Names() {}

    public static String registryKey(Identifier id) {
        return id.getNamespace().equals("minecraft") ? id.getPath() : id.getNamespace() + NAMESPACE_SEPARATOR + id.getPath();
    }

    public static String registryKey(Holder<?> entry) {
        return entry.unwrapKey().map(key -> registryKey(key.identifier())).orElse(null);
    }

    public static <T> List<String> registryKeys(HolderLookup.Provider lookup, ResourceKey<Registry<T>> key) {
        return lookup.lookupOrThrow(key).listElementIds()
                .map(ResourceKey::identifier)
                .sorted()
                .map(Names::registryKey)
                .toList();
    }

    public static Component humanize(String key) {
        String path = key.contains(NAMESPACE_SEPARATOR) ? key.substring(key.indexOf(NAMESPACE_SEPARATOR) + 2) : key;
        return Component.literal(Arrays.stream(path.split("_"))
                .filter(word -> !word.isEmpty() && !(word.equals(NONE_WORD) && path.length() > NONE_WORD.length()))
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" ")));
    }
}
