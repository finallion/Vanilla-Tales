package com.lion.sherdstories.story;

import net.minecraft.block.entity.DecoratedPotBlockEntity;
import org.jetbrains.annotations.Nullable;

/// Builds the deterministic pot title from the four sherd roles: figure, deed, object, closing.
public final class StoryTitle {
    private StoryTitle() {}

    @Nullable
    public static String build(DecoratedPotBlockEntity.Sherds sherds) {
        SherdPhrases.Phrases front = SherdPhrases.of(sherds.front());
        SherdPhrases.Phrases left = SherdPhrases.of(sherds.left());
        SherdPhrases.Phrases right = SherdPhrases.of(sherds.right());
        SherdPhrases.Phrases back = SherdPhrases.of(sherds.back());

        String figure = front != null ? front.figure() : null;
        String deed = left != null ? left.deed() : null;
        String object = right != null ? right.object() : null;
        String closing = back != null ? back.closing() : null;

        if (figure == null && deed == null && object == null && closing == null) return null;

        String main = mainClause(figure, deed, object);
        return closing != null ? main + ", " + closing : main;
    }

    /// Deed is a transitive verb needing an object, so it is dropped whenever there is no object to give it.
    private static String mainClause(@Nullable String figure, @Nullable String deed, @Nullable String object) {
        if (figure != null) {
            if (deed != null && object != null) return figure + " " + deed + " " + object;
            return object != null ? figure + " of " + object : figure;
        }
        return object != null ? "A Tale of " + object : "A Tale";
    }
}
