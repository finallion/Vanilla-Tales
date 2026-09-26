package com.lion.sherdstories.story;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/// Phrase table for the 20 vanilla pottery sherds, one phrase per title role.
public final class SherdPhrases {
    public record RolePhrase(String key, String fallback) {
        public Text text() {
            return Text.translatableWithFallback(key, fallback);
        }
    }

    /// object is the deed's direct object; objectLinked already carries its own link word for the no-deed titles.
    public record Phrases(RolePhrase figure, RolePhrase deed, RolePhrase object, RolePhrase objectLinked, RolePhrase closing) {}

    private static final Map<Item, Phrases> TABLE = new HashMap<>();

    static {
        add("angler", Items.ANGLER_POTTERY_SHERD, "The Angler", "who caught", "the Catch", "of the Catch", "beside the Water");
        add("archer", Items.ARCHER_POTTERY_SHERD, "The Archer", "who guarded", "the Harvest", "of the Harvest", "beneath the Watchtower");
        add("arms_up", Items.ARMS_UP_POTTERY_SHERD, "The Victor", "who won", "the Battle", "of the Battle", "amid the Cheering");
        add("blade", Items.BLADE_POTTERY_SHERD, "The Warrior", "who wielded", "the Blade", "of the Blade", "through the Siege");
        add("brewer", Items.BREWER_POTTERY_SHERD, "The Brewer", "who brewed", "the Potion", "of the Potion", "beside the Cauldron");
        add("burn", Items.BURN_POTTERY_SHERD, "The Survivor", "who endured", "the Fire", "of the Fire", "amid the Ashes");
        add("danger", Items.DANGER_POTTERY_SHERD, "The Watcher", "who sensed", "the Danger", "of the Danger", "before the Storm");
        add("explorer", Items.EXPLORER_POTTERY_SHERD, "The Explorer", "who mapped", "the Unknown", "of the Unknown", "beyond the Horizon");
        add("friend", Items.FRIEND_POTTERY_SHERD, "The Friend", "who stood by", "the Traveler", "of the Traveler", "through the Hardship");
        add("heart", Items.HEART_POTTERY_SHERD, "The Beloved", "who cherished", "the Heart", "of the Heart", "close to the Heart");
        add("heartbreak", Items.HEARTBREAK_POTTERY_SHERD, "The Mourned", "who lost", "the Sorrow", "of the Sorrow", "beneath the Willow");
        add("howl", Items.HOWL_POTTERY_SHERD, "The Hunter", "who answered", "the Howl", "of the Howl", "beneath the Moon");
        add("miner", Items.MINER_POTTERY_SHERD, "The Miner", "who delved", "the Depths", "of the Depths", "beneath the Stone");
        add("mourner", Items.MOURNER_POTTERY_SHERD, "The Mourner", "who mourned", "the Fallen", "of the Fallen", "beside the Grave");
        add("plenty", Items.PLENTY_POTTERY_SHERD, "The Farmer", "who reaped", "the Harvest", "of the Harvest", "in a Season of Plenty");
        add("prize", Items.PRIZE_POTTERY_SHERD, "The Champion", "who won", "the Prize", "of the Prize", "before the Crowd");
        add("sheaf", Items.SHEAF_POTTERY_SHERD, "The Reaper", "who gathered", "the Sheaf", "of the Sheaf", "at the Harvest's End");
        add("shelter", Items.SHELTER_POTTERY_SHERD, "The Wanderer", "who sought", "Shelter", "of Shelter", "from the Storm");
        add("skull", Items.SKULL_POTTERY_SHERD, "The Fallen", "who braved", "the Ruins", "of the Ruins", "beneath the Skull");
        add("snort", Items.SNORT_POTTERY_SHERD, "The Beast", "who charged", "the Herd", "of the Herd", "amid the Dust");
    }

    private SherdPhrases() {}

    private static void add(
        String id, Item sherd, String figure, String deed, String object, String objectLinked, String closing
    ) {
        String base = "sherd_stories.phrase." + id + ".";
        TABLE.put(sherd, new Phrases(
            new RolePhrase(base + "figure", figure),
            new RolePhrase(base + "deed", deed),
            new RolePhrase(base + "object", object),
            new RolePhrase(base + "object_linked", objectLinked),
            new RolePhrase(base + "closing", closing)
        ));
    }

    @Nullable
    public static Phrases of(Item item) {
        return TABLE.get(item);
    }
}
