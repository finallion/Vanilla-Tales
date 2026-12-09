package com.lion.creaturecatalogue.catalogue;

import com.lion.creaturecatalogue.util.Names;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AxolotlEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.FoxEntity;
import net.minecraft.entity.passive.FrogEntity;
import net.minecraft.entity.passive.GoatEntity;
import net.minecraft.entity.passive.HorseColor;
import net.minecraft.entity.passive.HorseEntity;
import net.minecraft.entity.passive.HorseMarking;
import net.minecraft.entity.passive.LlamaEntity;
import net.minecraft.entity.passive.MooshroomEntity;
import net.minecraft.entity.passive.PandaEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.RabbitEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.passive.TropicalFishEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.passive.WolfVariants;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Language;
import net.minecraft.util.StringIdentifiable;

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
import java.util.function.Supplier;
import java.util.stream.Stream;

public final class CatalogueGroups {
    public static final String RARE_CRITERION = "caught";

    private static final List<TropicalFishEntity.Variant> NAMED_FISH = TropicalFishEntity.COMMON_VARIANTS;
    private static final String ENGLISH_LANG_PATH = "/assets/creature_catalogue/lang/en_us.json";
    private static final Map<String, String> ENGLISH = loadEnglish();

    private static final List<CatalogueGroup> ALL = List.of(
            group(
                    "cats",
                    Items.STRING,
                    "All Cats",
                    "Feed raw cod or salmon, or leash, every cat variant.",
                    () -> Names.registryKeys(Registries.CAT_VARIANT),
                    CatEntity.class,
                    cat -> Names.registryKey(Registries.CAT_VARIANT, cat.getVariant().value())
            ),
            group(
                    "frogs",
                    Items.LILY_PAD,
                    "All Frogs",
                    "Feed slimeballs or leash every frog variant.",
                    () -> Names.registryKeys(Registries.FROG_VARIANT),
                    FrogEntity.class,
                    frog -> Names.registryKey(Registries.FROG_VARIANT, frog.getVariant().value())
            ),
            group(
                    "parrots",
                    Items.FEATHER,
                    "All Parrots",
                    "Tame with seeds or leash every parrot colour.",
                    () -> names(ParrotEntity.Variant.values()),
                    ParrotEntity.class,
                    parrot -> parrot.getVariant().asString()
            ),
            group(
                    "rabbits",
                    Items.RABBIT_FOOT,
                    "All Rabbits",
                    "Feed carrots or dandelions, or leash, every rabbit coat.",
                    CatalogueGroups::rabbitCoats,
                    RabbitEntity.class,
                    rabbit -> rabbit.getVariant() == RabbitEntity.RabbitType.EVIL ? null : rabbit.getVariant().asString()
            ),
            group(
                    "horses",
                    Items.SADDLE,
                    "All Horses",
                    "Feed wheat or apples, or leash, every horse colour and marking.",
                    CatalogueGroups::horseCoats,
                    HorseEntity.class,
                    horse -> horseKey(horse.getVariant(), horse.getMarking()),
                    CatalogueGroups::horseLabel
            ),
            group(
                    "llamas",
                    Items.WHITE_CARPET,
                    "All Llamas",
                    "Feed wheat or hay bales, or leash, every llama colour.",
                    () -> names(LlamaEntity.Variant.values()),
                    LlamaEntity.class,
                    llama -> llama.getVariant().asString()
            ),
            group(
                    "axolotls",
                    Items.AXOLOTL_BUCKET,
                    "All Axolotls",
                    "Catch in a water bucket or leash every axolotl colour.",
                    () -> names(AxolotlEntity.Variant.values()),
                    AxolotlEntity.class,
                    axolotl -> axolotl.getVariant().asString()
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
                    () -> names(TropicalFishEntity.Variety.values()),
                    TropicalFishEntity.class,
                    fish -> fish.getVariant().asString(),
                    key -> Text.translatable("entity.minecraft.tropical_fish.type." + key)
            ),
            group(
                    "sheep",
                    Items.WHITE_WOOL,
                    "All Sheep",
                    "Feed wheat or leash a sheep of every colour.",
                    () -> Arrays.stream(DyeColor.values()).map(DyeColor::getName)
                            .toList(),
                    SheepEntity.class,
                    sheep -> sheep.getColor().getName(),
                    key -> Text.translatable("color.minecraft." + key)
            ),
            group(
                    "pandas",
                    Items.BAMBOO,
                    "All Pandas",
                    "Feed bamboo to a panda of every gene.",
                    () -> names(PandaEntity.Gene.values()),
                    PandaEntity.class,
                    panda -> panda.getProductGene().asString()
            ),
            group(
                    "foxes",
                    Items.SWEET_BERRIES,
                    "All Foxes",
                    "Feed berries or leash a red fox and a snow fox.",
                    () -> names(FoxEntity.Type.values()),
                    FoxEntity.class,
                    fox -> fox.getVariant().asString()
            ),
            group(
                    "wolves",
                    Items.BONE,
                    "All Wolves",
                    "Tame with bones or leash every wolf variant.",
                    CatalogueGroups::wolfVariants,
                    WolfEntity.class,
                    wolf -> Names.registryKey(wolf.getVariant())
            ),
            group(
                    "mooshrooms",
                    Items.RED_MUSHROOM,
                    "All Mooshrooms",
                    "Feed wheat or leash a red and a brown mooshroom.",
                    () -> names(MooshroomEntity.Type.values()),
                    MooshroomEntity.class,
                    mooshroom -> mooshroom.getVariant().asString()
            ),
            group(
                    "villagers",
                    Items.EMERALD,
                    "All Villagers",
                    "Use an emerald on a villager of every biome type.",
                    () -> Names.registryKeys(Registries.VILLAGER_TYPE),
                    VillagerEntity.class,
                    villager -> Names.registryKey(Registries.VILLAGER_TYPE, villager.getVillagerData().getType())
            ),
            group(
                    "goats",
                    Items.GOAT_HORN,
                    "All Goats",
                    "Feed wheat or leash a normal and a screaming goat.",
                    () -> List.of("normal", "screaming"),
                    GoatEntity.class,
                    goat -> goat.isScreaming() ? "screaming" : "normal"
            ),

            rare(
                    "brown_mooshroom",
                    Items.BROWN_MUSHROOM,
                    "Brown Mooshroom",
                    "Feed wheat or leash a brown mooshroom.",
                    MooshroomEntity.class,
                    mooshroom -> mooshroom.getVariant() == MooshroomEntity.Type.BROWN
            ),
            rare(
                    "pink_sheep",
                    Items.PINK_WOOL,
                    "Pink Sheep",
                    "Feed wheat or leash a pink sheep.",
                    SheepEntity.class,
                    sheep -> sheep.getColor() == DyeColor.PINK && !sheep.hasCustomName()
            ),
            rare(
                    "blue_axolotl",
                    Items.AXOLOTL_BUCKET,
                    "Blue Axolotl",
                    "Catch in a water bucket or leash a blue axolotl.",
                    AxolotlEntity.class,
                    axolotl -> axolotl.getVariant() == AxolotlEntity.Variant.BLUE
            ),
            rare(
                    "screaming_goat",
                    Items.GOAT_HORN,
                    "Screaming Goat",
                    "Feed wheat or leash a screaming goat.",
                    GoatEntity.class,
                    GoatEntity::isScreaming
            ),
            rare(
                    "toast",
                    Items.BREAD,
                    "Toast",
                    "Feed carrots or leash the rabbit named Toast.",
                    RabbitEntity.class,
                    rabbit -> hasName(rabbit, "Toast")
            ),
            rare(
                    "jeb_sheep",
                    Items.CYAN_WOOL,
                    "Jeb's Sheep",
                    "Feed wheat or leash a sheep named jeb_.",
                    SheepEntity.class,
                    sheep -> hasName(sheep, "jeb_")
            ),
            rare(
                    "brown_panda",
                    Items.BAMBOO,
                    "Brown Panda",
                    "Feed bamboo to a brown panda.",
                    PandaEntity.class,
                    panda -> panda.getProductGene() == PandaEntity.Gene.BROWN
            ),
            rare(
                    "weak_panda",
                    Items.BAMBOO,
                    "Weak Panda",
                    "Feed bamboo to a weak panda.",
                    PandaEntity.class,
                    panda -> panda.getProductGene() == PandaEntity.Gene.WEAK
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
            Supplier<List<String>> criteria,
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
            Supplier<List<String>> criteria,
            Class<E> type,
            Function<E, String> key,
            Function<String, Text> label
    ) {
        return new CatalogueGroup(id, false, icon, title, description, criteria, keyOf(type, key), label);
    }

    private static Function<String, Text> variantLabel(String prefix) {
        return key -> {
            String translationKey = "creature_catalogue.variant." + prefix + "." + key;
            return Text.translatableWithFallback(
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
                Language.load(in, english::put);
            }
        } catch (IOException e) {
            return Map.of();
        }

        return english;
    }

    private static Text horseLabel(String key) {
        for (HorseColor color : HorseColor.values()) {
            for (HorseMarking marking : HorseMarking.values()) {
                if (horseKey(color, marking).equals(key)) {
                    return Text.translatableWithFallback(
                            "creature_catalogue.variant.horses",
                            "%s, %s",
                            variantLabel("horse_color").apply(color.asString()),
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
                () -> List.of(RARE_CRITERION),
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
                () -> NAMED_FISH.stream().map(CatalogueGroups::fishKey)
                        .toList(),
                keyOf(TropicalFishEntity.class, CatalogueGroups::namedFishKey),
                CatalogueGroups::namedFishLabel
        );
    }

    private static <E extends Entity> Function<Entity, Optional<String>> keyOf(Class<E> type, Function<E, String> key) {
        return entity -> type.isInstance(entity) ? Optional.ofNullable(key.apply(type.cast(entity))) : Optional.empty();
    }

    private static List<String> names(StringIdentifiable[] values) {
        return Arrays.stream(values).map(StringIdentifiable::asString)
                .toList();
    }

    private static List<String> wolfVariants() {
        return Stream.of(
                WolfVariants.PALE,
                WolfVariants.SPOTTED,
                WolfVariants.SNOWY,
                WolfVariants.BLACK,
                WolfVariants.ASHEN,
                WolfVariants.RUSTY,
                WolfVariants.WOODS,
                WolfVariants.CHESTNUT,
                WolfVariants.STRIPED
        )
                .map(key -> Names.registryKey(key.getValue()))
                .toList();
    }

    private static List<String> rabbitCoats() {
        return Arrays.stream(RabbitEntity.RabbitType.values())
                .filter(type -> type != RabbitEntity.RabbitType.EVIL)
                .map(RabbitEntity.RabbitType::asString).toList();
    }

    private static List<String> horseCoats() {
        List<String> keys = new ArrayList<>();
        for (HorseColor color : HorseColor.values()) {
            for (HorseMarking marking : HorseMarking.values()) {
                keys.add(horseKey(color, marking));
            }
        }
        return keys;
    }

    private static String horseKey(HorseColor color, HorseMarking marking) {
        return color.asString() + "_" + marking.name().toLowerCase(Locale.ROOT);
    }

    private static String fishKey(TropicalFishEntity.Variant variant) {
        return variant.variety().asString() + "_" + variant.baseColor().getName() + "_" + variant.patternColor().getName();
    }

    private static String namedFishKey(TropicalFishEntity fish) {
        String key = fishKey(new TropicalFishEntity.Variant(
                fish.getVariant(),
                fish.getBaseColorComponents(),
                fish.getPatternColorComponents()
        ));
        return NAMED_FISH.stream().map(CatalogueGroups::fishKey)
                .anyMatch(key::equals) ? key : null;
    }

    private static Text namedFishLabel(String key) {
        for (int index = 0; index < NAMED_FISH.size(); index++) {
            if (fishKey(NAMED_FISH.get(index)).equals(key)) {
                return Text.translatable(TropicalFishEntity.getToolTipForVariant(index));
            }
        }
        return Names.humanize(key);
    }

    private static boolean hasName(Entity entity, String name) {
        return entity.hasCustomName() && name.equals(entity.getCustomName().getString());
    }
}
