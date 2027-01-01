package za.co.neroland.neropower.city;

import org.jetbrains.annotations.Nullable;

/** A block that stands for a grid: a Substation (any block of it) or one of its Grid Feeders. */
public interface GridSource {

    /** The working substation behind this block, or null while there is none. */
    @Nullable
    SubstationBlockEntity gridSubstation();

    /** The feeder this block is, or null for the substation itself. */
    @Nullable
    GridFeederBlockEntity gridFeeder();

    /** How short of power this grid is, or null while there is no working substation. */
    @Nullable
    default GridStage gridStage() {
        SubstationBlockEntity substation = gridSubstation();
        return substation == null ? null : substation.stage();
    }

    /** Whether power flows here now: a working substation and, for a feeder, a district that is switched on. */
    default boolean gridLive() {
        GridFeederBlockEntity feeder = gridFeeder();
        return feeder != null ? feeder.live() : gridSubstation() != null && gridStage() != GridStage.BLACKOUT;
    }
}
