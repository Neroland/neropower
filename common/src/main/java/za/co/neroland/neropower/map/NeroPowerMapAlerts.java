package za.co.neroland.neropower.map;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import za.co.neroland.nerolandcore.link.LinkAlert;
import za.co.neroland.nerolandcore.map.MapAlert;
import za.co.neroland.nerolandcore.map.MapAlerts;
import za.co.neroland.nerolandcore.map.MapLabel;
import za.co.neroland.neropower.NeroPowerCommon;
import za.co.neroland.neropower.failure.FailureStage;

/**
 * Located failure alerts for a map consumer (Core 1.27.0 {@link MapAlerts}). Raised by
 * {@code FailureTelegraph} for exactly the player its Core link alert goes to (the machine's recorded owner),
 * never to a nearby or nearest player: WARN while a machine is UNSTABLE, CRITICAL once it FAILS, at the
 * machine's own position, and cleared when it falls back below UNSTABLE. One alert per machine (its id does not
 * name the stage), so a later stage replaces the earlier one.
 *
 * <p>Nothing is stored or logged: Core hands the alert to its listeners and forgets it. The position is the
 * machine's, never a player's; the label names the stage only.
 */
public final class NeroPowerMapAlerts {

    /** The link module id the alerts carry (Core matches it against the module's cards and alerts). */
    public static final String MODULE_ID = NeroPowerCommon.MOD_ID;
    /** How long a consumer may show an alert, in seconds: Core's longest. */
    static final int TTL_SECONDS = MapAlert.MAX_TTL;

    /** What a stage transition does to the owner's map alert. */
    public enum Change {
        /** Raise (or replace) the alert for the stage entered. */
        RAISE,
        /** Clear the alert: the machine is back below UNSTABLE. */
        CLEAR,
        /** Nothing to do. */
        NONE
    }

    private NeroPowerMapAlerts() {
    }

    /**
     * The rule, pure: a transition into UNSTABLE or FAILURE (up, or FAILURE back down to UNSTABLE) raises; a
     * transition from UNSTABLE or worse to below it clears; anything else does nothing.
     */
    public static Change change(FailureStage from, FailureStage to) {
        if (from == to) {
            return Change.NONE;
        }
        if (serious(to)) {
            return Change.RAISE;
        }
        return serious(from) ? Change.CLEAR : Change.NONE;
    }

    private static boolean serious(FailureStage stage) {
        return stage.compareTo(FailureStage.UNSTABLE) >= 0;
    }

    /** The alert for {@code stage} at {@code pos}: CRITICAL on FAILURE, otherwise WARN. Pure. */
    static MapAlert alert(String id, ResourceKey<Level> dimension, BlockPos pos, FailureStage stage) {
        boolean failed = stage == FailureStage.FAILURE;
        return MapAlert.of(id, MODULE_ID, failed ? LinkAlert.Severity.CRITICAL : LinkAlert.Severity.WARN,
                dimension, pos, TTL_SECONDS)
                .withLabel(MapLabel.translatable(failed ? "map.alert.neropower.failed" : "map.alert.neropower.unstable"));
    }

    /**
     * Apply {@code change} for {@code owner}, the player the machine's link alert goes to. Failures are
     * swallowed: a map consumer is a nice-to-have, the failure model is not.
     */
    public static void apply(Change change, UUID owner, ResourceKey<Level> dimension, BlockPos pos, String id,
            FailureStage stage) {
        try {
            switch (change) {
                case RAISE -> MapAlerts.raise(owner, alert(id, dimension, pos, stage));
                case CLEAR -> MapAlerts.clear(owner, MODULE_ID, id);
                case NONE -> {
                    // nothing
                }
            }
        } catch (RuntimeException | LinkageError e) {
            NeroPowerCommon.LOGGER.debug("[NeroPower] map alert skipped: {}", e.getClass().getSimpleName());
        }
    }
}
