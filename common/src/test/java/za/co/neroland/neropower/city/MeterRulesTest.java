package za.co.neroland.neropower.city;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The Power Meter's sums: nothing passes unpaid, past the limit or through a closed line. */
class MeterRulesTest {

    @Test
    @DisplayName("limits start at none and only grow, and a wrong setting is harmless")
    void limits() {
        assertEquals(0L, MeterRules.limit(0));
        for (int i = 1; i < MeterRules.limits(); i++) {
            assertTrue(MeterRules.limit(i) > MeterRules.limit(i - 1));
        }
        assertEquals(0L, MeterRules.limit(-5));
        assertEquals(MeterRules.limit(MeterRules.limits() - 1), MeterRules.limit(Integer.MAX_VALUE));
    }

    @Test
    @DisplayName("a day is 24,000 ticks")
    void days() {
        assertEquals(0L, MeterRules.day(23_999L));
        assertEquals(1L, MeterRules.day(24_000L));
        assertEquals(-1L, MeterRules.day(-1L));
    }

    @Test
    @DisplayName("prices stay between free and the highest price")
    void prices() {
        assertEquals(0, MeterRules.price(3, -10));
        assertEquals(13, MeterRules.price(3, 10));
        assertEquals(MeterRules.MAX_PRICE, MeterRules.price(MeterRules.MAX_PRICE, 100));
    }

    @Test
    @DisplayName("what passes is the least of the rate, the limit and the credit")
    void passable() {
        assertEquals(0L, MeterRules.passable(false, 500L, 0L, 0L, false, 0L));
        assertEquals(500L, MeterRules.passable(true, 500L, 0L, 9_999_999L, false, 0L));
        assertEquals(100L, MeterRules.passable(true, 500L, 10_000L, 9_900L, false, 0L));
        assertEquals(0L, MeterRules.passable(true, 500L, 10_000L, 12_000L, false, 0L));
        assertEquals(40L, MeterRules.passable(true, 500L, 0L, 0L, true, 40L));
        assertEquals(0L, MeterRules.passable(true, 500L, 0L, 0L, true, 0L));
    }

    @Test
    @DisplayName("a customer buys whole lots, about two seconds ahead, and never more than they can pay")
    void buying() {
        assertEquals(1L, MeterRules.lotsToBuy(0L, 0L));
        assertEquals(0L, MeterRules.lotsToBuy(1_000L, 400L));
        assertEquals(20L, MeterRules.lotsToBuy(0L, 10_000L));
        assertEquals(16L, MeterRules.lotsToBuy(4_500L, 10_000L));
        assertEquals(3L, MeterRules.affordable(20L, 15L, 5));
        assertEquals(0L, MeterRules.affordable(20L, 4L, 5));
        assertEquals(0L, MeterRules.affordable(20L, -4L, 5));
        assertEquals(20L, MeterRules.affordable(20L, 0L, 0));
    }

    @Test
    @DisplayName("the warning counts the credit and the money left, and a huge balance does not overflow")
    void secondsLeft() {
        assertEquals(GridLadder.NEVER, MeterRules.secondsLeft(0L, 0L, 0, 500L));
        assertEquals(GridLadder.NEVER, MeterRules.secondsLeft(0L, 0L, 5, 0L));
        assertEquals(6L, MeterRules.secondsLeft(1_000L, 10L, 5, 500L));
        assertTrue(MeterRules.secondsLeft(1_000L, Long.MAX_VALUE, 1, 1L) > 0L);
    }

    @Test
    @DisplayName("the comparator reads the share of the limit, or of the most the line carries")
    void signal() {
        assertEquals(0, MeterRules.signal(0L, 50L, 0L, 1_000L));
        assertEquals(1, MeterRules.signal(0L, 0L, 1L, 1_000L));
        assertEquals(15, MeterRules.signal(0L, 0L, 1_000L, 1_000L));
        assertEquals(8, MeterRules.signal(10_000L, 5_000L, 900L, 1_000L));
        assertEquals(15, MeterRules.signal(10_000L, 12_000L, 0L, 1_000L));
    }
}
