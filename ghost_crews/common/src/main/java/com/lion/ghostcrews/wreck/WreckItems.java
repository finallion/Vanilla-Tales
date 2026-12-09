package com.lion.ghostcrews.wreck;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.WrittenBookContentComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.RawFilteredPair;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Unit;

import java.util.List;

public final class WreckItems {
    private static final int CAPTAIN_COLOR = 0x1B2C4F;
    public static final int HAT_CUSTOM_MODEL_DATA = 4701;

    private WreckItems() {}

    public static ItemStack captainCap() {
        return unbreakable(dyedHelmet(CAPTAIN_COLOR));
    }

    public static ItemStack sailorCap(int color) {
        return unbreakable(dyedHelmet(color));
    }

    public static ItemStack turtleHelmet() {
        return unbreakable(new ItemStack(Items.TURTLE_HELMET));
    }

    private static ItemStack unbreakable(ItemStack stack) {
        stack.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        return stack;
    }

    private static ItemStack dyedHelmet(int color) {
        ItemStack stack = new ItemStack(Items.LEATHER_HELMET);
        stack.set(DataComponentTypes.DYED_COLOR, new DyedColorComponent(color));
        return stack;
    }

    public static ItemStack logbook(WreckIdentity identity) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        String title = "Log of " + identity.shipName();
        List<RawFilteredPair<Text>> pages = List.of(
                RawFilteredPair.of(Text.translatableWithFallback(
                        "ghost_crews.book.route",
                        "Out of %s, bound for %s.",
                        identity.originPort(),
                        identity.destinationPort()
                )),
                RawFilteredPair.of(Text.translatableWithFallback(
                        "ghost_crews.book.cargo",
                        "Cargo: %s.",
                        String.join(", ", identity.cargo())
                )),
                RawFilteredPair.of(Text.literal(identity.lastEntry()))
        );
        book.set(
                DataComponentTypes.WRITTEN_BOOK_CONTENT,
                new WrittenBookContentComponent(
                        RawFilteredPair.of(title.substring(0, Math.min(title.length(), WrittenBookContentComponent.MAX_TITLE_LENGTH))),
                        "Captain " + identity.captainSurname(),
                        0,
                        pages,
                        true
                )
        );
        book.set(
                DataComponentTypes.CUSTOM_NAME,
                Text.translatableWithFallback(
                        "ghost_crews.item.captains_log.name",
                        "Log of %s",
                        identity.shipName()
                ).styled(style -> style.withItalic(false))
        );
        return book;
    }

    public static ItemStack captainsHat(WreckIdentity identity) {
        ItemStack hat = dyedHelmet(CAPTAIN_COLOR);
        hat.set(
                DataComponentTypes.CUSTOM_NAME,
                Text.translatableWithFallback("ghost_crews.item.captains_hat.name", "Captain's Hat")
                .styled(style -> style.withColor(Formatting.GOLD).withItalic(false))
        );
        hat.set(
                DataComponentTypes.LORE,
                new LoreComponent(List.of(Text.translatableWithFallback(
                        "ghost_crews.item.captains_hat.lore",
                        "Worn by Captain %s of %s",
                        identity.captainSurname(),
                        identity.shipName()
                )))
        );
        hat.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        hat.set(
                DataComponentTypes.CUSTOM_MODEL_DATA,
                new CustomModelDataComponent(List.of((float) HAT_CUSTOM_MODEL_DATA), List.of(), List.of(), List.of())
        );
        return hat;
    }
}
