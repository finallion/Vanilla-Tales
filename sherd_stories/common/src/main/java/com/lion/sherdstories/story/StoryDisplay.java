package com.lion.sherdstories.story;

import com.lion.sherdstories.config.SherdStoriesConfig;
import net.minecraft.block.entity.Sherds;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/// Applies a decorated pot's title, lore and glint components from its sherds and finds.
public final class StoryDisplay {
    private static final String LORE_FIND_KEY = "sherd_stories.lore.find";
    private static final String LORE_FIND_FALLBACK = "%1$s: %2$s at %3$s, %4$s";
    private static final String LORE_COMPLETE_KEY = "sherd_stories.lore.complete_story";
    private static final String LORE_COMPLETE_FALLBACK = "A complete story";

    private StoryDisplay() {}

    public static void apply(ItemStack pot) {
        Sherds sherds = pot.getOrDefault(DataComponentTypes.POT_DECORATIONS, Sherds.DEFAULT);
        NbtCompound blockEntityNbt = PotFinds.readBlockEntityNbt(pot);
        NbtList finds = PotFinds.read(blockEntityNbt);

        applyName(pot, StoryTitle.build(sherds));
        applyLore(pot, sherds.toList(), finds);
        applyGlint(pot, finds);
    }

    private static void applyName(ItemStack pot, @Nullable MutableText title) {
        if (title == null) {
            return;
        }

        pot.set(DataComponentTypes.CUSTOM_NAME, title.styled(style -> style.withItalic(false).withColor(Formatting.GOLD)));
    }

    private static void applyLore(ItemStack pot, List<Item> sides, NbtList finds) {
        List<Text> lines = new ArrayList<>();
        for (int i = 0; i < finds.size(); i++) {
            NbtCompound find = finds.getCompoundOrEmpty(i);

            if (!SherdFind.isValid(find)) {
                continue;
            }

            BlockPos pos = SherdFind.pos(find);
            Text structureName = StructureTitles.of(SherdFind.structureId(find));
            Text sherdName = new ItemStack(sides.get(i)).getName();
            lines.add(Text.translatableWithFallback(LORE_FIND_KEY, LORE_FIND_FALLBACK, sherdName, structureName, pos.getX(), pos.getZ()));
        }

        if (PotFinds.isComplete(finds)) {
            lines.add(Text.translatableWithFallback(LORE_COMPLETE_KEY, LORE_COMPLETE_FALLBACK));
        }

        if (lines.isEmpty()) {
            return;
        }

        pot.set(DataComponentTypes.LORE, new LoreComponent(lines));
    }

    private static void applyGlint(ItemStack pot, NbtList finds) {
        if (!SherdStoriesConfig.get().glint || !PotFinds.isComplete(finds) || pot.hasEnchantments()) {
            return;
        }

        pot.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
    }
}
