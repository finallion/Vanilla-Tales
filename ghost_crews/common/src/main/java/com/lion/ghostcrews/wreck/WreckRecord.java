package com.lion.ghostcrews.wreck;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;

import java.util.ArrayList;
import java.util.List;

public class WreckRecord {
    public boolean pacified;
    public boolean logDropped;
    public boolean chestsScanned;
    public boolean hasLootr;
    public final List<Long> chestPositions = new ArrayList<>();
    public final List<CrewMember> crew = new ArrayList<>();
    public WreckIdentity identity;

    void writeNbt(NbtCompound nbt) {
        nbt.putBoolean("Pacified", pacified);
        nbt.putBoolean("LogDropped", logDropped);
        nbt.putBoolean("ChestsScanned", chestsScanned);
        nbt.putBoolean("HasLootr", hasLootr);
        long[] positions = new long[chestPositions.size()];
        for (int i = 0; i < positions.length; i++) {
            positions[i] = chestPositions.get(i);
        }
        nbt.putLongArray("Chests", positions);
        NbtList crewList = new NbtList();
        for (CrewMember member : crew) {
            NbtCompound memberNbt = new NbtCompound();
            member.writeNbt(memberNbt);
            crewList.add(memberNbt);
        }
        nbt.put("Crew", crewList);

        if (identity != null) {
            writeIdentity(nbt, identity);
        }
    }

    private static void writeIdentity(NbtCompound nbt, WreckIdentity identity) {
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

    private static NbtList stringList(List<String> values) {
        NbtList list = new NbtList();
        for (String value : values) {
            list.add(NbtString.of(value));
        }
        return list;
    }

    private static List<String> readStringList(NbtList list) {
        List<String> values = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            values.add(list.getString(i));
        }
        return values;
    }

    static WreckRecord fromNbt(NbtCompound nbt) {
        WreckRecord record = new WreckRecord();
        record.pacified = nbt.getBoolean("Pacified");
        record.logDropped = nbt.getBoolean("LogDropped");
        record.chestsScanned = nbt.getBoolean("ChestsScanned");
        record.hasLootr = nbt.getBoolean("HasLootr");
        for (long pos : nbt.getLongArray("Chests")) {
            record.chestPositions.add(pos);
        }
        NbtList crewList = nbt.getList("Crew", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < crewList.size(); i++) {
            record.crew.add(CrewMember.fromNbt(crewList.getCompound(i)));
        }

        if (nbt.contains("ShipName")) {
            record.identity = new WreckIdentity(
                    nbt.getString("ShipName"),
                    nbt.getInt("CrewSize"),
                    nbt.getString("Surname"),
                    readStringList(nbt.getList("CrewNames", NbtElement.STRING_TYPE)),
                    nbt.getInt("CapColor"),
                    nbt.getString("Origin"),
                    nbt.getString("Destination"),
                    readStringList(nbt.getList("Cargo", NbtElement.STRING_TYPE)),
                    nbt.getString("LastEntry")
            );
        }

        return record;
    }
}
