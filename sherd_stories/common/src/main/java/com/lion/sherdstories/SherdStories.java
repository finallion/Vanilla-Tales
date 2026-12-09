package com.lion.sherdstories;

import com.lion.sherdstories.config.SherdStoriesConfig;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SherdStories {
    public static final String MOD_ID = "sherd_stories";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final Identifier COMPLETE_STORY_ADVANCEMENT = Identifier.fromNamespaceAndPath(MOD_ID, "complete_story");

    private SherdStories() {}

    public static void init() {
        SherdStoriesConfig.load();
    }
}