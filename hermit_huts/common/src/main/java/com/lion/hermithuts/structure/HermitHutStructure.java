package com.lion.hermithuts.structure;

import com.lion.hermithuts.config.HermitHutsConfig;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.StructureType;

import java.util.Arrays;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Optional;

public class HermitHutStructure extends Structure {
    public static final MapCodec<HermitHutStructure> CODEC = createCodec(HermitHutStructure::new);
    private static final int MAX_SLOPE = 3;
    private static final int FRONT_CORNERS = 2;

    public HermitHutStructure(Structure.Config config) {
        super(config);
    }

    @Override
    public Optional<Structure.StructurePosition> getStructurePosition(Structure.Context context) {
        if (!HermitHutsConfig.get().enabled) {
            return Optional.empty();
        }

        if (!isBiomeValid(context)) {
            return Optional.empty();
        }

        int startX = context.chunkPos().getStartX();
        int startZ = context.chunkPos().getStartZ();
        Direction facing = Direction.Type.HORIZONTAL.random(context.random());

        if (!isSiteSuitable(context, new HermitHutPiece(startX, startZ, facing))) {
            return Optional.empty();
        }

        return getStructurePosition(
                context,
                Heightmap.Type.WORLD_SURFACE_WG,
                collector -> collector.addPiece(new HermitHutPiece(startX, startZ, facing))
        );
    }

    @Override
    public StructureType<?> getType() {
        return HermitHutStructures.STRUCTURE_TYPE;
    }

    /// Runs the vanilla biome test early to skip the terrain scan.
    private static boolean isBiomeValid(Structure.Context context) {
        int x = context.chunkPos().getCenterX();
        int z = context.chunkPos().getCenterZ();
        int y = context.chunkGenerator().getHeightInGround(
                x,
                z,
                Heightmap.Type.WORLD_SURFACE_WG,
                context.world(),
                context.noiseConfig()
        );
        return context.biomePredicate().test(context.chunkGenerator().getBiomeSource().getBiome(
                BiomeCoords.fromBlock(x),
                BiomeCoords.fromBlock(y),
                BiomeCoords.fromBlock(z),
                context.noiseConfig().getMultiNoiseSampler()
        ));
    }

    private static boolean isSiteSuitable(Structure.Context context, HermitHutPiece piece) {
        List<BlockPos> corners = piece.corners();
        int[] tops = corners.stream()
                .mapToInt(corner -> surfaceTop(context, corner.getX(), corner.getZ()))
                .toArray();
        IntSummaryStatistics heights = Arrays.stream(tops).summaryStatistics();

        if (heights.getMax() - heights.getMin() > MAX_SLOPE) {
            return false;
        }

        int floorY = (int) heights.getAverage();
        for (int i = 0; i < FRONT_CORNERS; i++) {
            if (tops[i] > floorY + 1) {
                return false;
            }
        }
        for (int i = 0; i < corners.size(); i++) {
            BlockPos corner = corners.get(i);

            if (isLiquidBelow(context, corner.getX(), corner.getZ(), tops[i])) {
                return false;
            }
        }
        return true;
    }

    private static int surfaceTop(Structure.Context context, int x, int z) {
        return context.chunkGenerator().getHeight(
                x,
                z,
                Heightmap.Type.WORLD_SURFACE_WG,
                context.world(),
                context.noiseConfig()
        );
    }

    private static boolean isLiquidBelow(Structure.Context context, int x, int z, int top) {
        return !context.chunkGenerator().getColumnSample(x, z, context.world(), context.noiseConfig())
                .getState(top - 1).getFluidState().isEmpty();
    }
}
