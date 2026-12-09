package com.lion.newtenants.site;

public enum Variant {
    HOSTILE("hostile"),
    FRIENDLY("friendly");

    private final String id;

    Variant(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static Variant fromId(String id) {
        return HOSTILE.id.equals(id) ? HOSTILE : FRIENDLY;
    }
}
