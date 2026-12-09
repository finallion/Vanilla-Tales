package com.lion.occupiedvillages.village;

public enum GarrisonRole {
    GUARD,
    PATROL,
    LEADER;

    public static GarrisonRole fromString(String name) {
        for (GarrisonRole role : values()) {
            if (role.name().equalsIgnoreCase(name)) {
                return role;
            }
        }
        return GUARD;
    }
}
