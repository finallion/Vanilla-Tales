package com.lion.ghostcrews.wreck;

import java.util.List;

public record WreckIdentity(
        String shipName,
        int crewSize,
        String captainSurname,
        List<String> crewNames,
        int capColor,
        String originPort,
        String destinationPort,
        List<String> cargo,
        String lastEntry
) {
    public String crewName(int index) {
        return index >= 0 && index < crewNames.size() ? crewNames.get(index) : "Sailor";
    }

    public WreckIdentity withCrewSize(int newCrewSize) {
        return new WreckIdentity(
                shipName,
                newCrewSize,
                captainSurname,
                crewNames,
                capColor,
                originPort,
                destinationPort,
                cargo,
                lastEntry
        );
    }
}
