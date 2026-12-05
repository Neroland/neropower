package za.co.neroland.neropower.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import za.co.neroland.nerolandcore.map.MapBounds;
import za.co.neroland.neropower.radiation.ContaminationMap;
import za.co.neroland.neropower.radiation.RadiationMath;

/** Which chunks a contamination field query visits, in what order, and what each is worth. */
class ContaminationFieldTest {

    private static List<long[]> visit(MapBounds bounds, int stopAfter) {
        List<long[]> out = new ArrayList<>();
        ContaminationField.forEachChunk(bounds, (cx, cz) -> {
            out.add(new long[] { cx, cz });
            return out.size() < stopAfter;
        });
        return out;
    }

    @Test
    void everyChunkOnceCentreFirstThenRingByRing() {
        List<long[]> cells = visit(MapBounds.around(0, 0, 64), Integer.MAX_VALUE);
        assertEquals(81, cells.size(), "9 x 9 chunks");
        Set<Long> seen = new HashSet<>();
        int lastRing = 0;
        for (long[] c : cells) {
            assertTrue(seen.add(RadiationMath.chunkKey((int) c[0], (int) c[1])), "each chunk once");
            int ring = (int) Math.max(Math.abs(c[0]), Math.abs(c[1]));
            assertTrue(ring >= lastRing, "rings never go back inwards");
            lastRing = ring;
            assertTrue(Math.abs(c[0]) <= 4 && Math.abs(c[1]) <= 4, "inside the bounds");
        }
        assertEquals(0, cells.get(0)[0]);
        assertEquals(0, cells.get(0)[1]);
    }

    @Test
    void wideBoundsAreCutToASquareAboutTheCentre() {
        List<long[]> cells = visit(MapBounds.around(10_000, -10_000, 8_000), Integer.MAX_VALUE);
        assertEquals(ContaminationField.MAX_SIDE * ContaminationField.MAX_SIDE, cells.size());
        int cx = 10_000 >> 4;
        int cz = -10_000 >> 4;
        assertEquals(cx, cells.get(0)[0]);
        assertEquals(cz, cells.get(0)[1]);
        for (long[] c : cells) {
            assertTrue(Math.abs(c[0] - cx) <= ContaminationField.MAX_SIDE / 2
                    && Math.abs(c[1] - cz) <= ContaminationField.MAX_SIDE / 2, "near the centre");
        }
    }

    @Test
    void lopsidedBoundsAreClippedNotPadded() {
        List<long[]> cells = visit(new MapBounds(0, 0, 15, 63), Integer.MAX_VALUE);
        assertEquals(4, cells.size(), "one chunk wide, four long");
        for (long[] c : cells) {
            assertEquals(0, c[0]);
        }
    }

    @Test
    void stopsWhenAsked() {
        assertEquals(5, visit(MapBounds.around(0, 0, 512), 5).size());
    }

    @Test
    void valuesAreTheChunkLevelAndZeroWhenClean() {
        ContaminationMap map = new ContaminationMap();
        map.add(RadiationMath.chunkKey(-3, 7), 420);
        assertEquals(420F, ContaminationField.value(map, -3, 7));
        assertEquals(0F, ContaminationField.value(map, 7, -3));
    }
}
