package za.co.neroland.neropower.multiblock;

import java.util.EnumMap;

/**
 * The substation: a solid box three wide, two high and two deep, of {@code substation_transformer} with the
 * {@code substation} in the middle of its lower front row. The box lies behind the substation, so the front
 * the player faces stays free. Twelve positions are read.
 *
 * <p>Counts: {@link Cell#SUBSTATION_TRANSFORMER} = transformers in the box (always {@value #TRANSFORMERS}).
 */
public final class SubstationShape {

    public static final int WIDTH = 3;
    public static final int HEIGHT = 2;
    public static final int DEPTH = 2;
    public static final int TRANSFORMERS = WIDTH * HEIGHT * DEPTH - 1;

    private SubstationShape() {
    }

    /** The box of a substation at {@code (x, y, z)} whose back points along {@code (backX, backZ)}. */
    public static Bounds bounds(int x, int y, int z, int backX, int backZ) {
        int sideX = backZ;
        int sideZ = backX;
        return Bounds.of(x - sideX, y, z - sideZ,
                x + sideX + backX * (DEPTH - 1), y + HEIGHT - 1, z + sideZ + backZ * (DEPTH - 1));
    }

    /** Evaluate the box. {@code (backX, backZ)} is a horizontal unit step away from the front. */
    public static ShapeResult evaluate(Probe probe, int x, int y, int z, int backX, int backZ) {
        if (Math.abs(backX) + Math.abs(backZ) != 1) {
            return ShapeResult.unformed(x, y, z);
        }
        Bounds bounds = bounds(x, y, z, backX, backZ);
        if (!probe.loaded(bounds)) {
            return ShapeResult.unformed(x, y, z);
        }
        int transformers = 0;
        for (int px = bounds.minX(); px <= bounds.maxX(); px++) {
            for (int py = bounds.minY(); py <= bounds.maxY(); py++) {
                for (int pz = bounds.minZ(); pz <= bounds.maxZ(); pz++) {
                    if (px == x && py == y && pz == z) {
                        continue;
                    }
                    if (probe.at(px, py, pz) != Cell.SUBSTATION_TRANSFORMER) {
                        return ShapeResult.unformed(x, y, z);
                    }
                    transformers++;
                }
            }
        }
        EnumMap<Cell, Integer> counts = new EnumMap<>(Cell.class);
        counts.put(Cell.SUBSTATION_TRANSFORMER, transformers);
        return ShapeResult.formed(WIDTH, bounds, x, y, z, counts);
    }
}
