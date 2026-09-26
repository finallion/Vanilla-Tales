package com.lion.ghostcrews.wreck;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

import java.util.ArrayList;
import java.util.List;

public class WreckRecord {
    public boolean pacified;
    public boolean logDropped;
    public boolean chestsScanned;
    public boolean hasLootr;
    public final List<Long> chestPositions = new ArrayList<>();
    public final List<CrewMember> crew = new ArrayList<>();

    void writeNbt(NbtCompound nbt) {
        nbt.putBoolean("Pacified", pacified);
        nbt.putBoolean("LogDropped", logDropped);
        nbt.putBoolean("ChestsScanned", chestsScanned);
        nbt.putBoolean("HasLootr", hasLootr);
        long[] positions = new long[chestPositions.size()];
        for (int i = 0; i < positions.length; i++) positions[i] = chestPositions.get(i);
        nbt.putLongArray("Chests", positions);
        NbtList crewList = new NbtList();
        for (CrewMember member : crew) {
            NbtCompound memberNbt = new NbtCompound();
            member.writeNbt(memberNbt);
            crewList.add(memberNbt);
        }
        nbt.put("Crew", crewList);
    }

    static WreckRecord fromNbt(NbtCompound nbt) {
        WreckRecord record = new WreckRecord();
        record.pacified = nbt.getBoolean("Pacified");
        record.logDropped = nbt.getBoolean("LogDropped");
        record.chestsScanned = nbt.getBoolean("ChestsScanned");
        record.hasLootr = nbt.getBoolean("HasLootr");
        for (long pos : nbt.getLongArray("Chests")) record.chestPositions.add(pos);
        NbtList crewList = nbt.getList("Crew", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < crewList.size(); i++) record.crew.add(CrewMember.fromNbt(crewList.getCompound(i)));
        return record;
    }
}
