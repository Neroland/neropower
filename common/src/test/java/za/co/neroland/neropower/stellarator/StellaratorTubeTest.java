package za.co.neroland.neropower.stellarator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import za.co.neroland.neropower.multiblock.StellaratorShape;

class StellaratorTubeTest {

    /** The plasma closes on itself and stays near the blocks it runs through. */
    @Test
    void everyLineIsClosedAndInsideTheRing() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            StellaratorShape.Plan plan = StellaratorShape.plan(size);
            StellaratorTube.Set set = StellaratorTube.of(size);
            check(set.plasma(), plan.radius());
            check(set.plasmaFar(), plan.radius());
            set.bands().forEach(band -> check(band, plan.radius()));
            assertEquals(plan.coils().size(), set.bands().size());
        }
    }

    private static void check(StellaratorTube tube, int radius) {
        assertEquals(tube.rings() * tube.sides() * 3, tube.xyz().length);
        float[] axis = tube.axis();
        for (int i = 0; i < tube.rings(); i++) {
            int a = i * 3;
            int b = (i + 1) % tube.rings() * 3;
            double step = Math.hypot(Math.hypot(axis[a] - axis[b], axis[a + 1] - axis[b + 1]), axis[a + 2] - axis[b + 2]);
            assertTrue(step < 2.0, "no gap in the line: " + step);
        }
        for (int i = 0; i < tube.xyz().length; i += 3) {
            assertTrue(Math.hypot(tube.xyz()[i] + radius, tube.xyz()[i + 2]) < radius + 2.5, "inside the ring");
            assertTrue(Math.abs(tube.xyz()[i + 1]) < 2.0, "near the floor of the ring");
        }
    }
}
