package com.lion.ghostcrews.wreck;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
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
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        return stack;
    }

    private static ItemStack dyedHelmet(int color) {
        ItemStack stack = new ItemStack(Items.LEATHER_HELMET);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color));
        return stack;
    }

    public static ItemStack logbook(WreckIdentity identity) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        String title = "Log of " + identity.shipName();
        List<Filterable<Component>> pages = List.of(
                Filterable.passThrough(Component.translatableWithFallback(
                        "ghost_crews.book.route",
                        "Out of %s, bound for %s.",
                        identity.originPort(),
                        identity.destinationPort()
                )),
                Filterable.passThrough(Component.translatableWithFallback(
                        "ghost_crews.book.cargo",
                        "Cargo: %s.",
                        String.join(", ", identity.cargo())
                )),
                Filterable.passThrough(Component.literal(identity.lastEntry()))
        );
        book.set(
                DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(
                        Filterable.passThrough(title.substring(0, Math.min(title.length(), WrittenBookContent.TITLE_MAX_LENGTH))),
                        "Captain " + identity.captainSurname(),
                        0,
                        pages,
                        true
                )
        );
        book.set(
                DataComponents.CUSTOM_NAME,
                Component.translatableWithFallback(
                        "ghost_crews.item.captains_log.name",
                        "Log of %s",
                        identity.shipName()
                ).withStyle(style -> style.withItalic(false))
        );
        return book;
    }

    public static ItemStack captainsHat(WreckIdentity identity) {
        ItemStack hat = dyedHelmet(CAPTAIN_COLOR);
        hat.set(
                DataComponents.CUSTOM_NAME,
                Component.translatableWithFallback("ghost_crews.item.captains_hat.name", "Captain's Hat")
                .withStyle(style -> style.withColor(ChatFormatting.GOLD).withItalic(false))
        );
        hat.set(
                DataComponents.LORE,
                new ItemLore(List.of(Component.translatableWithFallback(
                        "ghost_crews.item.captains_hat.lore",
                        "Worn by Captain %s of %s",
                        identity.captainSurname(),
                        identity.shipName()
                )))
        );
        hat.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        hat.set(
                DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(List.of((float) HAT_CUSTOM_MODEL_DATA), List.of(), List.of(), List.of())
        );
        return hat;
    }
}
