package com.lion.wayfarerslandmarks.structure;

import com.lion.wayfarerslandmarks.config.WayfarersLandmarksConfig;
import com.lion.wayfarerslandmarks.integration.GhostCrewsBridge;
import com.lion.wayfarerslandmarks.network.Hint;
import com.lion.wayfarerslandmarks.network.HintType;
import com.lion.wayfarerslandmarks.network.LandmarkPayload;
import com.lion.wayfarerslandmarks.platform.NetworkSender;
import com.lion.wayfarerslandmarks.state.LandmarkVisitState;
import com.lion.wayfarerslandmarks.util.ReadableNames;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

public final class LandmarkManager {
    private static final int CHECK_INTERVAL_TICKS = 10;
    private static final int GROWTH_HORIZONTAL = 4;
    private static final int GROWTH_VERTICAL = 2;

    /// Per-world, never saved. Lets a Carpet "/tick freeze" stop this check instead of running every tick.
    private static final Map<ServerWorld, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    /// Session-only, never saved. Tracks the pinned HUD structure per player, so a leave message can follow.
    private static final Map<UUID, Pinned> PINNED = new HashMap<>();

    /// Session-only. Blocks a structure instance from re-pinning through the grown buffer alone after a leave.
    private static final Map<UUID, String> LAST_LEFT_KEY = new HashMap<>();

    private record Pinned(String key, Identifier structureId) {}

    private LandmarkManager() {}

