package za.co.neroland.neropower.multiblock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SubstationShapeTest {

    private static final int[][] BACKS = {{0, 1}, {0, -1}, {1, 0}, {-1, 0}};

    private static GridProbe built(int backX, int backZ) {
        GridProbe probe = new GridProbe();
        probe.cube(SubstationShape.bounds(5, 64, -3, backX, backZ), Cell.SUBSTATION_TRANSFORMER);
        probe.set(5, 64, -3, Cell.SUBSTATION);
        return probe;
    }

    @Test
    void formsInAllFourDirections() {
        for (int[] back : BACKS) {
            ShapeResult result = SubstationShape.evaluate(built(back[0], back[1]), 5, 64, -3, back[0], back[1]);
            assertTrue(result.valid());
            assertEquals(SubstationShape.TRANSFORMERS, result.count(Cell.SUBSTATION_TRANSFORMER));
            // The front stays outside the box.
            assertFalse(result.bounds().contains(5 - back[0], 64, -3 - back[1]));
            assertTrue(result.bounds().contains(5 + back[0], 65, -3 + back[1]));
        }
    }

    @Test
    void oneMissingBlockIsEnoughToUnform() {
        for (int[] back : BACKS) {
            Bounds box = SubstationShape.bounds(5, 64, -3, back[0], back[1]);
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        if (x == 5 && y == 64 && z == -3) {
                            continue;
                        }
                        GridProbe probe = built(back[0], back[1]);
                        probe.set(x, y, z, Cell.AIR);
                        assertFalse(SubstationShape.evaluate(probe, 5, 64, -3, back[0], back[1]).valid());
                    }
                }
            }
        }
    }

    @Test
    void anUnloadedCornerOrAWrongDirectionUnforms() {
        GridProbe probe = built(0, 1);
        probe.unload(6, 65, -2);
        assertFalse(SubstationShape.evaluate(probe, 5, 64, -3, 0, 1).valid());
        assertFalse(SubstationShape.evaluate(built(0, 1), 5, 64, -3, 0, -1).valid());
        assertFalse(SubstationShape.evaluate(built(0, 1), 5, 64, -3, 0, 0).valid());
    }
}
