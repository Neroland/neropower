package za.co.neroland.neropower.map;

import za.co.neroland.nerolandcore.map.MapBounds;
import za.co.neroland.neropower.radiation.ContaminationMap;
import za.co.neroland.neropower.radiation.RadiationMath;

/**
 * The pure rules of the {@code neropower:contamination} map field: which chunks a query visits and in what
 * order. World data only: a chunk's value is its contamination level (pall, 0..{@value ContaminationMap#MAX_LEVEL}),
 * clean chunks included as 0, so a reading of clean ground shows as clean rather than as "no reading". The
 * order and the values never depend on who asks.
 */
final class ContaminationField {

    /** Widest square of chunks one query visits, about the bounds' centre (64 x 64 = the sink's cap). */
    static final int MAX_SIDE = 64;

    /** Visits one chunk; return {@code false} to stop. */
    @FunctionalInterface
    interface ChunkVisitor {
        boolean visit(int chunkX, int chunkZ);
    }

    private ContaminationField() {
    }

    /**
     * Visit the chunks of {@code bounds} in rings outwards from the bounds' centre chunk (each ring west to east,
     * north row then south row, then the west and east columns), clipped to the bounds and to a
     * {@value #MAX_SIDE}-chunk square about that centre, until {@code visitor} says stop. The order depends on the
     * bounds only, so a truncated answer is the same for every viewer.
     */
    static void forEachChunk(MapBounds bounds, ChunkVisitor visitor) {
        int ccx = bounds.centreX() >> 4;
        int ccz = bounds.centreZ() >> 4;
        int minCx = Math.max(bounds.minX() >> 4, ccx - MAX_SIDE / 2);
        int maxCx = Math.min(bounds.maxX() >> 4, minCx + MAX_SIDE - 1);
        int minCz = Math.max(bounds.minZ() >> 4, ccz - MAX_SIDE / 2);
        int maxCz = Math.min(bounds.maxZ() >> 4, minCz + MAX_SIDE - 1);
        int maxR = Math.max(Math.max(ccx - minCx, maxCx - ccx), Math.max(ccz - minCz, maxCz - ccz));
        if (!visitIn(ccx, ccz, minCx, minCz, maxCx, maxCz, visitor)) {
            return;
        }
        for (int r = 1; r <= maxR; r++) {
            for (int dx = -r; dx <= r; dx++) {
                if (!visitIn(ccx + dx, ccz - r, minCx, minCz, maxCx, maxCz, visitor)
                        || !visitIn(ccx + dx, ccz + r, minCx, minCz, maxCx, maxCz, visitor)) {
                    return;
                }
            }
            for (int dz = -r + 1; dz <= r - 1; dz++) {
                if (!visitIn(ccx - r, ccz + dz, minCx, minCz, maxCx, maxCz, visitor)
                        || !visitIn(ccx + r, ccz + dz, minCx, minCz, maxCx, maxCz, visitor)) {
                    return;
                }
            }
        }
    }

    private static boolean visitIn(int cx, int cz, int minCx, int minCz, int maxCx, int maxCz,
            ChunkVisitor visitor) {
        if (cx < minCx || cx > maxCx || cz < minCz || cz > maxCz) {
            return true; // outside: skipped, keep going
        }
        return visitor.visit(cx, cz);
    }

    /** A chunk's field value: its contamination level, 0 when clean. */
    static float value(ContaminationMap map, int chunkX, int chunkZ) {
        return map.level(RadiationMath.chunkKey(chunkX, chunkZ));
    }
}
