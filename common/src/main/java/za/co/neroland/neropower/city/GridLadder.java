package za.co.neroland.neropower.city;

/**
 * Decides once a second which districts of a substation have power. It knows numbers only: how much is stored,
 * how much comes in and what every district asks for.
 *
 * <p>When the reserve gets short it warns, then switches off the spare districts, then the normal ones. With
 * nothing left the essential ones go dark too, which is a blackout. Once there is enough again the districts
 * come back one at a time, the essential ones first. With blackouts off it warns and never switches anything off.
 *
 * <p>Nothing here knows a player, a name or a place.
 */
public final class GridLadder {

    /** The most districts one substation supplies. */
    public static final int MAX_DISTRICTS = 8;
    /** Ticks between two steps: supply and demand are per tick, the ladder counts in seconds. */
    public static final int TICKS_PER_STEP = 20;
    /** Seconds of shortage before the ladder acts, and between two districts that come back. */
    public static final int PATIENCE = 5;
    /** Reported instead of a time when the reserve is not going down. */
    public static final int NEVER = Integer.MAX_VALUE;

    /** What the ladder is told about one district. {@code demand} is what it takes, or took while it was on. */
    public record District(boolean present, boolean on, DistrictPriority priority, long demand) {

        public static final District NONE = new District(false, false, DistrictPriority.NORMAL, 0);

        boolean wantsPower() {
            return this.present && this.on;
        }
    }

    /** The server's settings: when to warn and when to switch districts off, in seconds of reserve. */
    public record Settings(boolean blackouts, int warnSeconds, int shedSeconds) {

        public Settings {
            shedSeconds = Math.max(1, shedSeconds);
            warnSeconds = Math.max(shedSeconds, warnSeconds);
        }
    }

    private GridStage stage = GridStage.NORMAL;
    private int cutMask;
    private int shortFor;
    private int warnFor;
    private int restoreIn;
    private int secondsLeft = NEVER;

    public GridStage stage() {
        return this.stage;
    }

    /** Whether the ladder holds this district off. */
    public boolean cut(int district) {
        return (this.cutMask & (1 << district)) != 0;
    }

    public int cutMask() {
        return this.cutMask;
    }

    /** Seconds the reserve lasts as things are, or {@link #NEVER}. */
    public int secondsLeft() {
        return this.secondsLeft;
    }

    /** Put a saved state back. */
    public void restore(GridStage savedStage, int savedMask) {
        this.stage = savedStage;
        this.cutMask = savedMask & ((1 << MAX_DISTRICTS) - 1);
        this.restoreIn = PATIENCE;
    }

    /** How long {@code reserve} lasts at these rates, in seconds. */
    public static int seconds(long reserve, long supply, long demand) {
        long deficit = demand - supply;
        if (deficit <= 0) {
            return NEVER;
        }
        long left = Math.max(0, reserve) / deficit / TICKS_PER_STEP;
        return (int) Math.min(NEVER - 1L, left);
    }

    /**
     * One second passes.
     *
     * @param reserve   energy stored in the substation and its storages
     * @param capacity  what they hold when full
     * @param supply    what comes in per tick from outside, storages not counted
     * @param districts at most {@link #MAX_DISTRICTS}, in feeder order
     * @return whether the stage or any district changed
     */
    public boolean step(long reserve, long capacity, long supply, District[] districts, Settings settings) {
        GridStage stageBefore = this.stage;
        int maskBefore = this.cutMask;
        // A district that is gone or switched off by hand isn't held off by the ladder.
        for (int i = 0; i < MAX_DISTRICTS; i++) {
            if (i >= districts.length || !districts[i].wantsPower()) {
                this.cutMask &= ~(1 << i);
            }
        }
        if (!settings.blackouts()) {
            this.cutMask = 0;
        }
        long demand = demand(districts, this.cutMask);
        this.secondsLeft = seconds(reserve, supply, demand);
        boolean empty = reserve <= 0 && demand > supply;
        if (empty && settings.blackouts()) {
            this.cutMask = all(districts);
            this.shortFor = 0;
            this.restoreIn = PATIENCE;
        } else if (this.secondsLeft < settings.shedSeconds() && settings.blackouts()) {
            this.restoreIn = PATIENCE;
            if (++this.shortFor >= PATIENCE) {
                this.shortFor = 0;
                shed(districts);
            }
        } else {
            this.shortFor = 0;
            bringBack(reserve, capacity, supply, demand, districts, settings);
        }
        this.warnFor = warns(settings) ? Math.min(PATIENCE, this.warnFor + 1) : 0;
        this.stage = stageNow(districts);
        return this.stage != stageBefore || this.cutMask != maskBefore;
    }