    public static void tick(ServerWorld world) {
        long time = world.getTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);
        if (lastTime != null && lastTime == time) return;
        if (time % CHECK_INTERVAL_TICKS != 0) return;
        Registry<Structure> structures = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.isSpectator()) checkPlayer(world, structures, player);
        }
    }

    private static void checkPlayer(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player) {
        ChunkPos chunkPos = player.getChunkPos();
        if (!world.getChunkManager().isChunkLoaded(chunkPos.x, chunkPos.z)) {
            // Containment is not confirmed yet, most often right after a teleport; treat as outside for now.
            updatePin(player, null, null);
            return;
        }
        Chunk chunk = world.getChunk(chunkPos.x, chunkPos.z, ChunkStatus.FULL, false);
        if (chunk == null) {
            updatePin(player, null, null);
            return;
        }
        BlockPos pos = player.getBlockPos();

        Identifier pinStructureId = null;
        String pinKey = null;

        for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
            Structure structure = entry.getKey();
            if (!structures.getEntry(structure).isIn(LandmarkTags.TITLED)) continue;
            StructureStart start = resolveStartContaining(world, structure, entry.getValue(), pos);
            if (start == null) continue;
            Identifier structureId = structures.getId(structure);
            if (structureId == null) continue;
            String key = keyFor(world, structureId, start);
            if (key.equals(LAST_LEFT_KEY.get(player.getUuid())) && !containsTight(start, pos)) continue;
            if (pinKey == null) {
                pinKey = key;
                pinStructureId = structureId;
            }
            // Keep checking further structures at this position; the first one may already be shown to this player.
            if (onEnter(world, structures, player, structure, start, structureId, key)) break;
        }
        updatePin(player, pinKey, pinStructureId);
    }

    private static String keyFor(ServerWorld world, Identifier structureId, StructureStart start) {
        return world.getRegistryKey().getValue() + "|" + structureId + "@"
                + ChunkPos.toLong(start.getPos().x, start.getPos().z);
    }

    /// Sends a leave message once the player's pinned structure differs from what they are inside now.
    private static void updatePin(ServerPlayerEntity player, String key, Identifier structureId) {
        Pinned previous = key == null
                ? PINNED.remove(player.getUuid())
                : PINNED.put(player.getUuid(), new Pinned(key, structureId));
        if (previous != null && !previous.key().equals(key)) {
            LAST_LEFT_KEY.put(player.getUuid(), previous.key());
            sendLeave(player, previous.structureId());
        }
    }

    private static void sendLeave(ServerPlayerEntity player, Identifier structureId) {
        if (NetworkSender.canSend(player)) NetworkSender.send(player, LandmarkPayload.leave(structureId));
    }

    /// Forces the player out of any pinned structure at once, for a teleport, dimension change or respawn.
    public static void clearPin(ServerPlayerEntity player) {
        updatePin(player, null, null);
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
                if (containsGrown(piece.getBoundingBox(), pos)) return start;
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

    /// True only inside the structure's real piece boxes, never the grown buffer used to trigger early.
    private static boolean containsTight(StructureStart start, BlockPos pos) {
        for (StructurePiece piece : start.getChildren()) {
            if (piece.getBoundingBox().contains(pos)) return true;
        }
        return false;
    }

    /// Returns true only when a title was actually sent, so the caller can try the next overlapping structure otherwise.
    private static boolean onEnter(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player,
                                    Structure structure, StructureStart start, Identifier structureId, String key) {
        WayfarersLandmarksConfig config = WayfarersLandmarksConfig.get();
        long cooldownTicks = config.showAgainAfterMinutes * 60L * 20L;
        LandmarkVisitState visitState = LandmarkVisitState.get(world);
        if (!visitState.shouldShow(key, player.getUuid(), world.getTime(), cooldownTicks)) return false;

        LandmarkRecord record = LandmarkScanner.scan(world, structureId, structure, start, key);
        MutableText structureName = StructureNames.titleFor(structureId);
        Text title = structureName;
        Text subtitle = Text.empty();
        if (structures.getEntry(structure).isIn(GhostCrewsBridge.WRECKS)) {
            String shipName = GhostCrewsBridge.shipName(world.getSeed(), ChunkPos.toLong(start.getPos().x, start.getPos().z));
            if (shipName != null) {
                title = Text.literal(shipName);
                subtitle = structureName;
            }
        }

        visitState.recordVisit(key, player.getUuid(), world.getTime());
        sendTitle(player, structureId, title, subtitle, buildHints(world, config, record));
        return true;
    }

    private static List<Hint> buildHints(ServerWorld world, WayfarersLandmarksConfig config, LandmarkRecord record) {
        List<Hint> hints = new ArrayList<>();
        int unlooted = record.lootPositions.isEmpty() ? 0 : LandmarkScanner.countUnlooted(world, record);

        if (config.lootHint && unlooted > 0) hints.add(new Hint(HintType.LOOT, unlooted, ""));
        if (config.lootedHint && !record.lootPositions.isEmpty() && unlooted == 0) {
            hints.add(new Hint(HintType.LOOTED, record.lootPositions.size(), ""));
        }
        if (config.trapsHint && !record.trapPositions.isEmpty()) {
            hints.add(new Hint(HintType.TRAPS, LandmarkScanner.countTrapClusters(record), ""));
        }
        if (config.spawnersHint && !record.spawnerPositions.isEmpty()) {
            hints.add(new Hint(HintType.SPAWNERS, record.spawnerPositions.size(), ""));
        }
        if (config.biomeHint && record.biomeCategory != null) {
            hints.add(new Hint(HintType.BIOME, 0, record.biomeCategory));
        }
        // Counts the mob kinds the structure can spawn, not how many hostiles currently stand around.
        if (config.monstersHint && !record.monsterTypes.isEmpty()) {
            hints.add(new Hint(HintType.MONSTERS, record.monsterTypes.size(), monsterNames(record)));
        }
        if (config.redstoneHint && !record.redstonePositions.isEmpty()) {
            hints.add(new Hint(HintType.REDSTONE, record.redstonePositions.size(), ""));
        }
        if (config.hiddenContainersHint && !record.hiddenContainerPositions.isEmpty()) {
            hints.add(new Hint(HintType.HIDDEN_CONTAINERS, record.hiddenContainerPositions.size(), ""));
        }
        if (config.archaeologyHint && !record.archaeologyPositions.isEmpty()) {
            hints.add(new Hint(HintType.ARCHAEOLOGY, record.archaeologyPositions.size(), ""));
        }
        return hints;
    }

    private static String monsterNames(LandmarkRecord record) {
        return record.monsterTypes.stream()
                .map(id -> ReadableNames.titleCase(id.getPath()))
                .sorted()
                .collect(Collectors.joining(", "));
    }

    private static void sendTitle(ServerPlayerEntity player, Identifier structureId, Text title, Text subtitle, List<Hint> hints) {
        if (NetworkSender.canSend(player)) {
            NetworkSender.send(player, new LandmarkPayload(structureId, title, subtitle, hints, false));
        } else {
            player.networkHandler.sendPacket(new TitleS2CPacket(title));
            player.networkHandler.sendPacket(new SubtitleS2CPacket(vanillaSubtitle(subtitle, hints)));
        }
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
