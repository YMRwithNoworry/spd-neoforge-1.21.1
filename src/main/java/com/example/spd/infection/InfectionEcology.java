package com.example.spd.infection;

/** Four observable regional infection ecologies derived from local pressure and anchors. */
public enum InfectionEcology {
    TRACE("残留痕迹", "trace"),
    BLOOM("感染滋生", "bloom"),
    MIGRATION("液态迁徙", "migration"),
    NEST("黑潮巢网", "nest");

    private final String displayName;
    private final String id;

    InfectionEcology(String displayName, String id) {
        this.displayName = displayName;
        this.id = id;
    }

    public String displayName() { return displayName; }
    public String id() { return id; }

    public static InfectionEcology from(int pressure, int nodes) {
        if (nodes >= 3 || pressure >= 80) return NEST;
        if (pressure >= 50 || nodes >= 2) return MIGRATION;
        if (pressure >= 25 || nodes >= 1) return BLOOM;
        return TRACE;
    }
}
