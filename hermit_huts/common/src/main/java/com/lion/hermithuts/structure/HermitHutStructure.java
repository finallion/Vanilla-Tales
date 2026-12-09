package com.lion.hermithuts.structure;

import com.lion.hermithuts.config.HermitHutsConfig;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Arrays;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Optional;

public class HermitHutStructure extends Structure {
    public static final MapCodec<HermitHutStructure> CODEC = simpleCodec(HermitHutStructure::new);
    private static final int MAX_SLOPE = 3;
    private static final int FRONT_CORNERS = 2;

    public HermitHutStructure(Structure.StructureSettings config) {
        super(config);
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        if (!HermitHutsConfig.get().enabled) {
            return Optional.empty();
        }

        if (!isValidBiome(context)) {
            return Optional.empty();
        }

        int startX = context.chunkPos().getMinBlockX();
        int startZ = context.chunkPos().getMinBlockZ();
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(context.random());

        if (!isSiteSuitable(context, new HermitHutPiece(startX, startZ, facing))) {
            return Optional.empty();
        }

        return onTopOfChunkCenter(
                context,
                Heightmap.Types.WORLD_SURFACE_WG,
                collector -> collector.addPiece(new HermitHutPiece(startX, startZ, facing))
        );
    }

    @Override
    public StructureType<?> type() {
        return HermitHutStructures.STRUCTURE_TYPE;
    }

    /// Runs the vanilla biome test early to skip the terrain scan.
    private static boolean isValidBiome(Structure.GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int y = context.chunkGenerator().getFirstOccupiedHeight(
                x,
                z,
                Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(),
                context.randomState()
        );
        return context.validBiome().test(context.chunkGenerator().getBiomeSource().getNoiseBiome(
                QuartPos.fromBlock(x),
                QuartPos.fromBlock(y),
                QuartPos.fromBlock(z),
                context.randomState().sampler()
        ));
    }

    private static boolean isSiteSuitable(Structure.GenerationContext context, HermitHutPiece piece) {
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

    private static int surfaceTop(Structure.GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(
                x,
                z,
                Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(),
                context.randomState()
        );
    }

    private static boolean isLiquidBelow(Structure.GenerationContext context, int x, int z, int top) {
        return !context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState())
                .getBlock(top - 1).getFluidState().isEmpty();
    }
}
