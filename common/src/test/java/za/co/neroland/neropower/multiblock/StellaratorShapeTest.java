package za.co.neroland.neropower.multiblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class StellaratorShapeTest {

    private static final int[][] WAYS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    private static Map<List<Integer>, Cell> built(int size, int ox, int oz) {
        Map<List<Integer>, Cell> world = new HashMap<>();
        for (StellaratorShape.Part part : StellaratorShape.plan(size).parts()) {
            world.put(List.of(part.dx(ox, oz), part.up(), part.dz(ox, oz)), part.cell());
        }
        return world;
    }

    private static Probe probe(Map<List<Integer>, Cell> world) {
        return (x, y, z) -> world.getOrDefault(List.of(x, y, z), Cell.AIR);
    }

    @Test
    void everySizeFormsInEveryDirection() {
        int[] widths = {11, 15, 19};
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            for (int[] way : WAYS) {
                ShapeResult result = StellaratorShape.evaluate(probe(built(size, way[0], way[1])), 0, 0, 0, way[0], way[1], size);
                assertTrue(result.valid());
                assertEquals(widths[size], result.size());
                assertEquals(widths[size], result.bounds().maxX() - result.bounds().minX() + 1);
                assertEquals(-way[0] * (widths[size] - 3) / 2, result.centreX());
            }
        }
    }

    @Test
    void oneMissingBlockIsEnoughToUnform() {
        for (StellaratorShape.Part part : StellaratorShape.plan(0).parts()) {
            Map<List<Integer>, Cell> world = built(0, 0, 1);
            world.remove(List.of(part.dx(0, 1), part.up(), part.dz(0, 1)));
            assertFalse(StellaratorShape.evaluate(probe(world), 0, 0, 0, 0, 1, 0).valid());
            assertEquals(1, StellaratorShape.missing(probe(world), 0, 0, 0, 0, 1, 0, part.cell()));
        }
    }

    @Test
    void theVesselIsAClosedRingOfTouchingBlocks() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            List<StellaratorShape.Part> path = StellaratorShape.plan(size).path();
            assertEquals(8 * StellaratorShape.plan(size).radius(), path.size());
            for (int i = 0; i < path.size(); i++) {
                StellaratorShape.Part a = path.get(i);
                StellaratorShape.Part b = path.get((i + 1) % path.size());
                assertEquals(1, Math.abs(a.out() - b.out()) + Math.abs(a.side() - b.side()));
            }
        }
    }

    @Test
    void noPlaceIsUsedTwiceAndTheCoreKeepsItsFreeFaces() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            StellaratorShape.Plan plan = StellaratorShape.plan(size);
            Set<List<Integer>> seen = new HashSet<>();
            seen.add(List.of(0, 0, 0));
            for (StellaratorShape.Part part : plan.parts()) {
                assertTrue(seen.add(List.of(part.out(), part.up(), part.side())), part.toString());
                assertTrue(part.out() <= 1 && part.out() >= 1 - (plan.width() - 1));
            }
            for (List<Integer> face : List.of(List.of(1, 0, 0), List.of(-1, 0, 0), List.of(0, 1, 0), List.of(0, -1, 0))) {
                assertFalse(seen.contains(face));
            }
            assertTrue(plan.parts().size() < 200);
        }
    }

    @Test
    void theTwoCoilsNeverHaveAWideGap() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            for (List<StellaratorShape.Part> coil : StellaratorShape.plan(size).coils()) {
                for (int i = 1; i < coil.size(); i++) {
                    StellaratorShape.Part a = coil.get(i - 1);
                    StellaratorShape.Part b = coil.get(i);
                    int gap = Math.max(Math.abs(a.out() - b.out()), Math.max(Math.abs(a.up() - b.up()),
                            Math.abs(a.side() - b.side())));
                    assertTrue(gap <= 2, "size " + size + ": " + a + " to " + b);
                }
            }
        }
    }
}
