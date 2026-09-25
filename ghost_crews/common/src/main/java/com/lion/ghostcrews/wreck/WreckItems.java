package com.lion.ghostcrews.wreck;

import net.minecraft.item.DyeableItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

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
        stack.getOrCreateNbt().putBoolean("Unbreakable", true);
        return stack;
    }

    private static ItemStack dyedHelmet(int color) {
        ItemStack stack = new ItemStack(Items.LEATHER_HELMET);
        ((DyeableItem) stack.getItem()).setColor(stack, color);
        return stack;
    }

    public static ItemStack logbook(WreckIdentity identity) {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        NbtCompound nbt = book.getOrCreateNbt();
        nbt.putString("title", "Log of " + identity.shipName());
        nbt.putString("author", "Captain " + identity.captainSurname());
        nbt.putBoolean("resolved", true);
        NbtList pages = new NbtList();
        pages.add(page("Out of " + identity.originPort() + ", bound for " + identity.destinationPort() + "."));
        pages.add(page("Cargo: " + String.join(", ", identity.cargo()) + "."));
        pages.add(page(identity.lastEntry()));
        nbt.put("pages", pages);
        return book;
    }

    private static NbtString page(String text) {
        return NbtString.of(Text.Serializer.toJson(Text.literal(text)));
    }

    public static ItemStack captainsHat(WreckIdentity identity) {
        ItemStack hat = dyedHelmet(CAPTAIN_COLOR);
        hat.setCustomName(Text.literal("Captain's Hat").styled(style -> style.withColor(Formatting.GOLD).withItalic(false)));
        NbtList lore = new NbtList();
        lore.add(NbtString.of(Text.Serializer.toJson(Text.literal(
                "Worn by Captain " + identity.captainSurname() + " of " + identity.shipName()))));
        hat.getOrCreateSubNbt("display").put("Lore", lore);
        NbtList enchantments = new NbtList();
        enchantments.add(new NbtCompound());
        NbtCompound nbt = hat.getOrCreateNbt();
        nbt.put("Enchantments", enchantments);
        nbt.putInt("CustomModelData", HAT_CUSTOM_MODEL_DATA);
        return hat;
    }
}
