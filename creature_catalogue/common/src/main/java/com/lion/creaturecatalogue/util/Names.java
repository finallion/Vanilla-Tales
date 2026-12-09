package com.lion.creaturecatalogue.util;

import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public final class Names {
    private static final String NAMESPACE_SEPARATOR = "__";
    private static final String NONE_WORD = "none";

    private Names() {}

    public static String registryKey(Identifier id) {
        return id.getNamespace().equals("minecraft") ? id.getPath() : id.getNamespace() + NAMESPACE_SEPARATOR + id.getPath();
    }

    public static String registryKey(RegistryEntry<?> entry) {
        return entry.getKey().map(key -> registryKey(key.getValue())).orElse(null);
    }

    public static <T> List<String> registryKeys(RegistryWrapper.WrapperLookup lookup, RegistryKey<Registry<T>> key) {
        return lookup.getOrThrow(key).streamKeys()
                .map(RegistryKey::getValue)
                .sorted()
                .map(Names::registryKey)
                .toList();
    }

    public static Text humanize(String key) {
        String path = key.contains(NAMESPACE_SEPARATOR) ? key.substring(key.indexOf(NAMESPACE_SEPARATOR) + 2) : key;
        return Text.literal(Arrays.stream(path.split("_"))
                .filter(word -> !word.isEmpty() && !(word.equals(NONE_WORD) && path.length() > NONE_WORD.length()))
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" ")));
    }
}
