package za.co.neroland.neropower.city;

/** How long a district keeps its power in a shortage. Saved and sent by ordinal: append only. */
public enum DistrictPriority {

    /** Dark only when the substation itself has nothing left, and the first to come back. */
    ESSENTIAL,
    /** Switched off once every spare district is. */
    NORMAL,
    /** Switched off first. */
    SPARE;

    public static DistrictPriority byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : NORMAL;
    }

    public DistrictPriority next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
