package com.lion.wayfarerslandmarks.structure;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;

public final class LandmarkRecord {
    public final Identifier structureId;
    public String biomeCategory;

    public final Set<Long> lootPositions = new HashSet<>();
    public final Set<Long> trapPositions = new HashSet<>();
    public final Set<Long> trapConnectorPositions = new HashSet<>();
    public final Set<Long> spawnerPositions = new HashSet<>();
    public final Set<Long> hiddenContainerPositions = new HashSet<>();
    public final Set<Long> archaeologyPositions = new HashSet<>();
    public final Set<Long> redstonePositions = new HashSet<>();
    public final Set<Identifier> monsterTypes = new HashSet<>();
    public final Set<Integer> scannedPieces = new HashSet<>();
    public boolean spawnOverridesAdded;

    /// Loot minecarts by entity id, with the last block position each was seen at.
    public final Map<UUID, Long> unlootedCarts = new HashMap<>();
    public final Set<UUID> lootedCarts = new HashSet<>();

    public LandmarkRecord(Identifier structureId) {
        this.structureId = structureId;
    }
}
