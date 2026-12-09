package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.config.WayfarersLandmarksConfig;
import com.lion.wayfarerslandmarks.integration.GhostCrewsBridge;
import com.lion.wayfarerslandmarks.integration.OccupiedVillagesBridge;
import com.lion.wayfarerslandmarks.integration.PacifiedOutpostsBridge;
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
import net.minecraft.server.network.ServerCommonNetworkHandler;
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

public final class LandmarkManager {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int RECOUNT_INTERVAL_TICKS = 60;
    private static final int LEAVE_GRACE_TICKS = 20;
    private static final Identifier DROWNED_ID = Identifier.of("minecraft", "drowned");
    private static final int DESERT_TEMPLE_DEPTH = 14;
    private static final int JUNGLE_TEMPLE_DEPTH = 4;

    /// A Carpet tick freeze stops this check. This map is not saved.
    private static final Map<ServerWorld, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    private static final Map<UUID, Pinned> PINNED = new HashMap<>();

    /// Not saved. Remembers the site a player left last.
    private static final Map<UUID, String> LAST_LEFT_KEY = new HashMap<>();

    /// Not saved. The tick a player first stood outside every piece of the pinned site.
    private static final Map<UUID, Long> OUTSIDE_SINCE = new HashMap<>();

    private record Pinned(
            String key,
            Identifier id,
            Text title,
            Text subtitle,
            List<Hint> hints,
            long lastRecountTick,
            LandmarkSite site
    ) {}

    private record Titles(Text title, Text subtitle) {}

    private LandmarkManager() {}

    public static void tick(ServerWorld world) {
        long time = world.getTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);

        if (lastTime != null && lastTime == time) {
            return;
        }

