package za.co.neroland.neropower.stellarator;

/**
 * What a stellarator does, as plain numbers: cool the coils, charge them, light the plasma, and let it
 * climb slowly to full power. Coils that get warm or lose their charge drop the plasma. Nothing breaks
 * then: the charge is gone, and the ring has to be cold again before it starts over.
 */
public final class StellaratorCore {

    /** Coil warmth of a ring at room temperature (0 is cold). */
    public static final int WARM = 1_000_000;
    /** Coils at or below this can take a charge. */
    public static final int COLD_ENOUGH = 100_000;
    /** Above this the coils no longer hold their charge, and a burning ring loses power. */
    public static final int TOO_WARM = 250_000;
    /** A burning ring drops its plasma here. */
    public static final int COLLAPSE_WARMTH = 600_000;
    /** What a collapse heats the coils up to. */
    public static final int AFTER_COLLAPSE = 800_000;
    /** Ticks from room temperature to cold. */
    static final int COOL_TICKS = 2_000;
    /** Ticks from cold to room temperature without coolant. */
    static final int WARM_TICKS = 3_000;
    /** Ticks a full charge lasts once nothing keeps it up. */
    static final int DRAIN_TICKS = 1_200;
    /** Output at the start of a burn, in thousandths. */
    public static final int FIRST_OUTPUT = 250;
    /** The least share of the fuel a ring burns when nobody takes its energy, in thousandths. */
    public static final int LEAST_BURN = 250;

    /** What the ring is doing. Saved and sent: add new ones at the end. */
    public enum Phase {
        /** Switched off. */
        OFF,
        /** The coils are being cooled. */
        COOLING,
        /** The coils take their charge. */
        CHARGING,
        /** Cold and charged, waiting for both gases. */
        READY,
        /** Plasma. */
        BURNING,
        /** The plasma is gone; the coils must get cold again. */
        COLLAPSED;

        private static final Phase[] VALUES = values();

        public static Phase of(int id) {
            return id >= 0 && id < VALUES.length ? VALUES[id] : OFF;
        }
    }

    /**
     * The numbers of one size.
     *
     * @param output      energy a tick at full power
     * @param charge      energy the coils need before a start
     * @param chargeTicks the least time a full charge takes
     * @param climbTicks  from the first plasma to full power
     * @param coolant     mB of coolant a tick
     * @param deuterium   mB a second at full burn
     * @param helium3     mB a second at full burn
     */
    public record Numbers(long output, long charge, int chargeTicks, int climbTicks, int coolant, int deuterium,
            int helium3) {

        /** The most energy the coils take in a tick. */
        public long chargePerTick() {
            return Math.max(1L, (this.charge + this.chargeTicks - 1) / this.chargeTicks);
        }
    }

    /** What is at hand this tick. */
    public record Supply(int coolant, int deuterium, int helium3, long room) {
    }

    /** What the tick used and made. */
    public record Used(int coolant, int deuterium, int helium3, long made, boolean lit, boolean collapsed) {
    }

    private Phase phase = Phase.OFF;
    private int warmth = WARM;
    private long charge;
    private int climb;
    /** Burn already paid for, in thousandths of a tick. */
    private int fuel;
    private long lastOutput;

    public Phase phase() {
        return this.phase;
    }

    public int warmth() {
        return this.warmth;
    }

    public long charge() {
        return this.charge;
    }

    public int climb() {
        return this.climb;
    }

    public int fuel() {
        return this.fuel;
    }

    /** Energy made in the last tick. */
    public long lastOutput() {
        return this.lastOutput;
    }

    /** Whether there is plasma but no gas left to keep it up. */
    public boolean starved() {
        return this.phase == Phase.BURNING && this.fuel <= 0;
    }

    /** Share of full power the plasma has climbed to, in thousandths. */
    public int power(Numbers numbers) {
        if (this.phase != Phase.BURNING) {
            return 0;
        }
        int climbed = (int) ((long) (1000 - FIRST_OUTPUT) * this.climb / Math.max(1, numbers.climbTicks()));
        return Math.min(1000, FIRST_OUTPUT + climbed);
    }

    /** Energy the coils would take now. */
    public long chargeRoom(Numbers numbers) {
        return this.phase == Phase.CHARGING ? Math.max(0L, numbers.charge() - this.charge) : 0L;
    }

    /** Put energy into the coils; returns what they took. */
    public long addCharge(Numbers numbers, long energy) {
        long taken = Math.max(0L, Math.min(energy, chargeRoom(numbers)));
        this.charge += taken;
        return taken;
    }

