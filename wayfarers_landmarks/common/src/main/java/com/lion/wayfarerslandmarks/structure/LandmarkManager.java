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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

public final class LandmarkManager {
    /// Per-world, never saved. Lets a Carpet "/tick freeze" stop this check instead of running every tick.
    private static final Map<ServerWorld, Long> LAST_TICK_TIMES = new WeakHashMap<>();

    private LandmarkManager() {}

    public static void tick(ServerWorld world) {
        long time = world.getTime();
        Long lastTime = LAST_TICK_TIMES.put(world, time);
        if (lastTime != null && lastTime == time) return;
        if (time % 20 != 0) return;
        Registry<Structure> structures = world.getRegistryManager().get(RegistryKeys.STRUCTURE);
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (!player.isSpectator()) checkPlayer(world, structures, player);
        }
    }

    private static void checkPlayer(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player) {
        ChunkPos chunkPos = player.getChunkPos();
        if (!world.getChunkManager().isChunkLoaded(chunkPos.x, chunkPos.z)) return;
        Chunk chunk = world.getChunk(chunkPos.x, chunkPos.z, ChunkStatus.FULL, false);
        if (chunk == null) return;
        BlockPos pos = player.getBlockPos();

        for (Map.Entry<Structure, LongSet> entry : chunk.getStructureReferences().entrySet()) {
            Structure structure = entry.getKey();
            if (!structures.getEntry(structure).isIn(LandmarkTags.TITLED)) continue;
            StructureStart start = resolveStartContaining(world, structure, entry.getValue(), pos);
            // Keep checking further structures at this position; the first one may already be shown to this player.
            if (start != null && onEnter(world, structures, player, structure, start)) return;
        }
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
                if (piece.getBoundingBox().contains(pos)) return start;
            }
        }
        return null;
    }

    /// Returns true only when a title was actually sent, so the caller can try the next overlapping structure otherwise.
    private static boolean onEnter(ServerWorld world, Registry<Structure> structures, ServerPlayerEntity player,
                                    Structure structure, StructureStart start) {
        Identifier structureId = structures.getId(structure);
        if (structureId == null) return false;
        String key = world.getRegistryKey().getValue() + "|" + structureId + "@"
                + ChunkPos.toLong(start.getPos().x, start.getPos().z);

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
        sendTitle(player, structureId, title, subtitle, buildHints(world, config, record, start));
        return true;
    }

    private static List<Hint> buildHints(ServerWorld world, WayfarersLandmarksConfig config, LandmarkRecord record, StructureStart start) {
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
        if (config.monstersHint) {
            int hostiles = LandmarkScanner.countHostiles(world, start);
            if (hostiles > 0 || !record.monsterTypes.isEmpty()) {
                hints.add(new Hint(HintType.MONSTERS, hostiles, monsterNames(record)));
            }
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
            NetworkSender.send(player, new LandmarkPayload(structureId, title, subtitle, hints));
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
