package com.lion.sherdstories.story;

import net.minecraft.block.entity.Sherds;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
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
    public static MutableText build(Sherds sherds) {
        SherdPhrases.Phrases front = SherdPhrases.of(sherds.front().orElse(null));
        SherdPhrases.Phrases left = SherdPhrases.of(sherds.left().orElse(null));
        SherdPhrases.Phrases right = SherdPhrases.of(sherds.right().orElse(null));
        SherdPhrases.Phrases back = SherdPhrases.of(sherds.back().orElse(null));

        Text figure = front != null ? front.figure().text() : null;
        Text deed = left != null ? left.deed().text() : null;
        Text object = right != null ? right.object().text() : null;
        Text objectLinked = right != null ? right.objectLinked().text() : null;
        Text closing = back != null ? back.closing().text() : null;

        if (figure == null && deed == null && object == null && closing == null) {
            return null;
        }

        MutableText main = mainClause(figure, deed, object, objectLinked);
        return closing != null
            ? Text.translatableWithFallback(WITH_CLOSING_KEY, WITH_CLOSING_FALLBACK, main, closing)
            : main;
    }

    /// Deed is a transitive verb needing an object, so it is dropped whenever there is no object to give it.
    private static MutableText mainClause(
            @Nullable Text figure,
            @Nullable Text deed,
            @Nullable Text object,
            @Nullable Text objectLinked
    ) {
        if (figure != null) {
            if (deed != null && object != null) {
                return Text.translatableWithFallback(FIGURE_DEED_OBJECT_KEY, FIGURE_DEED_OBJECT_FALLBACK, figure, deed, object);
            }

            return object != null
                ? Text.translatableWithFallback(FIGURE_OBJECT_KEY, FIGURE_OBJECT_FALLBACK, figure, objectLinked)
                : figure.copy();
        }

        return object != null
            ? Text.translatableWithFallback(OBJECT_ONLY_KEY, OBJECT_ONLY_FALLBACK, objectLinked)
            : Text.translatableWithFallback(NONE_KEY, NONE_FALLBACK);
    }
}
