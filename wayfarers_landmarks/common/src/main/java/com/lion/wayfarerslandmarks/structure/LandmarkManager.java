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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/// Keeps one pinned site per player. Entering a site sends its line; a visit after the cooldown also sends the intro.
/// While the player stays inside, changed hint counts go out as updates. Leaving sends one leave message.
public final class LandmarkManager {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int RECOUNT_INTERVAL_TICKS = 60;
    private static final int LEAVE_GRACE_TICKS = 20;
    private static final Identifier DROWNED_ID = Identifier.fromNamespaceAndPath("minecraft", "drowned");
    private static final int DESERT_TEMPLE_DEPTH = 14;
    private static final int JUNGLE_TEMPLE_DEPTH = 4;

    /// Per-world, never saved. Lets a Carpet "/tick freeze" stop this check instead of running every tick.
    private static final Map<ServerLevel, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    private static final Map<UUID, Pinned> PINNED = new HashMap<>();

    /// Session-only. Remembers the site a player left last.
    private static final Map<UUID, String> LAST_LEFT_KEY = new HashMap<>();

    /// Not saved. The tick a player first stood outside every piece of the pinned site.
    private static final Map<UUID, Long> OUTSIDE_SINCE = new HashMap<>();

    private record Pinned(
            String key,
            Identifier id,
            Component title,
            Component subtitle,
            List<Hint> hints,
            long lastRecountTick,
            LandmarkSite site
    ) {}

    private record Titles(Component title, Component subtitle) {}

    private LandmarkManager() {}

    public static void tick(ServerLevel world) {
        long time = world.getGameTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);

        if (lastTime != null && lastTime == time) {
            return;
        }

