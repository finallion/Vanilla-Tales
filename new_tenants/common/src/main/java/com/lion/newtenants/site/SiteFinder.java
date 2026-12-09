package com.lion.newtenants.site;

import com.lion.newtenants.story.TenantStories;
import com.lion.newtenants.story.TenantStory;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SiteFinder {
    private SiteFinder() {}

    public static List<Site> near(ServerLevel world, Vec3 pos, int range) {
        return near(world, pos, range, false);
    }

    /// With byBounds set, the range ends at the structure bounds, not at the tenant room.
    public static List<Site> near(ServerLevel world, Vec3 pos, int range, boolean byBounds) {
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        SiteState state = SiteState.get(world);
        ChunkPos center = ChunkPos.containing(BlockPos.containing(pos));
        int chunkRadius = range / 16 + 1;
        Set<Long> seen = new HashSet<>();
        List<Site> sites = new ArrayList<>();
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                if (!world.areEntitiesLoaded(ChunkPos.pack(center.x() + dx, center.z() + dz))) {
                    continue;
                }

                ChunkAccess chunk = world.getChunk(center.x() + dx, center.z() + dz, ChunkStatus.FULL, false);

                if (chunk == null) {
                    continue;
                }

                for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
                    Identifier id = structures.getKey(entry.getKey());
                    TenantStory story = TenantStories.forStructure(structures.wrapAsHolder(entry.getKey()));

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
    public static Site nearestByBounds(ServerLevel world, Vec3 pos, int range) {
        List<Site> sites = near(world, pos, range, true);
        return sites.isEmpty() ? null : sites.get(0);
    }

    public static Site withVariant(Site site, Variant variant) {
        BoundingBox focus = site.story().focus(site.world(), site.start(), variant);
        BoundingBox box = focus != null ? focus : site.bounds();
        return new Site(site.world(), site.key(), site.structureId(), site.story(), site.start(), box, site.bounds());
    }

    private static void collect(
            ServerLevel world,
            SiteState state,
            Identifier id,
            TenantStory story,
            Structure structure,
            LongSet startChunkKeys,
            Vec3 pos,
            int range,
            boolean byBounds,
            Set<Long> seen,
            List<Site> sites
    ) {
        for (long startChunkKey : startChunkKeys) {
            if (!world.areEntitiesLoaded(startChunkKey) || !seen.add(startChunkKey)) {
                continue;
            }

            ChunkPos startPos = ChunkPos.unpack(startChunkKey);
            ChunkAccess startChunk = world.getChunk(startPos.x(), startPos.z(), ChunkStatus.FULL, false);

            if (startChunk == null) {
                continue;
            }

            StructureStart start = startChunk.getStartForStructure(structure);

            if (start == null || !start.isValid()) {
                continue;
            }

            BoundingBox bounds = BoundingBox.encapsulatingBoxes(start.getPieces().stream()
                    .map(StructurePiece::getBoundingBox)
                    .toList())
                    .orElseGet(start::getBoundingBox);

            if (distanceSq(bounds, pos) > range * range) {
                continue;
            }

            SiteRecord record = state.peek(startChunkKey);
            BoundingBox box;

            if (record != null && record.box != null) {
                box = record.box;
            } else {
                Variant variant = record != null ? record.variant : SiteManager.roll(world, startChunkKey, story, start);
                BoundingBox focus = story.focus(world, start, variant);
                box = focus != null ? focus : bounds;
            }

            if (!byBounds && distanceSq(box, pos) > range * range) {
                continue;
            }

            sites.add(new Site(world, startChunkKey, id, story, start, box, bounds));
        }
    }

    static double distanceSq(BoundingBox box, Vec3 pos) {
        double x = Mth.clamp(pos.x, box.minX(), box.maxX());
        double y = Mth.clamp(pos.y, box.minY(), box.maxY());
        double z = Mth.clamp(pos.z, box.minZ(), box.maxZ());
        return pos.distanceToSqr(x, y, z);
    }
}
