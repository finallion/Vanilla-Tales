package com.lion.hermithuts.structure;

import com.lion.hermithuts.HermitHuts;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

import java.util.List;

public record HutStyle(
        Block shell,
        Block top,
        Block floor,
        Block frame,
        Block door,
        Block lining,
        Block log,
        Block hearth,
        Block hearthStairs,
        Block fence,
        Block slab,
        Block carpet,
        Block bed,
        Block planks,
        Block trapdoor,
        Block chimney,
        Block pottedPlant,
        Block path,
        Block pathAlt,
        Block leaves,
        Block plant,
        List<Block> crops,
        List<Block> bands,
        Accent accent
) {
    public enum Accent {
        FLOWERS,
        FERNS,
        MUSHROOMS,
        PETALS,
        SNOW,
        CACTUS,
        HAY,
        SWAMP,
        JUNGLE,
        BADLANDS,
        PALE_GARDEN
    }

    private static final HutStyle MOUND = new HutStyle(
            Blocks.DIRT,
            Blocks.GRASS_BLOCK,
            Blocks.OAK_PLANKS,
            Blocks.OAK_LOG,
            Blocks.OAK_DOOR,
            Blocks.OAK_PLANKS,
            Blocks.OAK_LOG,
            Blocks.COBBLESTONE,
            Blocks.COBBLESTONE_STAIRS,
            Blocks.OAK_FENCE,
            Blocks.OAK_SLAB,
            Blocks.GREEN_CARPET,
            Blocks.GREEN_BED,
            Blocks.OAK_PLANKS,
            Blocks.OAK_TRAPDOOR,
            Blocks.COBBLESTONE_WALL,
            Blocks.POTTED_POPPY,
            Blocks.DIRT_PATH,
            Blocks.COARSE_DIRT,
            Blocks.OAK_LEAVES,
            Blocks.SHORT_GRASS,
            List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS),
            List.of(),
            Accent.FLOWERS
    );
    private static final HutStyle TAIGA = new HutStyle(
            Blocks.DIRT,
            Blocks.PODZOL,
            Blocks.SPRUCE_PLANKS,
            Blocks.SPRUCE_LOG,
            Blocks.SPRUCE_DOOR,
            Blocks.SPRUCE_PLANKS,
            Blocks.SPRUCE_LOG,
            Blocks.COBBLESTONE,
            Blocks.COBBLESTONE_STAIRS,
            Blocks.SPRUCE_FENCE,
            Blocks.SPRUCE_SLAB,
            Blocks.RED_CARPET,
            Blocks.RED_BED,
            Blocks.SPRUCE_PLANKS,
            Blocks.SPRUCE_TRAPDOOR,
            Blocks.COBBLESTONE_WALL,
            Blocks.POTTED_FERN,
            Blocks.DIRT_PATH,
            Blocks.COARSE_DIRT,
            Blocks.SPRUCE_LEAVES,
            Blocks.FERN,
            List.of(Blocks.WHEAT, Blocks.POTATOES, Blocks.PUMPKIN_STEM),
            List.of(),
            Accent.FERNS
    );
    private static final HutStyle DARK_FOREST = new HutStyle(
            Blocks.DIRT,
            Blocks.GRASS_BLOCK,
            Blocks.DARK_OAK_PLANKS,
            Blocks.DARK_OAK_LOG,
            Blocks.DARK_OAK_DOOR,
            Blocks.DARK_OAK_PLANKS,
            Blocks.DARK_OAK_LOG,
            Blocks.STONE_BRICKS,
            Blocks.STONE_BRICK_STAIRS,
            Blocks.DARK_OAK_FENCE,
            Blocks.DARK_OAK_SLAB,
            Blocks.BROWN_CARPET,
            Blocks.BROWN_BED,
            Blocks.DARK_OAK_PLANKS,
            Blocks.DARK_OAK_TRAPDOOR,
            Blocks.STONE_BRICK_WALL,
            Blocks.POTTED_RED_MUSHROOM,
            Blocks.DIRT_PATH,
            Blocks.COARSE_DIRT,
            Blocks.DARK_OAK_LEAVES,
            Blocks.RED_MUSHROOM,
            List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS),
            List.of(),
            Accent.MUSHROOMS
    );
    private static final HutStyle CHERRY = new HutStyle(
            Blocks.DIRT,
            Blocks.GRASS_BLOCK,
            Blocks.CHERRY_PLANKS,
            Blocks.CHERRY_LOG,
            Blocks.CHERRY_DOOR,
            Blocks.CHERRY_PLANKS,
            Blocks.CHERRY_LOG,
            Blocks.BRICKS,
            Blocks.BRICK_STAIRS,
            Blocks.CHERRY_FENCE,
            Blocks.CHERRY_SLAB,
            Blocks.PINK_CARPET,
            Blocks.PINK_BED,
            Blocks.CHERRY_PLANKS,
            Blocks.CHERRY_TRAPDOOR,
            Blocks.BRICK_WALL,
            Blocks.POTTED_CHERRY_SAPLING,
            Blocks.DIRT_PATH,
            Blocks.COARSE_DIRT,
            Blocks.CHERRY_LEAVES,
            Blocks.PINK_PETALS,
            List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS),
            List.of(),
            Accent.PETALS
    );
    private static final HutStyle IGLOO = new HutStyle(
            Blocks.SNOW_BLOCK,
            Blocks.SNOW_BLOCK,
            Blocks.SPRUCE_PLANKS,
            Blocks.SPRUCE_LOG,
            Blocks.SPRUCE_DOOR,
            Blocks.SPRUCE_PLANKS,
            Blocks.SPRUCE_LOG,
            Blocks.STONE_BRICKS,
            Blocks.STONE_BRICK_STAIRS,
            Blocks.SPRUCE_FENCE,
            Blocks.SPRUCE_SLAB,
            Blocks.LIGHT_BLUE_CARPET,
            Blocks.LIGHT_BLUE_BED,
            Blocks.SPRUCE_PLANKS,
            Blocks.SPRUCE_TRAPDOOR,
            Blocks.STONE_BRICK_WALL,
            Blocks.POTTED_SPRUCE_SAPLING,
            Blocks.SNOW_BLOCK,
            Blocks.SNOW_BLOCK,
            Blocks.SPRUCE_LEAVES,
            Blocks.AIR,
            List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES),
            List.of(),
            Accent.SNOW
    );
    private static final HutStyle DESERT = new HutStyle(
            Blocks.SANDSTONE,
            Blocks.SAND,
            Blocks.SMOOTH_SANDSTONE,
            Blocks.CUT_SANDSTONE,
            Blocks.BIRCH_DOOR,
            Blocks.SMOOTH_SANDSTONE,
            Blocks.BIRCH_LOG,
            Blocks.SANDSTONE,
            Blocks.SANDSTONE_STAIRS,
            Blocks.BIRCH_FENCE,
            Blocks.BIRCH_SLAB,
            Blocks.YELLOW_CARPET,
            Blocks.YELLOW_BED,
            Blocks.BIRCH_PLANKS,
            Blocks.BIRCH_TRAPDOOR,
            Blocks.SANDSTONE_WALL,
            Blocks.POTTED_DEAD_BUSH,
            Blocks.SAND,
            Blocks.SANDSTONE,
            Blocks.AIR,
            Blocks.DEAD_BUSH,
            List.of(Blocks.WHEAT, Blocks.BEETROOTS, Blocks.MELON_STEM),
            List.of(),
            Accent.CACTUS
    );
    private static final HutStyle SAVANNA = new HutStyle(
            Blocks.PACKED_MUD,
            Blocks.COARSE_DIRT,
            Blocks.ACACIA_PLANKS,
            Blocks.ACACIA_LOG,
            Blocks.ACACIA_DOOR,
            Blocks.ACACIA_PLANKS,
            Blocks.ACACIA_LOG,
            Blocks.BRICKS,
            Blocks.BRICK_STAIRS,
            Blocks.ACACIA_FENCE,
            Blocks.ACACIA_SLAB,
            Blocks.ORANGE_CARPET,
            Blocks.ORANGE_BED,
            Blocks.ACACIA_PLANKS,
            Blocks.ACACIA_TRAPDOOR,
            Blocks.BRICK_WALL,
            Blocks.POTTED_ACACIA_SAPLING,
            Blocks.DIRT_PATH,
            Blocks.COARSE_DIRT,
            Blocks.ACACIA_LEAVES,
            Blocks.SHORT_GRASS,
            List.of(Blocks.WHEAT, Blocks.MELON_STEM),
            List.of(),
            Accent.HAY
    );
    private static final HutStyle SWAMP = new HutStyle(
            Blocks.MUD,
            Blocks.GRASS_BLOCK,
            Blocks.MANGROVE_PLANKS,
            Blocks.MANGROVE_LOG,
            Blocks.MANGROVE_DOOR,
            Blocks.MUD_BRICKS,
            Blocks.MANGROVE_LOG,
            Blocks.MUD_BRICKS,
            Blocks.MUD_BRICK_STAIRS,
            Blocks.MANGROVE_FENCE,
            Blocks.MANGROVE_SLAB,
            Blocks.PURPLE_CARPET,
            Blocks.PURPLE_BED,
            Blocks.MANGROVE_PLANKS,
            Blocks.MANGROVE_TRAPDOOR,
            Blocks.MUD_BRICK_WALL,
            Blocks.POTTED_BLUE_ORCHID,
            Blocks.DIRT_PATH,
            Blocks.MUD,
            Blocks.MANGROVE_LEAVES,
            Blocks.MOSS_CARPET,
            List.of(Blocks.RED_MUSHROOM, Blocks.SUGAR_CANE),
            List.of(),
            Accent.SWAMP
    );
    private static final HutStyle JUNGLE = new HutStyle(
            Blocks.DIRT,
            Blocks.MOSS_BLOCK,
            Blocks.JUNGLE_PLANKS,
            Blocks.JUNGLE_LOG,
            Blocks.JUNGLE_DOOR,
            Blocks.JUNGLE_PLANKS,
            Blocks.JUNGLE_LOG,
            Blocks.MOSSY_COBBLESTONE,
            Blocks.MOSSY_COBBLESTONE_STAIRS,
            Blocks.JUNGLE_FENCE,
            Blocks.JUNGLE_SLAB,
            Blocks.LIME_CARPET,
            Blocks.LIME_BED,
            Blocks.JUNGLE_PLANKS,
            Blocks.JUNGLE_TRAPDOOR,
            Blocks.MOSSY_COBBLESTONE_WALL,
            Blocks.POTTED_JUNGLE_SAPLING,
            Blocks.DIRT_PATH,
            Blocks.COARSE_DIRT,
            Blocks.JUNGLE_LEAVES,
            Blocks.SHORT_GRASS,
            List.of(Blocks.MELON_STEM),
            List.of(),
            Accent.JUNGLE
    );
    private static final HutStyle BADLANDS = new HutStyle(
            Blocks.TERRACOTTA,
            Blocks.RED_SAND,
            Blocks.DARK_OAK_PLANKS,
            Blocks.DARK_OAK_LOG,
            Blocks.DARK_OAK_DOOR,
            Blocks.DARK_OAK_PLANKS,
            Blocks.DARK_OAK_LOG,
            Blocks.RED_SANDSTONE,
            Blocks.RED_SANDSTONE_STAIRS,
            Blocks.DARK_OAK_FENCE,
            Blocks.DARK_OAK_SLAB,
            Blocks.WHITE_CARPET,
            Blocks.WHITE_BED,
            Blocks.DARK_OAK_PLANKS,
            Blocks.DARK_OAK_TRAPDOOR,
            Blocks.RED_SANDSTONE_WALL,
            Blocks.POTTED_CACTUS,
            Blocks.COARSE_DIRT,
            Blocks.TERRACOTTA,
            Blocks.AIR,
            Blocks.DEAD_BUSH,
            List.of(),
            List.of(
                    Blocks.TERRACOTTA,
                    Blocks.ORANGE_TERRACOTTA,
                    Blocks.TERRACOTTA,
                    Blocks.TERRACOTTA,
                    Blocks.YELLOW_TERRACOTTA,
                    Blocks.ORANGE_TERRACOTTA,
                    Blocks.TERRACOTTA,
                    Blocks.BROWN_TERRACOTTA,
                    Blocks.BROWN_TERRACOTTA,
                    Blocks.TERRACOTTA,
                    Blocks.RED_TERRACOTTA,
                    Blocks.ORANGE_TERRACOTTA,
                    Blocks.TERRACOTTA,
                    Blocks.LIGHT_GRAY_TERRACOTTA,
                    Blocks.WHITE_TERRACOTTA,
                    Blocks.LIGHT_GRAY_TERRACOTTA
            ),
            Accent.BADLANDS
    );
    private static final HutStyle PALE_GARDEN = new HutStyle(
            Blocks.DIRT,
            Blocks.PALE_MOSS_BLOCK,
            Blocks.PALE_OAK_PLANKS,
            Blocks.PALE_OAK_LOG,
            Blocks.PALE_OAK_DOOR,
            Blocks.PALE_OAK_PLANKS,
            Blocks.PALE_OAK_LOG,
            Blocks.RESIN_BRICKS,
            Blocks.RESIN_BRICK_STAIRS,
            Blocks.PALE_OAK_FENCE,
            Blocks.PALE_OAK_SLAB,
            Blocks.LIGHT_GRAY_CARPET,
            Blocks.LIGHT_GRAY_BED,
            Blocks.PALE_OAK_PLANKS,
            Blocks.PALE_OAK_TRAPDOOR,
            Blocks.RESIN_BRICK_WALL,
            Blocks.POTTED_PALE_OAK_SAPLING,
            Blocks.DIRT_PATH,
            Blocks.PALE_MOSS_BLOCK,
            Blocks.PALE_OAK_LEAVES,
            Blocks.PALE_MOSS_CARPET,
            List.of(Blocks.PUMPKIN_STEM, Blocks.POTATOES, Blocks.BEETROOTS),
            List.of(),
            Accent.PALE_GARDEN
    );
    private static final TagKey<Biome> SWAMP_STYLE = styleTag("swamp");
    private static final TagKey<Biome> JUNGLE_STYLE = styleTag("jungle");
    private static final TagKey<Biome> BADLANDS_STYLE = styleTag("badlands");
    private static final TagKey<Biome> PALE_GARDEN_STYLE = styleTag("pale_garden");

    private static TagKey<Biome> styleTag(String name) {
        return TagKey.of(RegistryKeys.BIOME, Identifier.of(HermitHuts.MOD_ID, "style/" + name));
    }

    public Block shellAt(int y) {
        return this.bands.isEmpty() ? this.shell : this.bands.get(Math.floorMod(y, this.bands.size()));
    }

    public static HutStyle at(RegistryEntry<Biome> biome, BlockPos pos, int seaLevel) {
        boolean snowy = biome.isIn(BiomeTags.VILLAGE_SNOWY_HAS_STRUCTURE)
                || biome.value().getPrecipitation(pos, seaLevel) == Biome.Precipitation.SNOW;

        if (snowy) {
            return IGLOO;
        }

        if (biome.isIn(BiomeTags.VILLAGE_DESERT_HAS_STRUCTURE)) {
            return DESERT;
        }

        if (biome.isIn(BiomeTags.VILLAGE_SAVANNA_HAS_STRUCTURE) || biome.isIn(BiomeTags.IS_SAVANNA)) {
            return SAVANNA;
        }

        if (biome.matchesKey(BiomeKeys.DARK_FOREST)) {
            return DARK_FOREST;
        }

        if (biome.matchesKey(BiomeKeys.CHERRY_GROVE)) {
            return CHERRY;
        }

        if (biome.isIn(PALE_GARDEN_STYLE)) {
            return PALE_GARDEN;
        }

        if (biome.isIn(BiomeTags.VILLAGE_TAIGA_HAS_STRUCTURE) || biome.isIn(BiomeTags.IS_TAIGA)) {
            return TAIGA;
        }

        boolean swamp = biome.matchesKey(BiomeKeys.SWAMP) || biome.matchesKey(BiomeKeys.MANGROVE_SWAMP);

        if (swamp || biome.isIn(SWAMP_STYLE)) {
            return SWAMP;
        }

        if (biome.isIn(BiomeTags.IS_JUNGLE) || biome.isIn(JUNGLE_STYLE)) {
            return JUNGLE;
        }

        if (biome.isIn(BiomeTags.IS_BADLANDS) || biome.isIn(BADLANDS_STYLE)) {
            return BADLANDS;
        }

        return MOUND;
    }
}
