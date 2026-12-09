package com.lion.newtenants.site;

import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SiteFinder {
    private SiteFinder() {}

    public static List<Site> near(ServerWorld world, Vec3d pos, int range) {
        return near(world, pos, range, false);
    }

    /// With byBounds set, the range ends at the structure bounds, not at the tenant room.
    public static List<Site> near(ServerWorld world, Vec3d pos, int range, boolean byBounds) {
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        SiteState state = SiteState.get(world);
        ChunkPos center = new ChunkPos(BlockPos.ofFloored(pos));
        int chunkRadius = range / 16 + 1;
        Set<Long> seen = new HashSet<>();
        List<Site> sites = new ArrayList<>();
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                if (!world.isChunkLoaded(ChunkPos.toLong(center.x + dx, center.z + dz))) {
                    continue;
                }

                Chunk chunk = world.getChunk(center.x + dx, center.z + dz, ChunkStatus.FULL, false);

                if (chunk == null) {
                    continue;
                }

                for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
                    Identifier id = structures.getId(entry.getKey());
                    TenantStory story = TenantStories.forStructure(structures.getEntry(entry.getKey()));

                    if (id == null || story == null) {
                        continue;
                    }

                    collect(world, state, id, story, entry.getKey(), entry.getValue(), pos, range, byBounds, seen, sites);
                }
            }
        }
        sites.sort(Comparator.comparingDouble(site -> distanceSq(byBounds ? site.bounds() : site.box(), pos)));
        return sites;
    }

    @Nullable
    public static Site nearestByBounds(ServerWorld world, Vec3d pos, int range) {
        List<Site> sites = near(world, pos, range, true);
        return sites.isEmpty() ? null : sites.get(0);
    }

    public static Site withVariant(Site site, Variant variant) {
        BlockBox focus = site.story().focus(site.world(), site.start(), variant);
        BlockBox box = focus != null ? focus : site.bounds();
        return new Site(site.world(), site.key(), site.structureId(), site.story(), site.start(), box, site.bounds());
    }

    private static void collect(
            ServerWorld world,
            SiteState state,
            Identifier id,
            TenantStory story,
            Structure structure,
            LongSet startChunkKeys,
            Vec3d pos,
            int range,
            boolean byBounds,
            Set<Long> seen,
            List<Site> sites
    ) {
        for (long startChunkKey : startChunkKeys) {
            if (!world.isChunkLoaded(startChunkKey) || !seen.add(startChunkKey)) {
                continue;
            }

            ChunkPos startPos = new ChunkPos(startChunkKey);
            Chunk startChunk = world.getChunk(startPos.x, startPos.z, ChunkStatus.FULL, false);

            if (startChunk == null) {
                continue;
            }

            StructureStart start = startChunk.getStructureStart(structure);

            if (start == null || !start.hasChildren()) {
                continue;
            }

            BlockBox bounds = BlockBox.encompass(start.getChildren().stream()
                    .map(StructurePiece::getBoundingBox)
                    .toList())
                    .orElseGet(start::getBoundingBox);

            if (distanceSq(bounds, pos) > range * range) {
                continue;
            }

            SiteRecord record = state.peek(startChunkKey);
            BlockBox box;

            if (record != null && record.box != null) {
                box = record.box;
            } else {
                Variant variant = record != null ? record.variant : SiteManager.roll(world, startChunkKey, story, start);
                BlockBox focus = story.focus(world, start, variant);
                box = focus != null ? focus : bounds;
            }

            if (!byBounds && distanceSq(box, pos) > range * range) {
                continue;
            }

            sites.add(new Site(world, startChunkKey, id, story, start, box, bounds));
        }
    }

    static double distanceSq(BlockBox box, Vec3d pos) {
        double x = MathHelper.clamp(pos.x, box.getMinX(), box.getMaxX());
        double y = MathHelper.clamp(pos.y, box.getMinY(), box.getMaxY());
        double z = MathHelper.clamp(pos.z, box.getMinZ(), box.getMaxZ());
        return pos.squaredDistanceTo(x, y, z);
    }
}
