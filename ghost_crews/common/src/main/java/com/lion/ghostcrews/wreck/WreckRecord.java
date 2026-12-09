package com.lion.ghostcrews.wreck;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

public class WreckRecord {
    public boolean pacified;
    public boolean logDropped;
    public boolean chestsScanned;
    public boolean hasLootr;
    public final List<Long> chestPositions = new ArrayList<>();
    public final List<CrewMember> crew = new ArrayList<>();
    public WreckIdentity identity;

    void writeNbt(CompoundTag nbt) {
        nbt.putBoolean("Pacified", pacified);
        nbt.putBoolean("LogDropped", logDropped);
        nbt.putBoolean("ChestsScanned", chestsScanned);
        nbt.putBoolean("HasLootr", hasLootr);
        long[] positions = new long[chestPositions.size()];
        for (int i = 0; i < positions.length; i++) {
            positions[i] = chestPositions.get(i);
        }
        nbt.putLongArray("Chests", positions);
        ListTag crewList = new ListTag();
        for (CrewMember member : crew) {
            CompoundTag memberNbt = new CompoundTag();
            member.writeNbt(memberNbt);
            crewList.add(memberNbt);
        }
        nbt.put("Crew", crewList);

        if (identity != null) {
            writeIdentity(nbt, identity);
        }
    }

    private static void writeIdentity(CompoundTag nbt, WreckIdentity identity) {
        nbt.putString("ShipName", identity.shipName());
        nbt.putInt("CrewSize", identity.crewSize());
        nbt.putString("Surname", identity.captainSurname());
        nbt.put("CrewNames", stringList(identity.crewNames()));
        nbt.putInt("CapColor", identity.capColor());
        nbt.putString("Origin", identity.originPort());
        nbt.putString("Destination", identity.destinationPort());
        nbt.put("Cargo", stringList(identity.cargo()));
        nbt.putString("LastEntry", identity.lastEntry());
    }

    private static ListTag stringList(List<String> values) {
        ListTag list = new ListTag();
        for (String value : values) {
            list.add(StringTag.valueOf(value));
        }
        return list;
    }

    private static List<String> readStringList(ListTag list) {
        List<String> values = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            values.add(list.getStringOr(i, ""));
        }
        return values;
    }

    static WreckRecord fromNbt(CompoundTag nbt) {
        WreckRecord record = new WreckRecord();
        record.pacified = nbt.getBooleanOr("Pacified", false);
        record.logDropped = nbt.getBooleanOr("LogDropped", false);
        record.chestsScanned = nbt.getBooleanOr("ChestsScanned", false);
        record.hasLootr = nbt.getBooleanOr("HasLootr", false);
        for (long pos : nbt.getLongArray("Chests").orElse(new long[0])) {
            record.chestPositions.add(pos);
        }
        ListTag crewList = nbt.getListOrEmpty("Crew");
        for (int i = 0; i < crewList.size(); i++) {
            record.crew.add(CrewMember.fromNbt(crewList.getCompoundOrEmpty(i)));
        }

        if (nbt.contains("ShipName")) {
            record.identity = new WreckIdentity(
                    nbt.getStringOr("ShipName", ""),
                    nbt.getIntOr("CrewSize", 0),
                    nbt.getStringOr("Surname", ""),
                    readStringList(nbt.getListOrEmpty("CrewNames")),
                    nbt.getIntOr("CapColor", 0),
                    nbt.getStringOr("Origin", ""),
                    nbt.getStringOr("Destination", ""),
                    readStringList(nbt.getListOrEmpty("Cargo")),
                    nbt.getStringOr("LastEntry", "")
            );
        }

        return record;
    }
}
