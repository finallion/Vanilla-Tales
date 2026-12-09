package com.lion.pacifiedoutposts.outpost;

import com.lion.pacifiedoutposts.PacifiedOutposts;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

public final class OutpostFinder {
    private static final TagKey<Structure> OUTPOSTS = TagKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(PacifiedOutposts.MOD_ID, "outposts")
    );

    private OutpostFinder() {}

    public static List<Outpost> outpostsNear(ServerLevel world, BlockPos center, int radius) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Predicate<Structure> isOutpost = structure -> structures.wrapAsHolder(structure).is(OUTPOSTS);
        Map<Long, Outpost> found = new LinkedHashMap<>();
        int minChunkX = (center.getX() - radius) >> 4;
        int maxChunkX = (center.getX() + radius) >> 4;
        int minChunkZ = (center.getZ() - radius) >> 4;
        int maxChunkZ = (center.getZ() + radius) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (world.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    continue;
                }

                for (StructureStart start : world.structureManager()
                        .startsForStructure(new ChunkPos(chunkX, chunkZ), isOutpost)) {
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
    public static Outpost nearest(ServerLevel world, BlockPos center, int radius) {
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

    private static long horizontalDistanceSq(BoundingBox box, BlockPos pos) {
        long dx = Math.max(Math.max(box.minX() - pos.getX(), 0), pos.getX() - box.maxX());
        long dz = Math.max(Math.max(box.minZ() - pos.getZ(), 0), pos.getZ() - box.maxZ());
        return dx * dx + dz * dz;
    }
}
