package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.config.WayfarersLandmarksConfig;
import com.lion.wayfarerslandmarks.integration.GhostCrewsBridge;
import com.lion.wayfarerslandmarks.integration.OccupiedVillagesBridge;
import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.platform.NetworkSender;
import com.lion.wayfarerslandmarks.state.LandmarkVisitState;
import com.lion.wayfarerslandmarks.util.ReadableNames;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.structure.StructureStart;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

/// Keeps one pinned site per player. Entering a site sends its line; the first visit also sends the intro.
/// While the player stays inside, changed hint counts go out as updates. Leaving sends one leave message.
public final class LandmarkManager {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int GROWTH_HORIZONTAL = 4;
    private static final int GROWTH_VERTICAL = 2;
    private static final Identifier DROWNED_ID = Identifier.of("minecraft", "drowned");
    private static final int DESERT_TEMPLE_DEPTH = 14;

    /// Per-world, never saved. Lets a Carpet "/tick freeze" stop this check instead of running every tick.
    private static final Map<ServerWorld, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    private static final Map<UUID, Pinned> PINNED = new HashMap<>();

    /// Session-only. Blocks a site from re-pinning through the grown buffer alone after a leave.
    private static final Map<UUID, String> LAST_LEFT_KEY = new HashMap<>();

    private record Pinned(String key, Identifier id, Text title, Text subtitle, List<Hint> hints) {}

    private LandmarkManager() {}