    /** One tick of a whole ring. */
    public Used tick(Numbers numbers, boolean on, Supply supply) {
        this.lastOutput = 0L;
        int coolant = 0;
        if (on && supply.coolant() >= numbers.coolant()) {
            coolant = numbers.coolant();
            this.warmth = Math.max(0, this.warmth - WARM / COOL_TICKS);
        } else {
            this.warmth = Math.min(WARM, this.warmth + WARM / WARM_TICKS);
        }
        this.charge = Math.min(this.charge, numbers.charge());
        if (this.warmth > TOO_WARM) {
            this.charge = Math.max(0L, this.charge - drain(numbers));
        }
        if (!on) {
            // A ring that is switched off lets its plasma go gently and keeps its charge while it is cold.
            this.phase = Phase.OFF;
            this.climb = 0;
            return new Used(0, 0, 0, 0L, false, false);
        }
        if (this.phase == Phase.BURNING) {
            return burn(numbers, supply, coolant, false);
        }
        this.climb = 0;
        if (this.phase == Phase.COLLAPSED && this.warmth > 0) {
            return new Used(coolant, 0, 0, 0L, false, false);
        }
        boolean cold = this.warmth <= (this.phase == Phase.CHARGING || this.phase == Phase.READY ? TOO_WARM : COLD_ENOUGH);
        if (!cold) {
            this.phase = Phase.COOLING;
        } else if (this.charge < numbers.charge()) {
            this.phase = Phase.CHARGING;
        } else if (this.fuel > 0 || supply.deuterium() >= numbers.deuterium() && supply.helium3() >= numbers.helium3()) {
            this.phase = Phase.BURNING;
            return burn(numbers, supply, coolant, true);
        } else {
            this.phase = Phase.READY;
        }
        return new Used(coolant, 0, 0, 0L, false, false);
    }

    private Used burn(Numbers numbers, Supply supply, int coolant, boolean lit) {
        int deuterium = 0;
        int helium3 = 0;
        if (this.fuel <= 0 && supply.deuterium() >= numbers.deuterium() && supply.helium3() >= numbers.helium3()) {
            deuterium = numbers.deuterium();
            helium3 = numbers.helium3();
            this.fuel += 20_000;
        }
        long made = 0L;
        if (this.fuel > 0) {
            long most = numbers.output() * power(numbers) / 1000L;
            made = Math.max(0L, Math.min(most, supply.room()));
            int share = most <= 0L ? LEAST_BURN : (int) Math.max(LEAST_BURN, made * 1000L / most);
            this.fuel = Math.max(0, this.fuel - share);
            this.charge = Math.min(numbers.charge(), this.charge + drain(numbers));
            if (this.warmth > TOO_WARM) {
                this.climb = Math.max(0, this.climb - numbers.climbTicks() / 200);
            } else if (made >= most) {
                this.climb = Math.min(numbers.climbTicks(), this.climb + 1);
            }
        } else {
            // No gas: the plasma fades, and the coils spend their charge holding on to what is left.
            this.charge = Math.max(0L, this.charge - drain(numbers));
            this.climb = Math.max(0, this.climb - numbers.climbTicks() / 200);
        }
        this.lastOutput = made;
        if (this.warmth >= COLLAPSE_WARMTH || this.charge * 2 < numbers.charge()) {
            this.phase = Phase.COLLAPSED;
            this.warmth = Math.max(this.warmth, AFTER_COLLAPSE);
            this.charge = 0L;
            this.climb = 0;
            this.fuel = 0;
            return new Used(coolant, deuterium, helium3, made, false, true);
        }
        return new Used(coolant, deuterium, helium3, made, lit, false);
    }

    /** The ring came apart: the plasma is gone. Returns whether there was any. */
    public boolean broken() {
        boolean plasma = this.phase == Phase.BURNING;
        if (plasma) {
            this.phase = Phase.COLLAPSED;
            this.warmth = Math.max(this.warmth, AFTER_COLLAPSE);
            this.charge = 0L;
            this.fuel = 0;
        }
        this.climb = 0;
        this.lastOutput = 0L;
        return plasma;
    }

    private static long drain(Numbers numbers) {
        return Math.max(1L, numbers.charge() / DRAIN_TICKS);
    }

    /** A ring on show: cold, charged and at full output. */
    public void show(Numbers numbers) {
        restore(Phase.BURNING.ordinal(), 0, numbers.charge(), numbers.climbTicks(), 1);
        this.lastOutput = numbers.output();
    }

    /** Put back what was saved; anything out of range is cut to it. */
    public void restore(int savedPhase, int savedWarmth, long savedCharge, int savedClimb, int savedFuel) {
        this.phase = Phase.of(savedPhase);
        this.warmth = Math.max(0, Math.min(WARM, savedWarmth));
        this.charge = Math.max(0L, savedCharge);
        this.climb = Math.max(0, savedClimb);
        this.fuel = Math.max(0, Math.min(20_000, savedFuel));
    }
}
