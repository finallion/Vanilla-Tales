package com.lion.hermithuts.structure;

import com.lion.hermithuts.HermitHuts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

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
            Blocks.CARPET.green(),
            Blocks.BED.green(),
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
            Blocks.CARPET.red(),
            Blocks.BED.red(),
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
            Blocks.CARPET.brown(),
            Blocks.BED.brown(),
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
            Blocks.CARPET.pink(),
            Blocks.BED.pink(),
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
            Blocks.CARPET.lightBlue(),
            Blocks.BED.lightBlue(),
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
            Blocks.CARPET.yellow(),
            Blocks.BED.yellow(),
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
            Blocks.CARPET.orange(),
            Blocks.BED.orange(),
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
            Blocks.CARPET.purple(),
            Blocks.BED.purple(),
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
            Blocks.CARPET.lime(),
            Blocks.BED.lime(),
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
            Blocks.CARPET.white(),
            Blocks.BED.white(),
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
                    Blocks.DYED_TERRACOTTA.orange(),
                    Blocks.TERRACOTTA,
                    Blocks.TERRACOTTA,
                    Blocks.DYED_TERRACOTTA.yellow(),
                    Blocks.DYED_TERRACOTTA.orange(),
                    Blocks.TERRACOTTA,
                    Blocks.DYED_TERRACOTTA.brown(),
                    Blocks.DYED_TERRACOTTA.brown(),
                    Blocks.TERRACOTTA,
                    Blocks.DYED_TERRACOTTA.red(),
                    Blocks.DYED_TERRACOTTA.orange(),
                    Blocks.TERRACOTTA,
                    Blocks.DYED_TERRACOTTA.lightGray(),
                    Blocks.DYED_TERRACOTTA.white(),
                    Blocks.DYED_TERRACOTTA.lightGray()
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
            Blocks.CARPET.lightGray(),
            Blocks.BED.lightGray(),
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
        return TagKey.create(Registries.BIOME, Identifier.fromNamespaceAndPath(HermitHuts.MOD_ID, "style/" + name));
    }

    public Block shellAt(int y) {
        return this.bands.isEmpty() ? this.shell : this.bands.get(Math.floorMod(y, this.bands.size()));
    }

    public static HutStyle at(Holder<Biome> biome, BlockPos pos, int seaLevel) {
        boolean snowy = biome.is(BiomeTags.HAS_VILLAGE_SNOWY)
                || biome.value().getPrecipitationAt(pos, seaLevel) == Biome.Precipitation.SNOW;

        if (snowy) {
            return IGLOO;
        }

        if (biome.is(BiomeTags.HAS_VILLAGE_DESERT)) {
            return DESERT;
        }

        if (biome.is(BiomeTags.HAS_VILLAGE_SAVANNA) || biome.is(BiomeTags.IS_SAVANNA)) {
            return SAVANNA;
        }

        if (biome.is(Biomes.DARK_FOREST)) {
            return DARK_FOREST;
        }

        if (biome.is(Biomes.CHERRY_GROVE)) {
            return CHERRY;
        }

        if (biome.is(PALE_GARDEN_STYLE)) {
            return PALE_GARDEN;
        }

        if (biome.is(BiomeTags.HAS_VILLAGE_TAIGA) || biome.is(BiomeTags.IS_TAIGA)) {
            return TAIGA;
        }

        boolean swamp = biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP);

        if (swamp || biome.is(SWAMP_STYLE)) {
            return SWAMP;
        }

        if (biome.is(BiomeTags.IS_JUNGLE) || biome.is(JUNGLE_STYLE)) {
            return JUNGLE;
        }

        if (biome.is(BiomeTags.IS_BADLANDS) || biome.is(BADLANDS_STYLE)) {
            return BADLANDS;
        }

        return MOUND;
    }
}
