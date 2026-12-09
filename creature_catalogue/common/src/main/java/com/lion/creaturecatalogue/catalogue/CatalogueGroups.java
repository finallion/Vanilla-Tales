package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.util.Names;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.Markings;
import net.minecraft.world.entity.animal.equine.Variant;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.nautilus.ZombieNautilus;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class CatalogueGroups {
    public static final String RARE_CRITERION = "caught";

    private static final List<TropicalFish.Variant> NAMED_FISH = TropicalFish.COMMON_VARIANTS;
    private static final String ENGLISH_LANG_PATH = "/assets/creature_catalogue/lang/en_us.json";
    private static final Map<String, String> ENGLISH = loadEnglish();

    private static final List<CatalogueGroup> ALL = List.of(
            group(
                    "cats",
                    Items.STRING,
                    "All Cats",
                    "Feed raw cod or salmon, or leash, every cat variant.",
                    lookup -> Names.registryKeys(lookup, Registries.CAT_VARIANT),
                    Cat.class,
                    cat -> Names.registryKey(cat.getVariant())
            ),
            group(
                    "frogs",
                    Items.LILY_PAD,
                    "All Frogs",
                    "Feed slimeballs or leash every frog variant.",
                    lookup -> Names.registryKeys(lookup, Registries.FROG_VARIANT),
                    Frog.class,
                    frog -> Names.registryKey(frog.getVariant())
            ),
            group(
                    "parrots",
                    Items.FEATHER,
                    "All Parrots",
                    "Tame with seeds or leash every parrot colour.",
                    lookup -> names(Parrot.Variant.values()),
                    Parrot.class,
                    parrot -> parrot.getVariant().getSerializedName()
            ),
            group(
                    "rabbits",
                    Items.RABBIT_FOOT,
                    "All Rabbits",
                    "Feed carrots or dandelions, or leash, every rabbit coat.",
                    lookup -> rabbitCoats(),
                    Rabbit.class,
                    rabbit -> rabbit.getVariant() == Rabbit.Variant.EVIL ? null : rabbit.getVariant().getSerializedName()
            ),
            group(
                    "horses",
                    Items.SADDLE,
                    "All Horses",
                    "Feed wheat or apples, or leash, every horse colour and marking.",
                    lookup -> horseCoats(),
                    Horse.class,
                    horse -> horseKey(horse.getVariant(), horse.getMarkings()),
                    CatalogueGroups::horseLabel
            ),
            group(
                    "llamas",
                    Items.CARPET.white(),
                    "All Llamas",
                    "Feed wheat or hay bales, or leash, every llama colour.",
                    lookup -> names(Llama.Variant.values()),
                    Llama.class,
                    llama -> llama.getVariant().getSerializedName()
            ),
            group(
                    "axolotls",
                    Items.AXOLOTL_BUCKET,
                    "All Axolotls",
                    "Catch in a water bucket or leash every axolotl colour.",
                    lookup -> names(Axolotl.Variant.values()),
                    Axolotl.class,
                    axolotl -> axolotl.getVariant().getSerializedName()
            ),
            named(
                    "tropical_fish_named",
                    Items.TROPICAL_FISH_BUCKET,
                    "Named Tropical Fish",
                    "Catch every tropical fish with a vanilla name in a water bucket."
            ),
            group(
                    "tropical_fish_shapes",
                    Items.TROPICAL_FISH,
                    "Tropical Fish Shapes",
                    "Catch every tropical fish shape in a water bucket.",
                    lookup -> names(TropicalFish.Pattern.values()),
                    TropicalFish.class,
                    fish -> fish.getPattern().getSerializedName(),
                    key -> Component.translatable("entity.minecraft.tropical_fish.type." + key)
            ),
            group(
                    "sheep",
                    Items.WOOL.white(),
                    "All Sheep",
                    "Feed wheat or leash a sheep of every colour.",
                    lookup -> Arrays.stream(DyeColor.values()).map(DyeColor::getName)
                            .toList(),
                    Sheep.class,
                    sheep -> sheep.getColor().getName(),
                    key -> Component.translatable("color.minecraft." + key)
            ),
            group(
                    "pandas",
                    Items.BAMBOO,
                    "All Pandas",
                    "Feed bamboo to a panda of every gene.",
                    lookup -> names(Panda.Gene.values()),
                    Panda.class,
                    panda -> panda.getVariant().getSerializedName()
            ),
            group(
                    "foxes",
                    Items.SWEET_BERRIES,
                    "All Foxes",
                    "Feed berries or leash a red fox and a snow fox.",
                    lookup -> names(Fox.Variant.values()),
                    Fox.class,
                    fox -> fox.getVariant().getSerializedName()
            ),
            group(
                    "mooshrooms",
                    Items.RED_MUSHROOM,
                    "All Mooshrooms",
                    "Feed wheat or leash a red and a brown mooshroom.",
                    lookup -> names(MushroomCow.Variant.values()),
                    MushroomCow.class,
                    mooshroom -> mooshroom.getVariant().getSerializedName()
            ),
            group(
                    "villagers",
                    Items.EMERALD,
                    "All Villagers",
                    "Use an emerald on a villager of every biome type.",
                    lookup -> Names.registryKeys(lookup, Registries.VILLAGER_TYPE),
                    Villager.class,
                    villager -> Names.registryKey(villager.getVillagerData().type())
            ),
            group(
                    "goats",
                    Items.GOAT_HORN,
                    "All Goats",
                    "Feed wheat or leash a normal and a screaming goat.",
                    lookup -> List.of("normal", "screaming"),
                    Goat.class,
                    goat -> goat.isScreamingGoat() ? "screaming" : "normal"
            ),
            group(
                    "wolves",
                    Items.BONE,
                    "All Wolves",
                    "Tame with bones or leash every wolf variant.",
                    lookup -> Names.registryKeys(lookup, Registries.WOLF_VARIANT),
                    Wolf.class,
                    wolf -> Names.registryKey(wolf.get(DataComponents.WOLF_VARIANT))
            ),
            farmAnimals(),
            group(
                    "zombie_nautilus",
                    Items.NAUTILUS_SHELL,
                    "All Zombie Nautiluses",
                    "Feed fish or leash every zombie nautilus variant.",
                    lookup -> Names.registryKeys(lookup, Registries.ZOMBIE_NAUTILUS_VARIANT),
                    ZombieNautilus.class,
                    nautilus -> Names.registryKey(nautilus.getVariant())
            ),

            rare(
                    "brown_mooshroom",
                    Items.BROWN_MUSHROOM,
                    "Brown Mooshroom",
                    "Feed wheat or leash a brown mooshroom.",
                    MushroomCow.class,
                    mooshroom -> mooshroom.getVariant() == MushroomCow.Variant.BROWN
            ),
            rare(
                    "pink_sheep",
                    Items.WOOL.pink(),
                    "Pink Sheep",
                    "Feed wheat or leash a pink sheep.",
                    Sheep.class,
                    sheep -> sheep.getColor() == DyeColor.PINK && !sheep.hasCustomName()
            ),
            rare(
                    "blue_axolotl",
                    Items.AXOLOTL_BUCKET,
                    "Blue Axolotl",
                    "Catch in a water bucket or leash a blue axolotl.",
                    Axolotl.class,
                    axolotl -> axolotl.getVariant() == Axolotl.Variant.BLUE
            ),
            rare(
                    "screaming_goat",
                    Items.GOAT_HORN,
                    "Screaming Goat",
                    "Feed wheat or leash a screaming goat.",
                    Goat.class,
                    Goat::isScreamingGoat
            ),
            rare(
                    "toast",
                    Items.BREAD,
                    "Toast",
                    "Feed carrots or leash the rabbit named Toast.",
                    Rabbit.class,
                    rabbit -> hasName(rabbit, "Toast")
            ),
            rare(
                    "jeb_sheep",
                    Items.WOOL.cyan(),
                    "Jeb's Sheep",
                    "Feed wheat or leash a sheep named jeb_.",
                    Sheep.class,
                    sheep -> hasName(sheep, "jeb_")
            ),
            rare(
                    "brown_panda",
                    Items.BAMBOO,
                    "Brown Panda",
                    "Feed bamboo to a brown panda.",
                    Panda.class,
                    panda -> panda.getVariant() == Panda.Gene.BROWN
            ),
            rare(
                    "weak_panda",
                    Items.BAMBOO,
                    "Weak Panda",
                    "Feed bamboo to a weak panda.",
                    Panda.class,
                    panda -> panda.getVariant() == Panda.Gene.WEAK
            )
    );

    private CatalogueGroups() {}

    public static List<CatalogueGroup> all() {
        return ALL;
    }

    private static <E extends Entity> CatalogueGroup group(
            String id,
            Item icon,
            String title,
            String description,
            Function<HolderLookup.Provider, List<String>> criteria,
            Class<E> type,
            Function<E, String> key
    ) {
        return group(id, icon, title, description, criteria, type, key, variantLabel(id));
    }

    private static <E extends Entity> CatalogueGroup group(
            String id,
            Item icon,
            String title,
            String description,
            Function<HolderLookup.Provider, List<String>> criteria,
            Class<E> type,
            Function<E, String> key,
            Function<String, Component> label
    ) {
        return new CatalogueGroup(id, false, icon, title, description, criteria, keyOf(type, key), label);
    }

    private static CatalogueGroup farmAnimals() {
        return new CatalogueGroup("farm_animals", false, Items.WHEAT, "Farm Animals",
                "Feed or leash every pig, cow and chicken variant.",
                lookup -> {
                    List<String> keys = new ArrayList<>();
                    Names.registryKeys(lookup, Registries.PIG_VARIANT).forEach(key -> keys.add("pig_" + key));
                    Names.registryKeys(lookup, Registries.COW_VARIANT).forEach(key -> keys.add("cow_" + key));
                    Names.registryKeys(lookup, Registries.CHICKEN_VARIANT).forEach(key -> keys.add("chicken_" + key));
                    return keys;
                },
                CatalogueGroups::farmAnimalKey, variantLabel("farm_animals"));
    }

    private static Optional<String> farmAnimalKey(Entity entity) {
        if (entity instanceof Pig pig) {
            return Optional.ofNullable(Names.registryKey(pig.getVariant())).map(key -> "pig_" + key);
        }

        if (entity instanceof Cow cow) {
            return Optional.ofNullable(Names.registryKey(cow.getVariant())).map(key -> "cow_" + key);
        }

        if (entity instanceof Chicken chicken) {
            return Optional.ofNullable(Names.registryKey(chicken.getVariant())).map(key -> "chicken_" + key);
        }

        return Optional.empty();
    }

    private static Function<String, Component> variantLabel(String prefix) {
        return key -> {
            String translationKey = "creature_catalogue.variant." + prefix + "." + key;
            return Component.translatableWithFallback(
                    translationKey,
                    ENGLISH.getOrDefault(translationKey, Names.humanize(key).getString())
            );
        };
    }

    /// Vanilla clients have no mod lang file. They show the fallback, so it must be the English label.
    private static Map<String, String> loadEnglish() {
        Map<String, String> english = new HashMap<>();

        try (InputStream in = CatalogueGroups.class.getResourceAsStream(ENGLISH_LANG_PATH)) {
            if (in != null) {
                Language.loadFromJson(in, english::put);
            }
        } catch (IOException e) {
            return Map.of();
        }

        return english;
    }

    private static Component horseLabel(String key) {
        for (Variant color : Variant.values()) {
            for (Markings marking : Markings.values()) {
                if (horseKey(color, marking).equals(key)) {
                    return Component.translatableWithFallback(
                            "creature_catalogue.variant.horses",
                            "%s, %s",
                            variantLabel("horse_color").apply(color.getSerializedName()),
                            variantLabel("horse_marking").apply(marking.name().toLowerCase(Locale.ROOT))
                    );
                }
            }
        }
        return Names.humanize(key);
    }

    private static <E extends Entity> CatalogueGroup rare(
            String id,
            Item icon,
            String title,
            String description,
            Class<E> type,
            Predicate<E> matches
    ) {
        return new CatalogueGroup(
                id,
                true,
                icon,
                title,
                description,
                lookup -> List.of(RARE_CRITERION),
                keyOf(type, entity -> matches.test(entity) ? RARE_CRITERION : null),
                Names::humanize
        );
    }

    private static CatalogueGroup named(String id, Item icon, String title, String description) {
        return new CatalogueGroup(
                id,
                false,
                icon,
                title,
                description,
                lookup -> NAMED_FISH.stream().map(CatalogueGroups::fishKey)
                        .toList(),
                keyOf(TropicalFish.class, CatalogueGroups::namedFishKey),
                CatalogueGroups::namedFishLabel
        );
    }

    private static <E extends Entity> Function<Entity, Optional<String>> keyOf(Class<E> type, Function<E, String> key) {
        return entity -> type.isInstance(entity) ? Optional.ofNullable(key.apply(type.cast(entity))) : Optional.empty();
    }

    private static List<String> names(StringRepresentable[] values) {
        return Arrays.stream(values).map(StringRepresentable::getSerializedName)
                .toList();
    }

    private static List<String> rabbitCoats() {
        return Arrays.stream(Rabbit.Variant.values())
                .filter(type -> type != Rabbit.Variant.EVIL)
                .map(Rabbit.Variant::getSerializedName).toList();
    }

    private static List<String> horseCoats() {
        List<String> keys = new ArrayList<>();
        for (Variant color : Variant.values()) {
            for (Markings marking : Markings.values()) {
                keys.add(horseKey(color, marking));
            }
        }
        return keys;
    }

    private static String horseKey(Variant color, Markings marking) {
        return color.getSerializedName() + "_" + marking.name().toLowerCase(Locale.ROOT);
    }

    private static String fishKey(TropicalFish.Variant variant) {
        return variant.pattern().getSerializedName() + "_" + variant.baseColor().getName() + "_" + variant.patternColor().getName();
    }

    private static String namedFishKey(TropicalFish fish) {
        String key = fishKey(new TropicalFish.Variant(fish.getPattern(), fish.getBaseColor(), fish.getPatternColor()));
        return NAMED_FISH.stream().map(CatalogueGroups::fishKey)
                .anyMatch(key::equals) ? key : null;
    }

    private static Component namedFishLabel(String key) {
        for (int index = 0; index < NAMED_FISH.size(); index++) {
            if (fishKey(NAMED_FISH.get(index)).equals(key)) {
                return Component.translatable(TropicalFish.getPredefinedName(index));
            }
        }
        return Names.humanize(key);
    }

    private static boolean hasName(Entity entity, String name) {
        return entity.hasCustomName() && name.equals(entity.getCustomName().getString());
    }
}
