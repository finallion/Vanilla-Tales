package com.lion.sherdstories.story;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class SherdPhrases {
    public record RolePhrase(String key, String fallback) {
        public Component text() {
            return Component.translatableWithFallback(key, fallback);
        }
    }

    /// object is the deed's direct object; objectLinked already carries its own link word for the no-deed titles.
    public record Phrases(
            RolePhrase figure,
            RolePhrase deed,
            RolePhrase object,
            RolePhrase objectLinked,
            RolePhrase closing
    ) {}

    private static final Map<String, Phrases> TABLE = new HashMap<>();

    static {
        add("angler", Items.ANGLER_POTTERY_SHERD, "The Angler", "who caught", "the Catch", "of the Catch", "beside the Water");
        add("archer", Items.ARCHER_POTTERY_SHERD, "The Archer", "who guarded", "the Harvest", "of the Harvest", "beneath the Watchtower");
        add("arms_up", Items.ARMS_UP_POTTERY_SHERD, "The Victor", "who won", "the Battle", "of the Battle", "amid the Cheering");
        add("blade", Items.BLADE_POTTERY_SHERD, "The Warrior", "who wielded", "the Blade", "of the Blade", "through the Siege");
        add("brewer", Items.BREWER_POTTERY_SHERD, "The Brewer", "who brewed", "the Potion", "of the Potion", "beside the Cauldron");
        add("burn", Items.BURN_POTTERY_SHERD, "The Survivor", "who endured", "the Fire", "of the Fire", "amid the Ashes");
        add("danger", Items.DANGER_POTTERY_SHERD, "The Watcher", "who sensed", "the Danger", "of the Danger", "before the Storm");
        add("explorer", Items.EXPLORER_POTTERY_SHERD, "The Explorer", "who mapped", "the Unknown", "of the Unknown", "beyond the Horizon");
        add("flow", Items.FLOW_POTTERY_SHERD, "The Drifter", "who followed", "the Current", "of the Current", "within the Whirlwind");
        add("friend",Items.FRIEND_POTTERY_SHERD, "The Friend", "who stood by", "the Traveler", "of the Traveler", "through the Hardship");
        add("guster", Items.GUSTER_POTTERY_SHERD, "The Stormcaller", "who summoned", "the Gust", "of the Gust", "upon the Wind");
        add("heart",Items.HEART_POTTERY_SHERD, "The Beloved", "who cherished", "the Heart", "of the Heart", "close to the Heart");
        add("heartbreak", Items.HEARTBREAK_POTTERY_SHERD, "The Mourned", "who lost", "the Sorrow", "of the Sorrow", "beneath the Willow");
        add("howl", Items.HOWL_POTTERY_SHERD, "The Hunter", "who answered", "the Howl", "of the Howl", "beneath the Moon");
        add("miner", Items.MINER_POTTERY_SHERD, "The Miner", "who delved", "the Depths", "of the Depths", "beneath the Stone");
        add("mourner", Items.MOURNER_POTTERY_SHERD, "The Mourner", "who mourned", "the Fallen", "of the Fallen", "beside the Grave");
        add("plenty", Items.PLENTY_POTTERY_SHERD, "The Farmer", "who reaped", "the Harvest", "of the Harvest", "in a Season of Plenty");
        add("prize", Items.PRIZE_POTTERY_SHERD, "The Champion", "who won", "the Prize", "of the Prize", "before the Crowd");
        add("scrape", Items.SCRAPE_POTTERY_SHERD, "The Craftsman", "who wielded", "the Axe", "of the Axe", "at the Grindstone");
        add("sheaf",Items.SHEAF_POTTERY_SHERD, "The Reaper", "who gathered", "the Sheaf", "of the Sheaf", "at the Harvest's End");
        add("shelter", Items.SHELTER_POTTERY_SHERD, "The Wanderer", "who sought", "Shelter", "of Shelter", "from the Storm");
        add("skull", Items.SKULL_POTTERY_SHERD, "The Fallen", "who braved", "the Ruins", "of the Ruins", "beneath the Skull");
        add("snort", Items.SNORT_POTTERY_SHERD, "The Beast", "who charged", "the Herd", "of the Herd", "amid the Dust");

        // Sherds of other mods are keyed by item id, so this mod does not depend on them.
        add("cobblemon_helix", "cobblemon:helix_sherd", "The Devotee", "who worshipped", "the Helix", "of the Helix", "before the Spiral Shrine");
        add("cobblemon_dome", "cobblemon:dome_sherd", "The Heretic", "who revered", "the Dome", "of the Dome", "beneath the Shell");
        add("cobblemon_capture", "cobblemon:capture_sherd", "The Trainer", "who threw", "the Ball", "of the Ball", "in the Tall Grass");
        add("cobblemon_bygone", "cobblemon:bygone_sherd", "The Old One", "who swung", "the Stone Axe", "of the Stone Axe", "in Bygone Days");
        add("cobblemon_nostalgic", "cobblemon:nostalgic_sherd", "The Elder", "who remembered", "the First Days", "of the First Days", "in Faded Colors");
        add("cobblemon_suspicious", "cobblemon:suspicious_sherd", "The Mimic", "who took", "the Borrowed Shape", "of the Borrowed Shape", "hidden among the Pots");
        add("alexscaves_dinosaur", "alexscaves:dinosaur_pottery_sherd", "The Caveman", "who tamed", "the Giant", "of the Giant", "in the Age of Beasts");
        add("alexscaves_footprint", "alexscaves:footprint_pottery_sherd", "The Pathfinder", "who followed", "the Great Tracks", "of the Great Tracks", "through the Ferns");
        add("alexscaves_guardian", "alexscaves:guardian_pottery_sherd", "The Guardian", "who sealed", "the Abyss", "of the Abyss", "in the Lightless Deep");
        add("alexscaves_hero", "alexscaves:hero_pottery_sherd", "The Hero", "who challenged", "the Deep Ones", "of the Deep Ones", "beneath the Waves");
        add("fishofthieves_stormfish", "fishofthieves:stormfish_pottery_sherd", "The Sailor", "who hooked", "the Stormfish", "of the Stormfish", "in the Thunderstorm");
        add("fishofthieves_kraken", "fishofthieves:kraken_pottery_sherd", "The Captain", "who fought", "the Kraken", "of the Kraken", "beside the Sinking Ship");
        add("fishofthieves_megalodon", "fishofthieves:megalodon_pottery_sherd", "The Castaway", "who survived", "the Megalodon", "of the Megalodon", "far from Shore");
        add("fishofthieves_great_mouth", "fishofthieves:great_mouth_pottery_sherd", "The Lookout", "who sighted", "the Great Mouth", "of the Great Mouth", "on the Open Sea");
    }

    private SherdPhrases() {}

    private static void add(
            String id,
            Item sherd,
            String figure,
            String deed,
            String object,
            String objectLinked,
            String closing
    ) {
        add(id, itemId(sherd), figure, deed, object, objectLinked, closing);
    }

    private static void add(
            String id,
            String sherdItemId,
            String figure,
            String deed,
            String object,
            String objectLinked,
            String closing
    ) {
        String base = "sherd_stories.phrase." + id + ".";
        TABLE.put(
                sherdItemId,
                new Phrases(
                        new RolePhrase(base + "figure", figure),
                        new RolePhrase(base + "deed", deed),
                        new RolePhrase(base + "object", object),
                        new RolePhrase(base + "object_linked", objectLinked),
                        new RolePhrase(base + "closing", closing)
                )
        );
    }

    @Nullable
    public static Phrases of(Item item) {
        return TABLE.get(itemId(item));
    }

    private static String itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