    /** A warning needs a fifth more reserve to clear than to start, so it doesn't flicker. */
    private boolean warns(Settings settings) {
        int limit = settings.warnSeconds();
        if (this.stage != GridStage.NORMAL) {
            limit += limit / 5;
        }
        return this.secondsLeft < limit;
    }

    private GridStage stageNow(District[] districts) {
        if (this.cutMask != 0) {
            boolean anyOn = false;
            boolean essentialCut = false;
            for (int i = 0; i < districts.length && i < MAX_DISTRICTS; i++) {
                if (districts[i].wantsPower()) {
                    anyOn |= !cut(i);
                    essentialCut |= cut(i) && districts[i].priority() == DistrictPriority.ESSENTIAL;
                }
            }
            return anyOn && !essentialCut ? GridStage.SHEDDING : GridStage.BLACKOUT;
        }
        boolean keeps = this.stage != GridStage.NORMAL && this.warnFor > 0;
        return keeps || this.warnFor >= PATIENCE ? GridStage.WARNING : GridStage.NORMAL;
    }

    /** Switch off the least important districts still on. Essential ones stay until the reserve is gone. */
    private void shed(District[] districts) {
        for (DistrictPriority priority : new DistrictPriority[] {DistrictPriority.SPARE, DistrictPriority.NORMAL}) {
            int mask = 0;
            for (int i = 0; i < districts.length && i < MAX_DISTRICTS; i++) {
                if (districts[i].wantsPower() && !cut(i) && districts[i].priority() == priority) {
                    mask |= 1 << i;
                }
            }
            if (mask != 0) {
                this.cutMask |= mask;
                return;
            }
        }
    }

    /** Switch the most important dark district back on once there is enough for it. */
    private void bringBack(long reserve, long capacity, long supply, long demand, District[] districts,
            Settings settings) {
        if (this.cutMask == 0) {
            return;
        }
        int next = -1;
        for (int i = 0; i < districts.length && i < MAX_DISTRICTS; i++) {
            if (cut(i) && (next < 0 || districts[i].priority().compareTo(districts[next].priority()) < 0)) {
                next = i;
            }
        }
        long with = demand + Math.max(0, districts[next].demand());
        boolean full = capacity > 0 && reserve >= capacity - capacity / 20;
        boolean enough = reserve > 0 && (full || seconds(reserve, supply, with) >= settings.warnSeconds());
        if (!enough) {
            this.restoreIn = PATIENCE;
            return;
        }
        if (--this.restoreIn <= 0) {
            this.cutMask &= ~(1 << next);
            this.restoreIn = PATIENCE;
        }
    }

    private static int all(District[] districts) {
        int mask = 0;
        for (int i = 0; i < districts.length && i < MAX_DISTRICTS; i++) {
            if (districts[i].wantsPower()) {
                mask |= 1 << i;
            }
        }
        return mask;
    }

    /** What the districts that have power take, together. */
    private static long demand(District[] districts, int cutMask) {
        long sum = 0;
        for (int i = 0; i < districts.length && i < MAX_DISTRICTS; i++) {
            if (districts[i].wantsPower() && (cutMask & (1 << i)) == 0) {
                sum += Math.max(0, districts[i].demand());
            }
        }
        return sum;
    }
}