        if (time % CHECK_INTERVAL_TICKS != 0) {
            return;
        }

        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (ServerPlayer player : world.players()) {
            checkPlayer(world, structures, player);
        }
    }

    private static void checkPlayer(ServerLevel world, Registry<Structure> structures, ServerPlayer player) {
        ChunkPos chunkPos = player.chunkPosition();
        ChunkAccess chunk = world.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());

        if (chunk == null) {
            // Containment is not confirmed yet, most often right after a teleport; treat as outside for now.
            leave(player);
            return;
        }

        BlockPos pos = player.blockPosition();
        List<LandmarkSite> sites = sitesAround(world, structures, chunk, pos);
        LandmarkSite chosen = choose(player, sites, pos);
        Pinned pinned = PINNED.get(player.getUUID());

        if (pinned != null && chosen != null && pinned.key().equals(chosen.key())) {
            OUTSIDE_SINCE.remove(player.getUUID());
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
    private static boolean staysInside(ServerLevel world, ServerPlayer player, Pinned pinned, BlockPos pos) {
        if (!pinned.key().startsWith(world.dimension().identifier() + "|")) {
            return false;
        }

        if (isVillage(world, pinned.site())) {
            return pinned.site().bounds().isInside(pos);
        }

        if (containsTight(pinned.site(), pos)) {
            OUTSIDE_SINCE.remove(player.getUUID());
            return true;
        }

        long now = world.getGameTime();
        long outsideSince = OUTSIDE_SINCE.computeIfAbsent(player.getUUID(), id -> now);
        return now - outsideSince < LEAVE_GRACE_TICKS;
    }

    private static List<LandmarkSite> sitesAround(
            ServerLevel world,
            Registry<Structure> structures,
            ChunkAccess chunk,
            BlockPos pos
    ) {
        List<LandmarkSite> sites = new ArrayList<>();
        for (Map.Entry<Structure, LongSet> entry : chunk.getAllReferences().entrySet()) {
            Structure structure = entry.getKey();

            if (structures.wrapAsHolder(structure).is(LandmarkTags.UNTITLED)) {
                continue;
            }

            boolean village = structures.wrapAsHolder(structure).is(StructureTags.VILLAGE);
            StructureStart start = resolveStartContaining(world, structure, village, entry.getValue(), pos);

            if (start == null) {
                continue;
            }

            Identifier structureId = structures.getKey(structure);

            if (structureId == null) {
                continue;
            }

            List<BoundingBox> boxes = pieceBoxes(start);
            BoundingBox bounds = boundsOf(boxes, start);
            String key = keyFor(world, structureId, start.getChunkPos().x(), start.getChunkPos().z());
            boolean insideVillage = village && inVillageArea(world, bounds, pos);
            sites.add(new LandmarkSite(structureId, key, boxes, bounds, structure, start, insideVillage));
        }
        BlockPos well = DesertWells.find(world, pos);

        if (well != null) {
            BoundingBox bounds = DesertWells.bounds(well);

            if (bounds.isInside(pos)) {
                String key = world.dimension().identifier() + "|" + DesertWells.ID + "@" + well.asLong();
                sites.add(new LandmarkSite(DesertWells.ID, key, List.of(bounds), bounds, null, null, false));
            }
        }

        sites.sort(Comparator.comparing((LandmarkSite site) -> !containsTight(site, pos))
                .thenComparingLong(site -> volume(site.bounds()))
                .thenComparing(LandmarkSite::key));
        return sites;
    }

    private static long volume(BoundingBox box) {
        return (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
    }

    /// The depths match the vanilla temple generators, which build chambers and cellars below the piece box.
    private static BoundingBox pieceBox(StructurePiece piece) {
        BoundingBox box = piece.getBoundingBox();
        int depth;

        if (piece.getType() == StructurePieceType.DESERT_PYRAMID_PIECE) {
            depth = DESERT_TEMPLE_DEPTH;
        } else if (piece.getType() == StructurePieceType.JUNGLE_PYRAMID_PIECE) {
            depth = JUNGLE_TEMPLE_DEPTH;
        } else {
            return box;
        }

        return new BoundingBox(
                box.minX(),
                box.minY() - depth,
                box.minZ(),
                box.maxX(),
                box.maxY(),
                box.maxZ()
        );
    }

    /// The tightest site from the sort always wins. A site the player just left must be entered tight again.
    private static LandmarkSite choose(ServerPlayer player, List<LandmarkSite> sites, BlockPos pos) {
        String lastLeft = LAST_LEFT_KEY.get(player.getUUID());
        for (LandmarkSite site : sites) {
            if (site.key().equals(lastLeft) && !containsTight(site, pos)) {
                continue;
            }

            return site;
        }
        return null;
    }

    private static boolean introDue(ServerLevel world, ServerPlayer player, LandmarkSite site) {
        WayfarersLandmarksConfig config = WayfarersLandmarksConfig.get();

        if (config.alwaysShowFullTitle) {
            return true;
        }

        long cooldownTicks = config.showAgainAfterMinutes * 60L * 20L;
        return LandmarkVisitState.get(world).shouldShow(site.key(), player.getUUID(), world.getGameTime(), cooldownTicks);
    }

    private static String keyFor(ServerLevel world, Identifier structureId, int startChunkX, int startChunkZ) {
        return world.dimension().identifier() + "|" + structureId + "@" + ChunkPos.pack(startChunkX, startChunkZ);
    }

    private static void enter(
            ServerLevel world,
            Registry<Structure> structures,
            ServerPlayer player,
            LandmarkSite site,
            Pinned previous
    ) {
        if (previous != null) {
            LAST_LEFT_KEY.put(player.getUUID(), previous.key());
        }

        boolean intro = introDue(world, player, site);
        LandmarkVisitState.get(world).recordVisit(site.key(), player.getUUID(), world.getGameTime());

        OUTSIDE_SINCE.remove(player.getUUID());

        Titles titles = titlesFor(world, structures, site);
        Component title = titles.title();
        Component subtitle = titles.subtitle();
        List<Hint> hints = hintsFor(world, site);
        PINNED.put(player.getUUID(), new Pinned(site.key(), site.id(), title, subtitle, hints, world.getGameTime(), site));

        if (NetworkSender.canSend(player)) {
            LandmarkPayload.Kind kind = intro ? LandmarkPayload.Kind.INTRO : LandmarkPayload.Kind.PINNED;
            NetworkSender.send(player, new LandmarkPayload(site.id(), title, subtitle, hints, kind));
        } else if (intro) {
            ServerCommonPacketListenerImpl handler = player.connection;
            handler.send(new ClientboundSetTitleTextPacket(title), null);
            handler.send(new ClientboundSetSubtitleTextPacket(vanillaSubtitle(subtitle, hints)), null);
        }
    }

    private static void refresh(
            ServerLevel world,
            Registry<Structure> structures,
            ServerPlayer player,
            LandmarkSite site,
            Pinned pinned
    ) {
        if (world.getGameTime() - pinned.lastRecountTick() < RECOUNT_INTERVAL_TICKS) {
            return;
        }

        // Restarts the showAgainAfterMinutes cooldown while the player stays.
        LandmarkVisitState.get(world).recordVisit(pinned.key(), player.getUUID(), world.getGameTime());
        Titles titles = titlesFor(world, structures, site);
        List<Hint> hints = hintsFor(world, site);
        Pinned updated = new Pinned(
                pinned.key(),
                pinned.id(),
                titles.title(),
                titles.subtitle(),
                hints,
                world.getGameTime(),
                site
        );
        PINNED.put(player.getUUID(), updated);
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

    private static void leave(ServerPlayer player) {
        Pinned previous = PINNED.remove(player.getUUID());

        if (previous == null) {
            return;
        }

        LAST_LEFT_KEY.put(player.getUUID(), previous.key());
        OUTSIDE_SINCE.remove(player.getUUID());

        if (NetworkSender.canSend(player)) {
            NetworkSender.send(player, LandmarkPayload.leave(previous.id()));
        }
    }

    /// Forces the player out of any pinned site at once, for a dimension change or respawn.
    public static void clearPin(ServerPlayer player) {
        leave(player);
    }

    /// Drops a disconnected player's session state; the connection is gone, so no leave packet follows.
    public static void forgetPlayer(UUID playerId) {
        PINNED.remove(playerId);
        LAST_LEFT_KEY.remove(playerId);
        OUTSIDE_SINCE.remove(playerId);
    }

    private static StructureStart resolveStartContaining(
            ServerLevel world,
            Structure structure,
            boolean village,
            LongSet startChunkKeys,
            BlockPos pos
    ) {
        for (long startChunkKey : startChunkKeys) {
            ChunkPos startPos = ChunkPos.unpack(startChunkKey);
            ChunkAccess startChunk = world.getChunkSource().getChunkNow(startPos.x(), startPos.z());

            if (startChunk == null) {
                continue;
            }

            StructureStart start = startChunk.getStartForStructure(structure);

            if (start == null || !start.isValid()) {
                continue;
            }

            for (StructurePiece piece : start.getPieces()) {
                if (pieceBox(piece).isInside(pos)) {
                    return start;
                }
            }

            if (village && inVillageArea(world, boundsOf(pieceBoxes(start), start), pos)) {
                return start;
            }
        }
        return null;
    }

    private static List<BoundingBox> pieceBoxes(StructureStart start) {
        return start.getPieces().stream()
                .map(LandmarkManager::pieceBox)
                .toList();
    }

    private static BoundingBox boundsOf(List<BoundingBox> boxes, StructureStart start) {
        return BoundingBox.encapsulatingBoxes(boxes).orElseGet(start::getBoundingBox);
    }

    /// Vanilla counts the position as village, and it lies inside the village box horizontally.
    private static boolean inVillageArea(ServerLevel world, BoundingBox bounds, BlockPos pos) {
        return pos.getX() >= bounds.minX() && pos.getX() <= bounds.maxX()
                && pos.getZ() >= bounds.minZ() && pos.getZ() <= bounds.maxZ()
                && world.isVillage(pos);
    }

    private static boolean containsTight(LandmarkSite site, BlockPos pos) {
        if (site.insideVillageArea()) {
            return true;
        }

        for (BoundingBox box : site.boxes()) {
            if (box.isInside(pos)) {
                return true;
            }
        }
        return false;
    }

    private static List<Hint> hintsFor(ServerLevel world, LandmarkSite site) {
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
            monsters.addAll(OccupiedVillagesBridge.garrisonTypes(world, site.start().getChunkPos().pack()));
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

        int spawners = LandmarkScanner.countPresent(world, record.spawnerPositions, state -> state.is(Blocks.SPAWNER));

        if (config.spawnersHint && spawners > 0) {
            hints.add(new Hint(HintType.SPAWNERS, spawners, ""));
        }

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

        // Count hidden loot only when some loot stays visible.
        int hiddenLoot = LandmarkScanner.countHiddenUnlooted(world, record);

        if (config.hiddenContainersHint && hiddenLoot > 0 && hiddenLoot < record.lootPositions.size()) {
            hints.add(new Hint(HintType.HIDDEN_CONTAINERS, hiddenLoot, ""));
        }

        int digSpots = LandmarkScanner.countPresent(
                world,
                record.archaeologyPositions,
                state -> state.is(Blocks.SUSPICIOUS_SAND) || state.is(Blocks.SUSPICIOUS_GRAVEL)
        );

        if (config.archaeologyHint && digSpots > 0) {
            hints.add(new Hint(HintType.ARCHAEOLOGY, digSpots, ""));
        }

        return hints;
    }

    /// Ocean ruins place their drowned at generation, so no spawn rule or spawner names them.
    private static boolean isOceanRuin(ServerLevel world, LandmarkSite site) {
        return site.structure() != null
                && world.registryAccess().lookupOrThrow(Registries.STRUCTURE).wrapAsHolder(site.structure()).is(StructureTags.OCEAN_RUIN);
    }

    /// Ghost Crews mans every wreck with drowned, which no spawner or structure spawn list shows.
    private static boolean isGhostCrewWreck(ServerLevel world, LandmarkSite site) {
        return site.structure() != null && GhostCrewsBridge.isLoaded()
                && world.registryAccess().lookupOrThrow(Registries.STRUCTURE).wrapAsHolder(site.structure()).is(GhostCrewsBridge.WRECKS);
    }

    private static boolean isOccupiedVillage(ServerLevel world, Registry<Structure> structures, LandmarkSite site) {
        return site.structure() != null && site.start() != null
                && structures.wrapAsHolder(site.structure()).is(StructureTags.VILLAGE)
                && OccupiedVillagesBridge.isOccupied(world, site.start().getChunkPos().pack());
    }

    private static Titles titlesFor(ServerLevel world, Registry<Structure> structures, LandmarkSite site) {
        MutableComponent siteName = StructureNames.titleFor(site.id());

        if (isOccupiedVillage(world, structures, site)) {
            siteName = Component.translatableWithFallback("wayfarers_landmarks.occupied_village", "Occupied %s", siteName);
        }

        Component title = siteName;
        Component subtitle = Component.empty();

        if (site.structure() != null && site.start() != null
                && structures.wrapAsHolder(site.structure()).is(GhostCrewsBridge.WRECKS)) {
            ChunkPos startPos = site.start().getChunkPos();
            String shipName = GhostCrewsBridge.shipName(world, ChunkPos.pack(startPos.x(), startPos.z()));

            if (shipName != null) {
                title = Component.literal(shipName);
                subtitle = siteName;
            }
        }

        return new Titles(title, subtitle);
    }

    private static boolean isVillage(ServerLevel world, LandmarkSite site) {
        return site.structure() != null
                && world.registryAccess().lookupOrThrow(Registries.STRUCTURE).wrapAsHolder(site.structure()).is(StructureTags.VILLAGE);
    }

    private static boolean isPacified(ServerLevel world, LandmarkSite site) {
        if (site.structure() == null || site.start() == null) {
            return false;
        }

        long key = site.start().getChunkPos().pack();

        if (isGhostCrewWreck(world, site)) {
            return GhostCrewsBridge.isPacified(world, key);
        }

        return world.registryAccess().lookupOrThrow(Registries.STRUCTURE).wrapAsHolder(site.structure()).is(PacifiedOutpostsBridge.OUTPOSTS)
                && PacifiedOutpostsBridge.isPacified(world, key);
    }

    private static String monsterNames(Set<Identifier> monsters) {
        return monsters.stream()
                .map(id -> ReadableNames.titleCase(id.getPath()))
                .sorted()
                .collect(Collectors.joining(", "));
    }

    /// Vanilla clients get no icons, so their subtitle carries the hints as Unicode symbols the built-in font draws.
    private static Component vanillaSubtitle(Component subtitle, List<Hint> hints) {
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
