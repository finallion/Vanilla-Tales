package com.lion.wayfarerslandmarks.structure;

import net.minecraft.util.Identifier;

import java.util.HashSet;
import java.util.Set;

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

    public LandmarkRecord(Identifier structureId) {
        this.structureId = structureId;
    }
}
