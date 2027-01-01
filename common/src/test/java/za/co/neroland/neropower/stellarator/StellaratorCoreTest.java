package za.co.neroland.neropower.stellarator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import za.co.neroland.neropower.stellarator.StellaratorCore.Numbers;
import za.co.neroland.neropower.stellarator.StellaratorCore.Phase;
import za.co.neroland.neropower.stellarator.StellaratorCore.Supply;
import za.co.neroland.neropower.stellarator.StellaratorCore.Used;

class StellaratorCoreTest {

    private static final Numbers SMALL = new Numbers(8_000, 5_000_000, 3_600, 12_000, 2, 40, 20);
    private static final Supply PLENTY = new Supply(1_000, 1_000, 1_000, Long.MAX_VALUE);

    private static StellaratorCore burning() {
        StellaratorCore core = new StellaratorCore();
        core.restore(Phase.READY.ordinal(), 0, SMALL.charge(), 0, 0);
        assertTrue(core.tick(SMALL, true, PLENTY).lit());
        return core;
    }

    @Test
    void coolsThenChargesThenBurns() {
        StellaratorCore core = new StellaratorCore();
        int cooling = 0;
        while (core.tick(SMALL, true, PLENTY).made() == 0 && core.phase() != Phase.CHARGING) {
            assertEquals(0, core.addCharge(SMALL, 1_000), "warm coils take nothing");
            cooling++;
        }
        assertEquals(1_800, cooling, 5);
        int charging = 0;
        while (core.phase() == Phase.CHARGING) {
            core.addCharge(SMALL, SMALL.chargePerTick());
            core.tick(SMALL, true, PLENTY);
            charging++;
        }
        assertEquals(3_600, charging, 5);
        assertEquals(Phase.BURNING, core.phase());
        assertEquals(2_000, core.lastOutput());
    }

    @Test
    void climbsToFullPowerInTenMinutes() {
        StellaratorCore core = burning();
        long deuterium = 0;
        for (int i = 0; i < 12_000; i++) {
            deuterium += core.tick(SMALL, true, PLENTY).deuterium();
        }
        assertEquals(8_000, core.lastOutput());
        assertEquals(12_000 * 2, deuterium, 100);
        assertEquals(Phase.BURNING, core.phase());
    }

    @Test
    void waitsForBothGases() {
        StellaratorCore core = new StellaratorCore();
        core.restore(Phase.CHARGING.ordinal(), 0, SMALL.charge(), 0, 0);
        core.tick(SMALL, true, new Supply(1_000, 1_000, 19, 100));
        assertEquals(Phase.READY, core.phase());
    }

    @Test
    void withoutCoolantThePowerFallsAndThePlasmaGoes() {
        StellaratorCore core = burning();
        for (int i = 0; i < 12_000; i++) {
            core.tick(SMALL, true, PLENTY);
        }
        Supply dry = new Supply(0, 1_000, 1_000, Long.MAX_VALUE);
        int ticks = 0;
        boolean fell = false;
        Used used;
        do {
            used = core.tick(SMALL, true, dry);
            fell |= core.lastOutput() > 0 && core.lastOutput() < 7_000;
            ticks++;
        } while (!used.collapsed() && ticks < 10_000);
        assertTrue(fell);
        assertEquals(1_800, ticks, 10);
        assertEquals(0, core.charge());
        assertEquals(Phase.COLLAPSED, core.phase());
        // It starts over by itself, but only from cold.
        while (core.phase() == Phase.COLLAPSED) {
            core.tick(SMALL, true, PLENTY);
        }
        assertEquals(0, core.warmth());
        assertEquals(Phase.CHARGING, core.phase());
    }

    @Test
    void withoutGasThePlasmaLastsHalfAMinute() {
        StellaratorCore core = burning();
        Supply none = new Supply(1_000, 0, 0, Long.MAX_VALUE);
        int ticks = 0;
        while (!core.tick(SMALL, true, none).collapsed()) {
            ticks++;
        }
        assertEquals(620, ticks, 15);
    }

    @Test
    void aFullBufferSavesGasButStopsTheClimb() {
        StellaratorCore core = burning();
        int climb = core.climb();
        int deuterium = 0;
        for (int i = 0; i < 800; i++) {
            deuterium += core.tick(SMALL, true, new Supply(1_000, 1_000, 1_000, 0)).deuterium();
        }
        assertEquals(climb, core.climb());
        assertEquals(400, deuterium, 40);
        assertEquals(Phase.BURNING, core.phase());
    }

    @Test
    void switchedOffColdCoilsKeepTheirCharge() {
        StellaratorCore core = burning();
        assertFalse(core.tick(SMALL, false, PLENTY).collapsed());
        assertEquals(Phase.OFF, core.phase());
        assertEquals(SMALL.charge(), core.charge());
        for (int i = 0; i < 3_000; i++) {
            core.tick(SMALL, false, PLENTY);
        }
        assertEquals(0, core.charge(), "warm coils lose it");
    }

    @Test
    void aBrokenRingLosesItsPlasma() {
        StellaratorCore core = burning();
        assertTrue(core.broken());
        assertEquals(Phase.COLLAPSED, core.phase());
        assertFalse(core.broken());
    }
}
