package com.lion.sherdstories.story;

import com.lion.sherdstories.config.SherdStoriesConfig;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/// Applies the vanilla-NBT title, lore and glint of a decorated pot from its sherds and finds.
public final class StoryDisplay {
    private StoryDisplay() {}

    public static void apply(ItemStack pot) {
        NbtCompound blockEntityNbt = BlockItem.getBlockEntityNbt(pot);
        DecoratedPotBlockEntity.Sherds sherds = DecoratedPotBlockEntity.Sherds.fromNbt(blockEntityNbt);
        NbtList finds = PotFinds.read(blockEntityNbt);

        applyName(pot, StoryTitle.build(sherds));
        applyLore(pot, finds);
        applyGlint(pot, finds);
    }

    private static void applyName(ItemStack pot, @Nullable String title) {
        if (title == null) return;
        pot.setCustomName(Text.literal(title).styled(style -> style.withItalic(false).withColor(Formatting.GOLD)));
    }

    private static void applyLore(ItemStack pot, NbtList finds) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < finds.size(); i++) {
            NbtCompound find = finds.getCompound(i);
            if (!SherdFind.isValid(find)) continue;
            BlockPos pos = SherdFind.pos(find);
            String line = formatStructureName(SherdFind.structureId(find)) + " at " + pos.getX() + ", " + pos.getZ();
            lines.add(line);
        }
        if (PotFinds.isComplete(finds)) lines.add("A complete story");
        if (lines.isEmpty()) return;

        NbtList lore = new NbtList();
        for (String line : lines) lore.add(NbtString.of(Text.Serializer.toJson(Text.literal(line))));
        pot.getOrCreateSubNbt("display").put(ItemStack.LORE_KEY, lore);
    }

    private static void applyGlint(ItemStack pot, NbtList finds) {
        if (!SherdStoriesConfig.get().glint || !PotFinds.isComplete(finds) || pot.hasEnchantments()) return;
        NbtList enchantments = new NbtList();
        enchantments.add(new NbtCompound());
        pot.getOrCreateNbt().put(ItemStack.ENCHANTMENTS_KEY, enchantments);
    }

    public static String formatStructureName(Identifier structureId) {
        String path = structureId.getPath();
        StringBuilder name = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (name.length() > 0) name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.toString();
    }
}