        if (time % CHECK_INTERVAL_TICKS != 0) {
            return;
        }

        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        for (ServerPlayerEntity player : world.getPlayers()) {
            checkPlayer(world, structures, player);
        }
    }

    private static void checkPlayer(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player) {
        ChunkPos chunkPos = player.getChunkPos();
        Chunk chunk = world.getChunkManager().getWorldChunk(chunkPos.x, chunkPos.z);

        if (chunk == null) {
            // A null chunk means unknown containment. Treat the player as outside.
            leave(player);
            return;
        }

        BlockPos pos = player.getBlockPos();
        List<LandmarkSite> sites = sitesAround(world, structures, chunk, pos);
        LandmarkSite chosen = choose(player, sites, pos);
        Pinned pinned = PINNED.get(player.getUuid());

        if (pinned != null && chosen != null && pinned.key().equals(chosen.key())) {
            OUTSIDE_SINCE.remove(player.getUuid());
            refresh(world, structures, player, chosen, pinned);
            return;
        }

        if (pinned != null && staysInside(world, player, pinned, pos) && (chosen == null || !containsTight(chosen, pos))) {
            refresh(world, structures, player, pinned.site(), pinned);
            return;
        }

        if (chosen == null) {
            leave(player);
            return;
        }

        enter(world, structures, player, chosen, pinned);
    }

    /// A village pin needs its whole box, any other pin one of its pieces.
    private static boolean staysInside(ServerWorld world, ServerPlayerEntity player, Pinned pinned, BlockPos pos) {
        if (!pinned.key().startsWith(world.getRegistryKey().getValue() + "|")) {
            return false;
        }

        if (isVillage(world, pinned.site())) {
            return pinned.site().bounds().contains(pos);
        }

        if (containsTight(pinned.site(), pos)) {
            OUTSIDE_SINCE.remove(player.getUuid());
            return true;
        }

        long now = world.getTime();
        long outsideSince = OUTSIDE_SINCE.computeIfAbsent(player.getUuid(), id -> now);
        return now - outsideSince < LEAVE_GRACE_TICKS;
    }

    private static List<LandmarkSite> sitesAround(
            ServerWorld world,
            Registry<Structure> structures,
            Chunk chunk,
            BlockPos pos
    ) {
        List<LandmarkSite> sites = new ArrayList<>();
        for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
            Structure structure = entry.getKey();

            if (structures.getEntry(structure).isIn(LandmarkTags.UNTITLED)) {
                continue;
            }

            boolean village = structures.getEntry(structure).isIn(StructureTags.VILLAGE);
            StructureStart start = resolveStartContaining(world, structure, village, entry.getValue(), pos);

            if (start == null) {
                continue;
            }

            Identifier structureId = structures.getId(structure);

            if (structureId == null) {
                continue;
            }

            List<BlockBox> boxes = pieceBoxes(start);
            BlockBox bounds = boundsOf(boxes, start);
            String key = keyFor(world, structureId, start.getPos().x, start.getPos().z);
            boolean insideVillage = village && inVillageArea(world, bounds, pos);
            sites.add(new LandmarkSite(structureId, key, boxes, bounds, structure, start, insideVillage));
        }
        BlockPos well = DesertWells.find(world, pos);

        if (well != null) {
            BlockBox bounds = DesertWells.bounds(well);

            if (bounds.contains(pos)) {
                String key = world.getRegistryKey().getValue() + "|" + DesertWells.ID + "@" + well.asLong();
                sites.add(new LandmarkSite(DesertWells.ID, key, List.of(bounds), bounds, null, null, false));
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

    /// The depths match the vanilla temple generators, which build chambers and cellars below the piece box.
    private static BlockBox pieceBox(StructurePiece piece) {
        BlockBox box = piece.getBoundingBox();
        int depth;

        if (piece.getType() == StructurePieceType.DESERT_TEMPLE) {
            depth = DESERT_TEMPLE_DEPTH;
        } else if (piece.getType() == StructurePieceType.JUNGLE_TEMPLE) {
            depth = JUNGLE_TEMPLE_DEPTH;
        } else {
            return box;
        }

        return new BlockBox(
                box.getMinX(),
                box.getMinY() - depth,
                box.getMinZ(),
                box.getMaxX(),
                box.getMaxY(),
                box.getMaxZ()
        );
    }

    /// Skip the site the player just left, unless the player is tight inside it.
    private static LandmarkSite choose(ServerPlayerEntity player, List<LandmarkSite> sites, BlockPos pos) {
        String lastLeft = LAST_LEFT_KEY.get(player.getUuid());
        for (LandmarkSite site : sites) {
            if (site.key().equals(lastLeft) && !containsTight(site, pos)) {
                continue;
            }

            return site;
        }
        return null;
    }

    private static boolean introDue(ServerWorld world, ServerPlayerEntity player, LandmarkSite site) {
        WayfarersLandmarksConfig config = WayfarersLandmarksConfig.get();

        if (config.alwaysShowFullTitle) {
            return true;
        }

        long cooldownTicks = config.showAgainAfterMinutes * 60L * 20L;
        return LandmarkVisitState.get(world).shouldShow(site.key(), player.getUuid(), world.getTime(), cooldownTicks);
    }

    private static String keyFor(ServerWorld world, Identifier structureId, int startChunkX, int startChunkZ) {
        return world.getRegistryKey().getValue() + "|" + structureId + "@" + ChunkPos.toLong(startChunkX, startChunkZ);
    }

    private static void enter(
            ServerWorld world,
            Registry<Structure> structures,
            ServerPlayerEntity player,
            LandmarkSite site,
            Pinned previous
    ) {
        if (previous != null) {
            LAST_LEFT_KEY.put(player.getUuid(), previous.key());
        }

        boolean intro = introDue(world, player, site);
        LandmarkVisitState.get(world).recordVisit(site.key(), player.getUuid(), world.getTime());

        OUTSIDE_SINCE.remove(player.getUuid());

        Titles titles = titlesFor(world, structures, site);
        Text title = titles.title();
        Text subtitle = titles.subtitle();
        List<Hint> hints = hintsFor(world, site);
        PINNED.put(player.getUuid(), new Pinned(site.key(), site.id(), title, subtitle, hints, world.getTime(), site));

        if (NetworkSender.canSend(player)) {
            LandmarkPayload.Kind kind = intro ? LandmarkPayload.Kind.INTRO : LandmarkPayload.Kind.PINNED;
            NetworkSender.send(player, new LandmarkPayload(site.id(), title, subtitle, hints, kind));
        } else if (intro) {
            ServerCommonNetworkHandler handler = player.networkHandler;
            handler.send(new TitleS2CPacket(title), null);
            handler.send(new SubtitleS2CPacket(vanillaSubtitle(subtitle, hints)), null);
        }
    }

    private static void refresh(
            ServerWorld world,
            Registry<Structure> structures,
            ServerPlayerEntity player,
            LandmarkSite site,
            Pinned pinned
    ) {
        if (world.getTime() - pinned.lastRecountTick() < RECOUNT_INTERVAL_TICKS) {
            return;
        }

        // Restarts the showAgainAfterMinutes cooldown while the player stays.
        LandmarkVisitState.get(world).recordVisit(pinned.key(), player.getUuid(), world.getTime());
        Titles titles = titlesFor(world, structures, site);
        List<Hint> hints = hintsFor(world, site);
        Pinned updated = new Pinned(
                pinned.key(),
                pinned.id(),
                titles.title(),
                titles.subtitle(),
                hints,
                world.getTime(),
                site
        );
        PINNED.put(player.getUuid(), updated);
        boolean unchanged = hints.equals(pinned.hints())
                && titles.title().getString().equals(pinned.title().getString())
                && titles.subtitle().getString().equals(pinned.subtitle().getString());

        if (unchanged) {
            return;
        }

        if (NetworkSender.canSend(player)) {
            NetworkSender.send(
                    player,
                    new LandmarkPayload(
                            pinned.id(),
                            titles.title(),
                            titles.subtitle(),
                            hints,
                            LandmarkPayload.Kind.UPDATE
                    )
            );
        }
    }

    private static void leave(ServerPlayerEntity player) {
        Pinned previous = PINNED.remove(player.getUuid());

        if (previous == null) {
            return;
        }

        LAST_LEFT_KEY.put(player.getUuid(), previous.key());
        OUTSIDE_SINCE.remove(player.getUuid());

        if (NetworkSender.canSend(player)) {
            NetworkSender.send(player, LandmarkPayload.leave(previous.id()));
        }
    }

    public static void clearPin(ServerPlayerEntity player) {
        leave(player);
    }

    /// Drops a disconnected player's session state; the connection is gone, so no leave packet follows.
    public static void forgetPlayer(UUID playerId) {
        PINNED.remove(playerId);
        LAST_LEFT_KEY.remove(playerId);
        OUTSIDE_SINCE.remove(playerId);
    }

    private static StructureStart resolveStartContaining(
            ServerWorld world,
            Structure structure,
            boolean village,
            LongSet startChunkKeys,
            BlockPos pos
    ) {
        for (long startChunkKey : startChunkKeys) {
            ChunkPos startPos = new ChunkPos(startChunkKey);
            Chunk startChunk = world.getChunkManager().getWorldChunk(startPos.x, startPos.z);

            if (startChunk == null) {
                continue;
            }

            StructureStart start = startChunk.getStructureStart(structure);

            if (start == null || !start.hasChildren()) {
                continue;
            }

            for (StructurePiece piece : start.getChildren()) {
                if (pieceBox(piece).contains(pos)) {
                    return start;
                }
            }

            if (village && inVillageArea(world, boundsOf(pieceBoxes(start), start), pos)) {
                return start;
            }
        }
        return null;
    }

    private static List<BlockBox> pieceBoxes(StructureStart start) {
        return start.getChildren().stream()
                .map(LandmarkManager::pieceBox)
                .toList();
    }

    private static BlockBox boundsOf(List<BlockBox> boxes, StructureStart start) {
        return BlockBox.encompass(boxes).orElseGet(start::getBoundingBox);
    }

    /// Vanilla counts the position as village, and it lies inside the village box horizontally.
    private static boolean inVillageArea(ServerWorld world, BlockBox bounds, BlockPos pos) {
        return pos.getX() >= bounds.getMinX() && pos.getX() <= bounds.getMaxX()
                && pos.getZ() >= bounds.getMinZ() && pos.getZ() <= bounds.getMaxZ()
                && world.isNearOccupiedPointOfInterest(pos);
    }

    private static boolean containsTight(LandmarkSite site, BlockPos pos) {
        if (site.insideVillageArea()) {
            return true;
        }

        for (BlockBox box : site.boxes()) {
            if (box.contains(pos)) {
                return true;
            }
        }
        return false;
    }

    private static List<Hint> hintsFor(ServerWorld world, LandmarkSite site) {
        WayfarersLandmarksConfig config = WayfarersLandmarksConfig.get();
        LandmarkRecord record = LandmarkScanner.scan(world, site);
        Set<Identifier> monsters = new HashSet<>();

        if (!isPacified(world, site)) {
            monsters.addAll(record.monsterTypes);

            if (isGhostCrewWreck(world, site) || isOceanRuin(world, site)) {
                monsters.add(DROWNED_ID);
            }
        }

        if (site.start() != null) {
            monsters.addAll(OccupiedVillagesBridge.garrisonTypes(world, site.start().getPos().toLong()));
        }

        List<Hint> hints = new ArrayList<>();
        int containers = record.lootPositions.size() + record.unlootedCarts.size() + record.lootedCarts.size();
        int unlooted = LandmarkScanner.countUnlooted(world, record) + record.unlootedCarts.size();

        if (config.lootHint && unlooted > 0) {
            hints.add(new Hint(HintType.LOOT, unlooted, ""));
        }

        if (config.lootedHint && containers > 0 && unlooted == 0) {
            hints.add(new Hint(HintType.LOOTED, containers, ""));
        }

        if (config.trapsHint && !record.trapPositions.isEmpty()) {
            hints.add(new Hint(HintType.TRAPS, LandmarkScanner.countTrapClusters(record), ""));
        }

        int spawners = LandmarkScanner.countPresent(world, record.spawnerPositions, state -> state.isOf(Blocks.SPAWNER));

        if (config.spawnersHint && spawners > 0) {
            hints.add(new Hint(HintType.SPAWNERS, spawners, ""));
        }

        if (config.biomeHint && record.biomeCategory != null) {
            hints.add(new Hint(HintType.BIOME, 0, record.biomeCategory));
        }

        if (config.monstersHint && !monsters.isEmpty()) {
            hints.add(new Hint(HintType.MONSTERS, monsters.size(), monsterNames(monsters)));
        }

        if (config.redstoneHint && !record.redstonePositions.isEmpty()) {
            hints.add(new Hint(HintType.REDSTONE, record.redstonePositions.size(), ""));
        }

        // Count hidden loot only when some loot stays visible.
        int hiddenLoot = LandmarkScanner.countHiddenUnlooted(world, record);

        if (config.hiddenContainersHint && hiddenLoot > 0 && hiddenLoot < record.lootPositions.size()) {
            hints.add(new Hint(HintType.HIDDEN_CONTAINERS, hiddenLoot, ""));
        }

        int digSpots = LandmarkScanner.countPresent(
                world,
                record.archaeologyPositions,
                state -> state.isOf(Blocks.SUSPICIOUS_SAND) || state.isOf(Blocks.SUSPICIOUS_GRAVEL)
        );

        if (config.archaeologyHint && digSpots > 0) {
            hints.add(new Hint(HintType.ARCHAEOLOGY, digSpots, ""));
        }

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

    private static Titles titlesFor(ServerWorld world, Registry<Structure> structures, LandmarkSite site) {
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

        return new Titles(title, subtitle);
    }

    private static boolean isVillage(ServerWorld world, LandmarkSite site) {
        return site.structure() != null
                && world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getEntry(site.structure()).isIn(StructureTags.VILLAGE);
    }

    private static boolean isPacified(ServerWorld world, LandmarkSite site) {
        if (site.structure() == null || site.start() == null) {
            return false;
        }

        long key = site.start().getPos().toLong();

        if (isGhostCrewWreck(world, site)) {
            return GhostCrewsBridge.isPacified(world, key);
        }

        return world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getEntry(site.structure()).isIn(PacifiedOutpostsBridge.OUTPOSTS)
                && PacifiedOutpostsBridge.isPacified(world, key);
    }

    private static String monsterNames(Set<Identifier> monsters) {
        return monsters.stream()
                .map(id -> ReadableNames.titleCase(id.getPath()))
                .sorted()
                .collect(Collectors.joining(", "));
    }

    /// Vanilla clients get no icons, so their subtitle carries the hints as Unicode symbols the built-in font draws.
    private static Text vanillaSubtitle(Text subtitle, List<Hint> hints) {
        if (hints.isEmpty()) {
            return subtitle;
        }

        String symbols = hints.stream().map(LandmarkManager::symbolFor)
                .collect(Collectors.joining(" "));
        String separator = subtitle.getString().isEmpty() ? "" : "  ";
        return subtitle.copy().append(separator)
                .append(symbols);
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
