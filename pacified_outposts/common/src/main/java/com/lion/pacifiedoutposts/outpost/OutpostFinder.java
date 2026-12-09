package com.lion.pacifiedoutposts.outpost;

import com.lion.pacifiedoutposts.PacifiedOutposts;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class OutpostFinder {
    private static final TagKey<Structure> OUTPOSTS = TagKey.of(
            RegistryKeys.STRUCTURE,
            Identifier.of(PacifiedOutposts.MOD_ID, "outposts")
    );

    private OutpostFinder() {}

    public static List<Outpost> outpostsNear(ServerWorld world, BlockPos center, int radius) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        Predicate<Structure> isOutpost = structure -> structures.getEntry(structure).isIn(OUTPOSTS);
        Map<Long, Outpost> found = new LinkedHashMap<>();
        int minChunkX = (center.getX() - radius) >> 4;
        int maxChunkX = (center.getX() + radius) >> 4;
        int minChunkZ = (center.getZ() - radius) >> 4;
        int maxChunkZ = (center.getZ() + radius) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (world.getChunkManager().getWorldChunk(chunkX, chunkZ) == null) {
                    continue;
                }

                for (StructureStart start : world.getStructureAccessor()
                        .getStructureStarts(new ChunkPos(chunkX, chunkZ), isOutpost)) {
                    Outpost outpost = Outpost.of(start);

                    if (horizontalDistanceSq(outpost.box(), center) <= (long) radius * radius) {
                        found.putIfAbsent(outpost.key(), outpost);
                    }
                }
            }
        }
        return List.copyOf(found.values());
    }

    @Nullable
    public static Outpost nearest(ServerWorld world, BlockPos center, int radius) {
        Outpost best = null;
        long bestDistance = Long.MAX_VALUE;
        for (Outpost outpost : outpostsNear(world, center, radius)) {
            long distance = horizontalDistanceSq(outpost.box(), center);

            if (distance < bestDistance) {
                bestDistance = distance;
                best = outpost;
            }
        }
        return best;
    }

    private static long horizontalDistanceSq(BlockBox box, BlockPos pos) {
        long dx = Math.max(Math.max(box.getMinX() - pos.getX(), 0), pos.getX() - box.getMaxX());
        long dz = Math.max(Math.max(box.getMinZ() - pos.getZ(), 0), pos.getZ() - box.getMaxZ());
        return dx * dx + dz * dz;
    }
}
