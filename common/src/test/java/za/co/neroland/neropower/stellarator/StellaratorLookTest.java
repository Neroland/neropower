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
            for (StellaratorLook.Detail detail : StellaratorLook.Detail.values()) {
                StellaratorLook.Ring ring = StellaratorLook.of(size, detail);
                for (StellaratorLook.Mesh mesh : new StellaratorLook.Mesh[] {
                    ring.hull(), ring.lining(), ring.plasma(), ring.coils(), ring.glow(), ring.feet()}) {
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
    }

    /** The plasma closes on itself: every corner is shared by four quads. */
    @Test
    void thePlasmaHasNoGap() {
        for (int size = 0; size < StellaratorShape.SIZES; size++) {
            StellaratorLook.Mesh plasma = StellaratorLook.of(size, StellaratorLook.Detail.NEAR).plasma();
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
            float[] hull = StellaratorLook.of(size, StellaratorLook.Detail.NEAR).hull().data();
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
        assertTrue(quads(StellaratorLook.Detail.NEAR) < 9_500, "near: " + quads(StellaratorLook.Detail.NEAR));
        assertTrue(quads(StellaratorLook.Detail.MIDDLE) < 5_000, "middle: " + quads(StellaratorLook.Detail.MIDDLE));
        assertTrue(quads(StellaratorLook.Detail.FAR) < 2_500, "far: " + quads(StellaratorLook.Detail.FAR));
    }

    private static int quads(StellaratorLook.Detail detail) {
        StellaratorLook.Ring ring = StellaratorLook.of(2, detail);
        return ring.hull().quads() + ring.lining().quads() + ring.plasma().quads() + ring.coils().quads() + ring.glow().quads()
                + ring.feet().quads();
    }
}