    public static void tick(ServerWorld world) {
        long time = world.getTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);
        if (lastTime != null && lastTime == time) return;
        if (time % CHECK_INTERVAL_TICKS != 0) return;
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.isSpectator()) checkPlayer(world, structures, player);
        }
    }

    private static void checkPlayer(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player) {
        ChunkPos chunkPos = player.getChunkPos();
        Chunk chunk = world.getChunkManager().isChunkLoaded(chunkPos.x, chunkPos.z)
                ? world.getChunk(chunkPos.x, chunkPos.z, ChunkStatus.FULL, false)
                : null;
        if (chunk == null) {
            // Containment is not confirmed yet, most often right after a teleport; treat as outside for now.
            leave(player);
            return;
        }
        BlockPos pos = player.getBlockPos();
        List<LandmarkSite> sites = sitesAround(world, structures, chunk, pos);
        LandmarkSite chosen = choose(world, player, sites, pos);
        if (chosen == null) {
            leave(player);
            return;
        }
        Pinned pinned = PINNED.get(player.getUuid());
        if (pinned != null && pinned.key().equals(chosen.key())) {
            refresh(world, player, chosen, pinned);
        } else {
            enter(world, structures, player, chosen, pinned);
        }
    }

    private static List<LandmarkSite> sitesAround(ServerWorld world, Registry<Structure> structures, Chunk chunk, BlockPos pos) {
        List<LandmarkSite> sites = new ArrayList<>();
        for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
            Structure structure = entry.getKey();
            if (!structures.getEntry(structure).isIn(LandmarkTags.TITLED)) continue;
            StructureStart start = resolveStartContaining(world, structure, entry.getValue(), pos);
            if (start == null) continue;
            Identifier structureId = structures.getId(structure);
            if (structureId == null) continue;
            List<BlockBox> boxes = start.getChildren().stream().map(LandmarkManager::pieceBox).toList();
            BlockBox bounds = BlockBox.encompass(boxes).orElseGet(start::getBoundingBox);
            String key = keyFor(world, structureId, start.getPos().x, start.getPos().z);
            sites.add(new LandmarkSite(structureId, key, boxes, bounds, structure, start));
        }
        BlockPos well = DesertWells.find(world, pos);
        if (well != null) {
            BlockBox bounds = DesertWells.bounds(well);
            if (containsGrown(bounds, pos)) {
                String key = world.getRegistryKey().getValue() + "|" + DesertWells.ID + "@" + well.asLong();
                sites.add(new LandmarkSite(DesertWells.ID, key, List.of(bounds), bounds, null, null));
            }
        }
        sites.sort(Comparator.comparing((LandmarkSite site) -> !containsTight(site, pos))
                .thenComparingLong(site -> volume(site.bounds()))
                .thenComparing(LandmarkSite::key));
        return sites;
    }

    private static long volume(BlockBox box) {
        return (long) box.getBlockCountX() * box.getBlockCountY() * box.getBlockCountZ();
    }

    /// The desert pyramid builds its treasure pit and its suspicious sand cellar below its own piece box.
    private static BlockBox pieceBox(StructurePiece piece) {
        BlockBox box = piece.getBoundingBox();
        if (piece.getType() != StructurePieceType.DESERT_TEMPLE) return box;
        return new BlockBox(box.getMinX(), box.getMinY() - DESERT_TEMPLE_DEPTH, box.getMinZ(),
                box.getMaxX(), box.getMaxY(), box.getMaxZ());
    }

    /// The pinned site wins while the player is still in it. Otherwise a site still owed its intro goes first.
    private static LandmarkSite choose(ServerWorld world, ServerPlayerEntity player, List<LandmarkSite> sites, BlockPos pos) {
        Pinned pinned = PINNED.get(player.getUuid());
        if (pinned != null) {
            for (LandmarkSite site : sites) {
                if (site.key().equals(pinned.key())) return site;
            }
        }
        String lastLeft = LAST_LEFT_KEY.get(player.getUuid());
        LandmarkSite chosen = null;
        for (LandmarkSite site : sites) {
            if (site.key().equals(lastLeft) && !containsTight(site, pos)) continue;
            if (chosen == null) chosen = site;
            if (introDue(world, player, site)) return site;
        }
        return chosen;
    }

    private static boolean introDue(ServerWorld world, ServerPlayerEntity player, LandmarkSite site) {
        long cooldownTicks = WayfarersLandmarksConfig.get().showAgainAfterMinutes * 60L * 20L;
        return LandmarkVisitState.get(world).shouldShow(site.key(), player.getUuid(), world.getTime(), cooldownTicks);
    }

    private static String keyFor(ServerWorld world, Identifier structureId, int startChunkX, int startChunkZ) {
        return world.getRegistryKey().getValue() + "|" + structureId + "@" + ChunkPos.toLong(startChunkX, startChunkZ);
    }

    private static void enter(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player,
                              LandmarkSite site, Pinned previous) {
        if (previous != null) LAST_LEFT_KEY.put(player.getUuid(), previous.key());
        boolean intro = introDue(world, player, site);
        if (intro) LandmarkVisitState.get(world).recordVisit(site.key(), player.getUuid(), world.getTime());

        MutableText siteName = StructureNames.titleFor(site.id());
        if (isOccupiedVillage(world, structures, site)) {
            siteName = Text.translatableWithFallback("wayfarers_landmarks.occupied_village", "Occupied %s", siteName);
        }
        Text title = siteName;
        Text subtitle = Text.empty();
        if (site.structure() != null && site.start() != null
                && structures.getEntry(site.structure()).isIn(GhostCrewsBridge.WRECKS)) {
            ChunkPos startPos = site.start().getPos();
            String shipName = GhostCrewsBridge.shipName(world, ChunkPos.toLong(startPos.x, startPos.z));
            if (shipName != null) {
                title = Text.literal(shipName);
                subtitle = siteName;
            }
        }
        List<Hint> hints = hintsFor(world, site);
        PINNED.put(player.getUuid(), new Pinned(site.key(), site.id(), title, subtitle, hints));

        if (NetworkSender.canSend(player)) {
            LandmarkPayload.Kind kind = intro ? LandmarkPayload.Kind.INTRO : LandmarkPayload.Kind.PINNED;
            NetworkSender.send(player, new LandmarkPayload(site.id(), title, subtitle, hints, kind));
        } else if (intro) {
            player.networkHandler.sendPacket(new TitleS2CPacket(title));
            player.networkHandler.sendPacket(new SubtitleS2CPacket(vanillaSubtitle(subtitle, hints)));
        }
    }

    private static void refresh(ServerWorld world, ServerPlayerEntity player, LandmarkSite site, Pinned pinned) {
        List<Hint> hints = hintsFor(world, site);
        if (hints.equals(pinned.hints())) return;
        PINNED.put(player.getUuid(), new Pinned(pinned.key(), pinned.id(), pinned.title(), pinned.subtitle(), hints));
        if (NetworkSender.canSend(player)) {
            NetworkSender.send(player, new LandmarkPayload(pinned.id(), pinned.title(), pinned.subtitle(), hints,
                    LandmarkPayload.Kind.UPDATE));
        }
    }

    private static void leave(ServerPlayerEntity player) {
        Pinned previous = PINNED.remove(player.getUuid());
        if (previous == null) return;
        LAST_LEFT_KEY.put(player.getUuid(), previous.key());
        if (NetworkSender.canSend(player)) NetworkSender.send(player, LandmarkPayload.leave(previous.id()));
    }

    /// Forces the player out of any pinned site at once, for a dimension change or respawn.
    public static void clearPin(ServerPlayerEntity player) {
        leave(player);
    }

    /// Drops a disconnected player's session state; the connection is gone, so no leave packet follows.
    public static void forgetPlayer(UUID playerId) {
        PINNED.remove(playerId);
        LAST_LEFT_KEY.remove(playerId);
    }

    private static StructureStart resolveStartContaining(ServerWorld world, Structure structure, LongSet startChunkKeys, BlockPos pos) {
        for (long startChunkKey : startChunkKeys) {
            ChunkPos startPos = new ChunkPos(startChunkKey);
            if (!world.getChunkManager().isChunkLoaded(startPos.x, startPos.z)) continue;
            Chunk startChunk = world.getChunk(startPos.x, startPos.z, ChunkStatus.FULL, false);
            if (startChunk == null) continue;
            StructureStart start = startChunk.getStructureStart(structure);
            if (start == null || !start.hasChildren()) continue;
            for (StructurePiece piece : start.getChildren()) {
                if (containsGrown(pieceBox(piece), pos)) return start;
            }
        }
        return null;
    }

    /// Counts a player as inside slightly outside the piece box, so the title fires before they fully step in.
    private static boolean containsGrown(BlockBox box, BlockPos pos) {
        return pos.getX() >= box.getMinX() - GROWTH_HORIZONTAL && pos.getX() <= box.getMaxX() + GROWTH_HORIZONTAL
                && pos.getY() >= box.getMinY() - GROWTH_VERTICAL && pos.getY() <= box.getMaxY() + GROWTH_VERTICAL
                && pos.getZ() >= box.getMinZ() - GROWTH_HORIZONTAL && pos.getZ() <= box.getMaxZ() + GROWTH_HORIZONTAL;
    }

    private static boolean containsTight(LandmarkSite site, BlockPos pos) {
        for (BlockBox box : site.boxes()) {
            if (box.contains(pos)) return true;
        }
        return false;
    }

    private static List<Hint> hintsFor(ServerWorld world, LandmarkSite site) {
        WayfarersLandmarksConfig config = WayfarersLandmarksConfig.get();
        LandmarkRecord record = LandmarkScanner.scan(world, site);
        Set<Identifier> monsters = new HashSet<>(record.monsterTypes);
        if (isGhostCrewWreck(world, site) || isOceanRuin(world, site)) monsters.add(DROWNED_ID);
        if (site.start() != null) monsters.addAll(OccupiedVillagesBridge.garrisonTypes(world, site.start().getPos().toLong()));
        List<Hint> hints = new ArrayList<>();
        int containers = record.lootPositions.size() + record.unlootedCarts.size() + record.lootedCarts.size();
        int unlooted = LandmarkScanner.countUnlooted(world, record) + record.unlootedCarts.size();

        if (config.lootHint && unlooted > 0) hints.add(new Hint(HintType.LOOT, unlooted, ""));
        if (config.lootedHint && containers > 0 && unlooted == 0) hints.add(new Hint(HintType.LOOTED, containers, ""));
        if (config.trapsHint && !record.trapPositions.isEmpty()) {
            hints.add(new Hint(HintType.TRAPS, LandmarkScanner.countTrapClusters(record), ""));
        }
        int spawners = LandmarkScanner.countPresent(world, record.spawnerPositions, state -> state.isOf(Blocks.SPAWNER));
        if (config.spawnersHint && spawners > 0) hints.add(new Hint(HintType.SPAWNERS, spawners, ""));
        if (config.biomeHint && record.biomeCategory != null) {
            hints.add(new Hint(HintType.BIOME, 0, record.biomeCategory));
        }
        // Counts the mob kinds the site can spawn, not how many hostiles currently stand around.
        if (config.monstersHint && !monsters.isEmpty()) {
            hints.add(new Hint(HintType.MONSTERS, monsters.size(), monsterNames(monsters)));
        }
        if (config.redstoneHint && !record.redstonePositions.isEmpty()) {
            hints.add(new Hint(HintType.REDSTONE, record.redstonePositions.size(), ""));
        }
        // Hidden is news only beside visible chests; in a buried site every chest is enclosed.
        int hiddenLoot = LandmarkScanner.countHiddenUnlooted(world, record);
        if (config.hiddenContainersHint && hiddenLoot > 0 && hiddenLoot < record.lootPositions.size()) {
            hints.add(new Hint(HintType.HIDDEN_CONTAINERS, hiddenLoot, ""));
        }
        int digSpots = LandmarkScanner.countPresent(world, record.archaeologyPositions,
                state -> state.isOf(Blocks.SUSPICIOUS_SAND) || state.isOf(Blocks.SUSPICIOUS_GRAVEL));
        if (config.archaeologyHint && digSpots > 0) hints.add(new Hint(HintType.ARCHAEOLOGY, digSpots, ""));
        return hints;
    }

    /// Ocean ruins place their drowned at generation, so no spawn rule or spawner names them.
    private static boolean isOceanRuin(ServerWorld world, LandmarkSite site) {
        return site.structure() != null
                && world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getEntry(site.structure()).isIn(StructureTags.OCEAN_RUIN);
    }

    /// Ghost Crews mans every wreck with drowned, which no spawner or structure spawn list shows.
    private static boolean isGhostCrewWreck(ServerWorld world, LandmarkSite site) {
        return site.structure() != null && GhostCrewsBridge.isLoaded()
                && world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getEntry(site.structure()).isIn(GhostCrewsBridge.WRECKS);
    }

    private static boolean isOccupiedVillage(ServerWorld world, Registry<Structure> structures, LandmarkSite site) {
        return site.structure() != null && site.start() != null
                && structures.getEntry(site.structure()).isIn(StructureTags.VILLAGE)
                && OccupiedVillagesBridge.isOccupied(world, site.start().getPos().toLong());
    }

    private static String monsterNames(Set<Identifier> monsters) {
        return monsters.stream()
                .map(id -> ReadableNames.titleCase(id.getPath()))
                .sorted()
                .collect(Collectors.joining(", "));
    }

    /// Vanilla clients get no icons, so their subtitle carries the hints as Unicode symbols the built-in font draws.
    private static Text vanillaSubtitle(Text subtitle, List<Hint> hints) {
        if (hints.isEmpty()) return subtitle;
        String symbols = hints.stream().map(LandmarkManager::symbolFor).collect(Collectors.joining(" "));
        String separator = subtitle.getString().isEmpty() ? "" : "  ";
        return subtitle.copy().append(separator).append(symbols);
    }

    private static String symbolFor(Hint hint) {
        return switch (hint.type()) {
            case LOOT -> "✦" + countSuffix(hint.count());
            case LOOTED -> "✔";
            case TRAPS -> "☠" + countSuffix(hint.count());
            case SPAWNERS -> "⚙" + countSuffix(hint.count());
            case BIOME -> BiomeCategoryNames.fallbackFor(hint.detail());
            case MONSTERS -> "⚔" + countSuffix(hint.count());
            case REDSTONE -> "⚡" + countSuffix(hint.count());
            case HIDDEN_CONTAINERS -> "?" + countSuffix(hint.count());
            case ARCHAEOLOGY -> "⛏" + countSuffix(hint.count());
        };
    }

    private static String countSuffix(int count) {
        return count > 0 ? String.valueOf(count) : "";
    }
}
