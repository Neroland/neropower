package za.co.neroland.neropower.multiblock;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The stellarator: a ring of plasma vessel, one block wide, with two coils winding round it. The
 * {@code stellarator_core} is a part of the ring and looks outward; the centre lies behind it. Each
 * coil goes once round the vessel in every quarter of the ring, and the second runs opposite the first.
 *
 * <p>The plan of a size is fixed, so the check, the outlines of missing blocks, the gallery and the wiki
 * all use the same list. A plan has at most 192 cells. What stands inside the ring is not checked.
 *
 * <p>Cells are in the ring's own space: {@code out} is the way the core looks, {@code side} the way that
 * is clockwise of it seen from above. {@code (0, 0, 0)} is the core.
 */
public final class StellaratorShape {

    /** The ring radii of the three sizes (vessel to centre). */
    private static final int[] RADII = {4, 6, 8};
    /** How many sizes there are. */
    public static final int SIZES = RADII.length;

    /** Out and up of the eight places round the vessel: top, then over the outside. */
    private static final int[] ROUND_OUT = {0, 1, 1, 1, 0, -1, -1, -1};
    private static final int[] ROUND_UP = {1, 1, 0, -1, -1, -1, 0, 1};

    private static final Map<Integer, Plan> PLANS = new ConcurrentHashMap<>();

    private StellaratorShape() {
    }

    /** One planned block, relative to the core. */
    public record Part(Cell cell, int out, int up, int side) {

        /** World x offset from the core for a core that looks along {@code (ox, oz)}. */
        public int dx(int ox, int oz) {
            return this.out * ox - this.side * oz;
        }

        /** World z offset from the core for a core that looks along {@code (ox, oz)}. */
        public int dz(int ox, int oz) {
            return this.out * oz + this.side * ox;
        }
    }

    /**
     * Everything one size is made of.
     *
     * @param radius from the vessel to the centre
     * @param parts  every block but the core: the vessel in order round the ring, then the coils
     * @param path   the vessel in order, the core first
     * @param coils  the two coils, each in order round the ring
     */
    public record Plan(int radius, List<Part> parts, List<Part> path, List<List<Part>> coils) {

        /** Outer width in blocks. */
        public int width() {
            return 2 * this.radius + 3;
        }

        public int vessels() {
            return this.path.size() - 1;
        }

        public int coilBlocks() {
            return this.parts.size() - vessels();
        }
    }

    /** The plan of a size from 0 to 2; anything else is cut to that. */
    public static Plan plan(int size) {
        return PLANS.computeIfAbsent(Math.max(0, Math.min(SIZES - 1, size)), StellaratorShape::build);
    }

    /** The room the ring takes. */
    public static Bounds bounds(int x, int y, int z, int ox, int oz, int size) {
        int radius = plan(size).radius();
        int cx = x - ox * radius;
        int cz = z - oz * radius;
        int reach = radius + 1;
        return new Bounds(cx - reach, y - 1, cz - reach, cx + reach, y + 1, cz + reach);
    }

    /** Check the ring of {@code size} whose core sits at {@code (x, y, z)} and looks along {@code (ox, oz)}. */
    public static ShapeResult evaluate(Probe probe, int x, int y, int z, int ox, int oz, int size) {
        Plan plan = plan(size);
        int cx = x - ox * plan.radius();
        int cz = z - oz * plan.radius();
        Bounds bounds = bounds(x, y, z, ox, oz, size);
        if (!probe.loaded(bounds)) {
            return ShapeResult.unformed(x, y, z);
        }
        EnumMap<Cell, Integer> counts = new EnumMap<>(Cell.class);
        for (Part part : plan.parts()) {
            if (probe.at(x + part.dx(ox, oz), y + part.up(), z + part.dz(ox, oz)) != part.cell()) {
                return ShapeResult.unformed(x, y, z);
            }
            counts.merge(part.cell(), 1, Integer::sum);
        }
        return ShapeResult.formed(plan.width(), bounds, cx, y, cz, counts);
    }

    /** How many blocks of {@code cell} the ring still needs. */
    public static int missing(Probe probe, int x, int y, int z, int ox, int oz, int size, Cell cell) {
        int n = 0;
        for (Part part : plan(size).parts()) {
            if (part.cell() == cell
                    && probe.at(x + part.dx(ox, oz), y + part.up(), z + part.dz(ox, oz)) != cell) {
                n++;
            }
        }
        return n;
    }

    private static Plan build(int size) {
        int r = RADII[size];
        List<int[]> ring = ring(r);
        Set<Long> taken = new HashSet<>();
        List<Part> path = new ArrayList<>();
        for (int[] at : ring) {
            path.add(new Part(path.isEmpty() ? Cell.STELLARATOR_CORE : Cell.STELLARATOR_VESSEL, at[0] - r, 0, at[1]));
            taken.add(key(at[0] - r, 0, at[1]));
        }
        List<Part> parts = new ArrayList<>(path.subList(1, path.size()));
        List<List<Part>> coils = new ArrayList<>();
        for (int coil = 0; coil < 2; coil++) {
            List<Part> line = new ArrayList<>();
            for (int i = 1; i < ring.size(); i++) {
                int u = ring.get(i)[0];
                int v = ring.get(i)[1];
                int round = (i * 4 / r + coil * 4) % 8;
                boolean alongU = Math.abs(u) >= Math.abs(v);
                int out = ROUND_OUT[round];
                int pu = u + (alongU ? out * Integer.signum(u) : 0);
                int pv = v + (alongU ? 0 : out * Integer.signum(v));
                if (taken.add(key(pu - r, ROUND_UP[round], pv))) {
                    line.add(new Part(Cell.STELLARATOR_COIL, pu - r, ROUND_UP[round], pv));
                }
            }
            coils.add(List.copyOf(line));
            parts.addAll(line);
        }
        return new Plan(r, List.copyOf(parts), List.copyOf(path), List.copyOf(coils));
    }

    /** A circle of blocks that touch face to face, from {@code (r, 0)} round, the same in every quarter. */
    private static List<int[]> ring(int r) {
        List<int[]> cells = new ArrayList<>();
        int u = r;
        int v = 0;
        while (u > 0) {
            cells.add(new int[] {u, v});
            int inward = Math.abs((u - 1) * (u - 1) + v * v - r * r);
            int onward = Math.abs(u * u + (v + 1) * (v + 1) - r * r);
            if (onward <= inward) {
                v++;
            } else {
                u--;
            }
        }
        int quarter = cells.size();
        for (int i = quarter; i < quarter * 4; i++) {
            int[] before = cells.get(i - quarter);
            cells.add(new int[] {-before[1], before[0]});
        }
        return cells;
    }

    private static long key(int out, int up, int side) {
        return (out + 64L) * 1_000_000L + (up + 64L) * 1_000L + side + 64L;
    }
}
