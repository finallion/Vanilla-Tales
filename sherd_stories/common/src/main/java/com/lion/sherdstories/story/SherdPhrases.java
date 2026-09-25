package com.lion.sherdstories.story;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/// Fixed English phrase table for the 20 vanilla pottery sherds, one phrase per title role.
public final class SherdPhrases {
    public record Phrases(String figure, String deed, String object, String closing) {}

    private static final Map<Item, Phrases> TABLE = new HashMap<>();

    static {
        add(Items.ANGLER_POTTERY_SHERD, "The Angler", "who caught", "the Catch", "beside the Water");
        add(Items.ARCHER_POTTERY_SHERD, "The Archer", "who guarded", "the Harvest", "beneath the Watchtower");
        add(Items.ARMS_UP_POTTERY_SHERD, "The Victor", "who won", "the Battle", "amid the Cheering");
        add(Items.BLADE_POTTERY_SHERD, "The Warrior", "who wielded", "the Blade", "through the Siege");
        add(Items.BREWER_POTTERY_SHERD, "The Brewer", "who brewed", "the Potion", "beside the Cauldron");
        add(Items.BURN_POTTERY_SHERD, "The Survivor", "who endured", "the Fire", "amid the Ashes");
        add(Items.DANGER_POTTERY_SHERD, "The Watcher", "who sensed", "the Danger", "before the Storm");
        add(Items.EXPLORER_POTTERY_SHERD, "The Explorer", "who mapped", "the Unknown", "beyond the Horizon");
        add(Items.FRIEND_POTTERY_SHERD, "The Friend", "who stood by", "the Traveler", "through the Hardship");
        add(Items.HEART_POTTERY_SHERD, "The Beloved", "who cherished", "the Heart", "close to the Heart");
        add(Items.HEARTBREAK_POTTERY_SHERD, "The Mourned", "who lost", "the Sorrow", "beneath the Willow");
        add(Items.HOWL_POTTERY_SHERD, "The Hunter", "who answered", "the Howl", "beneath the Moon");
        add(Items.MINER_POTTERY_SHERD, "The Miner", "who delved", "the Depths", "beneath the Stone");
        add(Items.MOURNER_POTTERY_SHERD, "The Mourner", "who mourned", "the Fallen", "beside the Grave");
        add(Items.PLENTY_POTTERY_SHERD, "The Farmer", "who reaped", "the Harvest", "in a Season of Plenty");
        add(Items.PRIZE_POTTERY_SHERD, "The Champion", "who won", "the Prize", "before the Crowd");
        add(Items.SHEAF_POTTERY_SHERD, "The Reaper", "who gathered", "the Sheaf", "at the Harvest's End");
        add(Items.SHELTER_POTTERY_SHERD, "The Wanderer", "who sought", "Shelter", "from the Storm");
        add(Items.SKULL_POTTERY_SHERD, "The Fallen", "who braved", "the Ruins", "beneath the Skull");
        add(Items.SNORT_POTTERY_SHERD, "The Beast", "who charged", "the Herd", "amid the Dust");
    }

    private SherdPhrases() {}

    private static void add(Item sherd, String figure, String deed, String object, String closing) {
        TABLE.put(sherd, new Phrases(figure, deed, object, closing));
    }

    @Nullable
    public static Phrases of(Item item) {
        return TABLE.get(item);
    }
}
