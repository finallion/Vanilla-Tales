package com.lion.sherdstories.story;

import com.lion.sherdstories.config.SherdStoriesConfig;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.entity.PotDecorations;

/// Applies a decorated pot's title, lore and glint components from its sherds and finds.
public final class StoryDisplay {
    private static final String LORE_FIND_KEY = "sherd_stories.lore.find";
    private static final String LORE_FIND_FALLBACK = "%1$s: %2$s at %3$s, %4$s";
    private static final String LORE_COMPLETE_KEY = "sherd_stories.lore.complete_story";
    private static final String LORE_COMPLETE_FALLBACK = "A complete story";

    private StoryDisplay() {}

    public static void apply(ItemStack pot) {
        PotDecorations sherds = pot.getOrDefault(DataComponents.POT_DECORATIONS, PotDecorations.EMPTY);
        CompoundTag blockEntityNbt = PotFinds.readBlockEntityNbt(pot);
        ListTag finds = PotFinds.read(blockEntityNbt);

        applyName(pot, StoryTitle.build(sherds));
        applyLore(pot, orderedSides(sherds), finds);
        applyGlint(pot, finds);
    }

    private static List<Item> orderedSides(PotDecorations sherds) {
        return Stream.of(sherds.back(), sherds.left(), sherds.right(), sherds.front())
                .map((Optional<ItemStackTemplate> side) -> side.map(template -> template.item().value()).orElse(Items.BRICK))
                .toList();
    }

    private static void applyName(ItemStack pot, @Nullable MutableComponent title) {
        if (title == null) {
            return;
        }

        pot.set(DataComponents.CUSTOM_NAME, title.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GOLD)));
    }

    private static void applyLore(ItemStack pot, List<Item> sides, ListTag finds) {
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < finds.size(); i++) {
            CompoundTag find = finds.getCompoundOrEmpty(i);

            if (!SherdFind.isValid(find)) {
                continue;
            }

            BlockPos pos = SherdFind.pos(find);
            Component structureName = StructureTitles.of(SherdFind.structureId(find));
            Component sherdName = new ItemStack(sides.get(i)).getHoverName();
            lines.add(Component.translatableWithFallback(LORE_FIND_KEY, LORE_FIND_FALLBACK, sherdName, structureName, pos.getX(), pos.getZ()));
        }

        if (PotFinds.isComplete(finds)) {
            lines.add(Component.translatableWithFallback(LORE_COMPLETE_KEY, LORE_COMPLETE_FALLBACK));
        }

        if (lines.isEmpty()) {
            return;
        }

        pot.set(DataComponents.LORE, new ItemLore(lines));
    }

    private static void applyGlint(ItemStack pot, ListTag finds) {
        if (!SherdStoriesConfig.get().glint || !PotFinds.isComplete(finds) || pot.isEnchanted()) {
            return;
        }

        pot.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }
}
