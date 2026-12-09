package com.lion.sherdstories.story;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.PotDecorations;
import org.jetbrains.annotations.Nullable;

/// Builds the deterministic pot title from the four sherd roles: figure, deed, object, closing.
public final class StoryTitle {
    private static final String NONE_KEY = "sherd_stories.title.none";
    private static final String NONE_FALLBACK = "A Tale";
    private static final String FIGURE_OBJECT_KEY = "sherd_stories.title.figure_object";
    private static final String FIGURE_OBJECT_FALLBACK = "%1$s %2$s";
    private static final String FIGURE_DEED_OBJECT_KEY = "sherd_stories.title.figure_deed_object";
    private static final String FIGURE_DEED_OBJECT_FALLBACK = "%1$s %2$s %3$s";
    private static final String OBJECT_ONLY_KEY = "sherd_stories.title.object_only";
    private static final String OBJECT_ONLY_FALLBACK = "A Tale %1$s";
    private static final String WITH_CLOSING_KEY = "sherd_stories.title.with_closing";
    private static final String WITH_CLOSING_FALLBACK = "%1$s, %2$s";

    private StoryTitle() {}

    @Nullable
    public static MutableComponent build(PotDecorations sherds) {
        SherdPhrases.Phrases front = SherdPhrases.of(sherds.front().map(sherd -> sherd.item().value()).orElse(null));
        SherdPhrases.Phrases left = SherdPhrases.of(sherds.left().map(sherd -> sherd.item().value()).orElse(null));
        SherdPhrases.Phrases right = SherdPhrases.of(sherds.right().map(sherd -> sherd.item().value()).orElse(null));
        SherdPhrases.Phrases back = SherdPhrases.of(sherds.back().map(sherd -> sherd.item().value()).orElse(null));

        Component figure = front != null ? front.figure().text() : null;
        Component deed = left != null ? left.deed().text() : null;
        Component object = right != null ? right.object().text() : null;
        Component objectLinked = right != null ? right.objectLinked().text() : null;
        Component closing = back != null ? back.closing().text() : null;

        if (figure == null && deed == null && object == null && closing == null) {
            return null;
        }

        MutableComponent main = mainClause(figure, deed, object, objectLinked);
        return closing != null
            ? Component.translatableWithFallback(WITH_CLOSING_KEY, WITH_CLOSING_FALLBACK, main, closing)
            : main;
    }

    /// Deed is a transitive verb needing an object, so it is dropped whenever there is no object to give it.
    private static MutableComponent mainClause(
            @Nullable Component figure,
            @Nullable Component deed,
            @Nullable Component object,
            @Nullable Component objectLinked
    ) {
        if (figure != null) {
            if (deed != null && object != null) {
                return Component.translatableWithFallback(FIGURE_DEED_OBJECT_KEY, FIGURE_DEED_OBJECT_FALLBACK, figure, deed, object);
            }

            return object != null
                ? Component.translatableWithFallback(FIGURE_OBJECT_KEY, FIGURE_OBJECT_FALLBACK, figure, objectLinked)
                : figure.copy();
        }

        return object != null
            ? Component.translatableWithFallback(OBJECT_ONLY_KEY, OBJECT_ONLY_FALLBACK, objectLinked)
            : Component.translatableWithFallback(NONE_KEY, NONE_FALLBACK);
    }
}
