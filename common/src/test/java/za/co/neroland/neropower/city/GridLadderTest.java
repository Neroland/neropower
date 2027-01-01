package za.co.neroland.neropower.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import za.co.neroland.neropower.city.GridLadder.District;
import za.co.neroland.neropower.city.GridLadder.Settings;

class GridLadderTest {

    private static final Settings ON = new Settings(true, 300, 120);
    private static final Settings OFF = new Settings(false, 300, 120);
    private static final long FULL = 10_000_000;

    private static District[] city(long each) {
        return new District[] {
            new District(true, true, DistrictPriority.ESSENTIAL, each),
            new District(true, true, DistrictPriority.NORMAL, each),
            new District(true, true, DistrictPriority.SPARE, each),
        };
    }

    private static void run(GridLadder ladder, int seconds, long reserve, long supply, District[] city, Settings s) {
        for (int i = 0; i < seconds; i++) {
            ladder.step(reserve, FULL, supply, city, s);
        }
    }

    @Test
    void enoughSupplyChangesNothing() {
        GridLadder ladder = new GridLadder();
        run(ladder, 60, 0, 300, city(100), ON);
        assertEquals(GridStage.NORMAL, ladder.stage());
        assertEquals(0, ladder.cutMask());
        assertEquals(GridLadder.NEVER, ladder.secondsLeft());
    }

    @Test
    void secondsLeftCountsTicks() {
        assertEquals(50, GridLadder.seconds(100_000, 0, 100));
        assertEquals(GridLadder.NEVER, GridLadder.seconds(0, 100, 100));
        assertEquals(0, GridLadder.seconds(0, 0, 1));
    }

    @Test
    void warnsFirstAndOnlyAfterAFewSeconds() {
        GridLadder ladder = new GridLadder();
        // 300 a tick short: four minutes left.
        long reserve = 300L * 20 * 240;
        run(ladder, GridLadder.PATIENCE - 1, reserve, 0, city(100), ON);
        assertEquals(GridStage.NORMAL, ladder.stage());
        run(ladder, 60, reserve, 0, city(100), ON);
        assertEquals(GridStage.WARNING, ladder.stage());
        assertEquals(0, ladder.cutMask());
    }

    @Test
    void aWarningDoesNotFlicker() {
        GridLadder ladder = new GridLadder();
        run(ladder, 10, 300L * 20 * 299, 0, city(100), ON);
        assertEquals(GridStage.WARNING, ladder.stage());
        run(ladder, 10, 300L * 20 * 320, 0, city(100), ON);
        assertEquals(GridStage.WARNING, ladder.stage());
        run(ladder, 1, 300L * 20 * 400, 0, city(100), ON);
        assertEquals(GridStage.NORMAL, ladder.stage());
    }

    @Test
    void shedsSpareThenNormalAndKeepsEssential() {
        GridLadder ladder = new GridLadder();
        long reserve = 20L * 100 * 100;
        run(ladder, GridLadder.PATIENCE, reserve, 0, city(100), ON);
        assertEquals(0b100, ladder.cutMask());
        assertEquals(GridStage.SHEDDING, ladder.stage());
        run(ladder, GridLadder.PATIENCE, reserve, 0, city(100), ON);
        assertEquals(0b110, ladder.cutMask());
        run(ladder, 60, reserve, 0, city(100), ON);
        assertFalse(ladder.cut(0), "essential districts last until the reserve is gone");
        assertEquals(GridStage.SHEDDING, ladder.stage());
    }

    @Test
    void sheddingStopsAsSoonAsItIsEnough() {
        GridLadder ladder = new GridLadder();
        // Without the spare district the supply covers the rest.
        run(ladder, 120, 20L * 100 * 60, 200, city(100), ON);
        assertEquals(0b100, ladder.cutMask());
    }

    @Test
    void anEmptyReserveIsABlackoutAtOnce() {
        GridLadder ladder = new GridLadder();
        assertTrue(ladder.step(0, FULL, 50, city(100), ON));
        assertEquals(0b111, ladder.cutMask());
        assertEquals(GridStage.BLACKOUT, ladder.stage());
    }

    @Test
    void districtsComeBackOneByOneEssentialFirst() {
        GridLadder ladder = new GridLadder();
        ladder.step(0, FULL, 0, city(100), ON);
        int[] expected = {0b110, 0b100, 0b000};
        for (int mask : expected) {
            run(ladder, GridLadder.PATIENCE, 500_000, 1_000, city(100), ON);
            assertEquals(mask, ladder.cutMask());
        }
        assertEquals(GridStage.NORMAL, ladder.stage());
    }

    @Test
    void nothingComesBackWhileItWouldFailAgain() {
        GridLadder ladder = new GridLadder();
        ladder.step(0, FULL, 50, city(100), ON);
        run(ladder, 120, 20_000, 50, city(100), ON);
        assertEquals(0b111, ladder.cutMask());
    }

    @Test
    void aFullReserveBringsADistrictBackEvenWithLittleSupply() {
        GridLadder ladder = new GridLadder();
        District[] hungry = city(1_000_000);
        ladder.step(0, FULL, 0, hungry, ON);
        run(ladder, GridLadder.PATIENCE, FULL, 0, hungry, ON);
        assertFalse(ladder.cut(0));
    }

    @Test
    void withBlackoutsOffItOnlyWarns() {
        GridLadder ladder = new GridLadder();
        run(ladder, 60, 0, 0, city(100), OFF);
        assertEquals(0, ladder.cutMask());
        assertEquals(GridStage.WARNING, ladder.stage());
    }

    @Test
    void turningBlackoutsOffFreesEveryDistrict() {
        GridLadder ladder = new GridLadder();
        ladder.step(0, FULL, 0, city(100), ON);
        ladder.step(0, FULL, 0, city(100), OFF);
        assertEquals(0, ladder.cutMask());
    }

    @Test
    void aDistrictSwitchedOffByHandIsNotCounted() {
        GridLadder ladder = new GridLadder();
        District[] city = city(100);
        city[2] = new District(true, false, DistrictPriority.SPARE, 100);
        run(ladder, 60, 20L * 100 * 60, 200, city, ON);
        assertEquals(0, ladder.cutMask());
        assertEquals(GridStage.NORMAL, ladder.stage());
    }

    @Test
    void aSavedStateComesBack() {
        GridLadder ladder = new GridLadder();
        ladder.restore(GridStage.SHEDDING, 0b1_0000_0100);
        assertEquals(0b100, ladder.cutMask());
        assertEquals(GridStage.SHEDDING, ladder.stage());
    }
}
