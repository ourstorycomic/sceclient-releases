package me.ethan.sceclient.features.practice;

public enum PracticeModeType {
    BRIDGE("Bridge Practice"),
    BLOCK_IN("Block-In Practice"),
    PVP("PvP Practice"),
    CLUTCH("Clutch Practice");

    private final String displayName;

    PracticeModeType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return this.displayName;
    }
}