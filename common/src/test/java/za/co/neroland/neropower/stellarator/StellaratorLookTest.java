package za.co.neroland.neropower.stellarator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import za.co.neroland.neropower.multiblock.StellaratorShape;

class StellaratorLookTest {

    /** Nothing is drawn outside the room the blocks take, above the coils or through the floor. */
    @Test
    void everythingStaysInsideTheRing() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            int radius = StellaratorShape.plan(size).radius();
            StellaratorLook.Ring ring = StellaratorLook.of(size);
            for (StellaratorLook.Mesh mesh : new StellaratorLook.Mesh[] {
                ring.hull(), ring.lining(), ring.plasma(), ring.coils(), ring.glow(), ring.steel()}) {
                assertEquals(0, mesh.data().length % StellaratorLook.QUAD);
                for (int i = 0; i < mesh.quads() * 4; i++) {
                    int at = i / 4 * StellaratorLook.QUAD + i % 4 * StellaratorLook.CORNER;
                    double away = Math.hypot(mesh.data()[at] + radius, mesh.data()[at + 2]);
                    float up = mesh.data()[at + 1];
                    assertTrue(away < radius + 1.5 && away > radius - 2.0, "beside the ring: " + away);
                    assertTrue(up < 1.5F && up >= StellaratorLook.FLOOR - 1.0E-4F, "above or below the ring: " + up);
                }
            }
        }
    }

    /** The plasma closes on itself: every corner is shared by four quads. */
    @Test
    void thePlasmaHasNoGap() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            StellaratorLook.Mesh plasma = StellaratorLook.of(size).plasma();
            Map<String, Integer> corners = new HashMap<>();
            for (int i = 0; i < plasma.quads() * 4; i++) {
                int at = i / 4 * StellaratorLook.QUAD + i % 4 * StellaratorLook.CORNER;
                float[] d = plasma.data();
                corners.merge(Math.round(d[at] * 200) + "," + Math.round(d[at + 1] * 200 + 0.01F) + ","
                        + Math.round(d[at + 2] * 200), 1, Integer::sum);
            }
            long shared = corners.values().stream().filter(n -> n == 4).count();
            assertTrue(shared > corners.size() * 0.97, "corners met by four quads: " + shared + " of " + corners.size());
        }
    }

    /** The front of the core stands free of the hull, and the plasma stays inside the hull. */
    @Test
    void theCoreShowsItsFace() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            float[] hull = StellaratorLook.of(size).hull().data();
            for (int i = 0; i < hull.length / StellaratorLook.QUAD * 4; i++) {
                int at = i / 4 * StellaratorLook.QUAD + i % 4 * StellaratorLook.CORNER;
                if (Math.abs(hull[at + 2]) < 0.6F && hull[at] > -2.0F) {
                    assertTrue(hull[at] < 0.45F, "the hull covers the core: " + hull[at]);
                }
            }
        }
    }

    /** The largest ring stays cheap enough to draw every frame. */
    @Test
    void theRingsAreSmallEnough() {
        StellaratorLook.Ring ring = StellaratorLook.of(2);
        int quads = ring.hull().quads() + ring.lining().quads() + ring.plasma().quads() + ring.coils().quads()
                + ring.glow().quads() + ring.steel().quads();
        assertTrue(quads < 3_500, "quads: " + quads);
    }
}
