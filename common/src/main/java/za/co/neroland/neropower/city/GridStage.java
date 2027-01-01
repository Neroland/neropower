package za.co.neroland.neropower.city;

/** What a substation is going through. Saved and sent by ordinal: append only. */
public enum GridStage {

    NORMAL,
    /** The reserve runs out soon. Everything still has power. */
    WARNING,
    /** Some districts are switched off so that the others last. */
    SHEDDING,
    /** The essential districts are dark too. */
    BLACKOUT;

    public static GridStage byId(int id) {
        return id >= 0 && id < values().length ? values()[id] : NORMAL;
    }
}
