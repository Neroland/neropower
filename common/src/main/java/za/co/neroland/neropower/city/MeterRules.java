package za.co.neroland.neropower.city;

/** The sums of a Power Meter: what may pass, what a customer buys ahead, and the day's limit. Pure. */
public final class MeterRules {

    /** Energy sold for one price. */
    public static final long LOT = 1_000L;
    public static final int MAX_PRICE = 9_999;
    /** A game day, in ticks. */
    private static final long DAY = 24_000L;
    private static final long[] LIMITS = {0L, 10_000L, 50_000L, 100_000L, 250_000L, 500_000L, 1_000_000L, 2_500_000L,
        5_000_000L, 10_000_000L, 50_000_000L};

    private MeterRules() {
    }

    public static int limits() {
        return LIMITS.length;
    }

    /** The day's limit at a setting; 0 is no limit. */
    public static long limit(int setting) {
        return LIMITS[Math.max(0, Math.min(LIMITS.length - 1, setting))];
    }

    public static long day(long gameTime) {
        return Math.floorDiv(gameTime, DAY);
    }

    public static int price(int now, int change) {
        return Math.max(0, Math.min(MAX_PRICE, now + change));
    }

    /**
     * What may still pass.
     *
     * @param open   whether the line is switched on
     * @param rate   the most that may pass now
     * @param limit  the day's limit, 0 for none
     * @param today  what has passed today
     * @param sold   whether what passes has to be paid
     * @param credit what has been paid ahead
     */
    public static long passable(boolean open, long rate, long limit, long today, boolean sold, long credit) {
        if (!open) {
            return 0L;
        }
        long most = Math.max(0L, rate);
        if (limit > 0L) {
            most = Math.min(most, Math.max(0L, limit - today));
        }
        return sold ? Math.min(most, Math.max(0L, credit)) : most;
    }

    /** Lots to buy so that the line can go on for two more seconds like the last one, and at least one lot. */
    public static long lotsToBuy(long credit, long lastSecond) {
        long target = Math.max(LOT, 2L * Math.max(0L, lastSecond));
        return credit >= target ? 0L : (target - Math.max(0L, credit) + LOT - 1L) / LOT;
    }

    /** As many of {@code lots} as {@code balance} pays for. */
    public static long affordable(long lots, long balance, int price) {
        return price <= 0 ? lots : Math.min(lots, Math.max(0L, balance) / price);
    }

    /** Seconds the customer's money lasts at the last second's use, or {@link GridLadder#NEVER}. */
    public static long secondsLeft(long credit, long balance, int price, long lastSecond) {
        if (price <= 0 || lastSecond <= 0L) {
            return GridLadder.NEVER;
        }
        long lots = Math.min(Math.max(0L, balance) / price, Long.MAX_VALUE / 4 / LOT);
        return (Math.max(0L, credit) + lots * LOT) / lastSecond;
    }

    /** Comparator signal: the share of the day's limit that is used, or of the most the line can carry. */
    public static int signal(long limit, long today, long lastSecond, long maxSecond) {
        long part = limit > 0L ? today : lastSecond;
        long whole = limit > 0L ? limit : maxSecond;
        if (part <= 0L || whole <= 0L) {
            return 0;
        }
        return part >= whole ? 15 : 1 + (int) (14.0D * part / whole);
    }
}
