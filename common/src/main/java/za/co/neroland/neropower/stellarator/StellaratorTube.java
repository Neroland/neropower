package za.co.neroland.neropower.stellarator;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import za.co.neroland.neropower.multiblock.StellaratorShape;
import za.co.neroland.neropower.multiblock.StellaratorShape.Part;

/**
 * The smooth lines of a ring, worked out once for each size: the twisted plasma along the vessels and the two bands that
 * wind round it over the coil blocks. Pure numbers in the ring's own space (out, up, side), with the middle of the core
 * block as zero.
 *
 * @param rings points along the line; the last joins the first
 * @param sides points round the line
 * @param xyz   the surface, {@code rings * sides} points
 * @param axis  the line itself, {@code rings} points
 */
public record StellaratorTube(int rings, int sides, float[] xyz, float[] axis) {

    /** The three lines of one ring. */
    public record Set(StellaratorTube plasma, StellaratorTube plasmaFar, List<StellaratorTube> bands,
            List<StellaratorTube> bandsFar) {
    }

    private static final Map<Integer, Set> SETS = new ConcurrentHashMap<>();

    private static final float PLASMA_WIDE = 0.33F;
    private static final float PLASMA_NARROW = 0.15F;
    /** Half turns the flattened plasma makes on its way round. */
    private static final int PLASMA_TWISTS = 5;
    private static final float BAND_WIDE = 0.27F;
    private static final float BAND_NARROW = 0.27F;

    public static Set of(int size) {
        return SETS.computeIfAbsent(Math.max(0, Math.min(StellaratorShape.SIZES - 1, size)), key -> {
            StellaratorShape.Plan plan = StellaratorShape.plan(key);
            return new Set(
                    build(plan.path(), 2, 3, 8, PLASMA_WIDE, PLASMA_NARROW, PLASMA_TWISTS),
                    build(plan.path(), 2, 1, 4, PLASMA_WIDE, PLASMA_NARROW, PLASMA_TWISTS),
                    plan.coils().stream().map(coil -> build(coil, 1, 3, 6, BAND_WIDE, BAND_NARROW, 0)).toList(),
                    plan.coils().stream().map(coil -> build(coil, 1, 1, 4, BAND_WIDE, BAND_NARROW, 0)).toList());
        });
    }

    /**
     * A tube along a closed row of blocks.
     *
     * @param rounds how often the row is smoothed first
     * @param steps  points for each block
     * @param twists half turns of the cross-section over the whole way round
     */
    static StellaratorTube build(List<Part> row, int rounds, int steps, int sides, float wide, float narrow, int twists) {
        int n = row.size();
        float[] p = new float[n * 3];
        for (int i = 0; i < n; i++) {
            p[i * 3] = row.get(i).out();
            p[i * 3 + 1] = row.get(i).up();
            p[i * 3 + 2] = row.get(i).side();
        }
        for (int round = 0; round < rounds; round++) {
            float[] q = new float[p.length];
            for (int i = 0; i < n; i++) {
                for (int a = 0; a < 3; a++) {
                    q[i * 3 + a] = (p[((i + n - 1) % n) * 3 + a] + 2.0F * p[i * 3 + a] + p[((i + 1) % n) * 3 + a]) / 4.0F;
                }
            }
            p = q;
        }
        int rings = n * steps;
        float[] axis = new float[rings * 3];
        for (int i = 0; i < rings; i++) {
            int k = i / steps;
            float t = (i % steps) / (float) steps;
            for (int a = 0; a < 3; a++) {
                axis[i * 3 + a] = spline(p[((k + n - 1) % n) * 3 + a], p[k * 3 + a], p[((k + 1) % n) * 3 + a],
                        p[((k + 2) % n) * 3 + a], t);
            }
        }
        return new StellaratorTube(rings, sides, surface(axis, rings, sides, wide, narrow, twists), axis);
    }

    private static float spline(float a, float b, float c, float d, float t) {
        return 0.5F * (2.0F * b + (c - a) * t + (2.0F * a - 5.0F * b + 4.0F * c - d) * t * t
                + (3.0F * b - a - 3.0F * c + d) * t * t * t);
    }

    private static float[] surface(float[] axis, int rings, int sides, float wide, float narrow, int twists) {
        float[][] along = new float[rings][];
        float[][] normal = new float[rings][];
        for (int i = 0; i < rings; i++) {
            int next = (i + 1) % rings;
            int last = (i + rings - 1) % rings;
            along[i] = unit(axis[next * 3] - axis[last * 3], axis[next * 3 + 1] - axis[last * 3 + 1],
                    axis[next * 3 + 2] - axis[last * 3 + 2]);
        }
        normal[0] = across(new float[] {0.0F, 1.0F, 0.0F}, along[0]);
        for (int i = 1; i < rings; i++) {
            normal[i] = across(normal[i - 1], along[i]);
        }
        // Carried once round, the frame comes back turned by some angle; that is spread over the whole way.
        float[] home = across(normal[rings - 1], along[0]);
        float[] b0 = cross(along[0], normal[0]);
        double off = Math.atan2(dot(home, b0), dot(home, normal[0]));
        float[] out = new float[rings * sides * 3];
        for (int i = 0; i < rings; i++) {
            float[] n = normal[i];
            float[] b = cross(along[i], n);
            double turn = (twists * Math.PI - off) * i / rings;
            double ct = Math.cos(turn);
            double st = Math.sin(turn);
            for (int j = 0; j < sides; j++) {
                double angle = Math.PI * 2.0D * j / sides;
                double u = Math.cos(angle) * wide;
                double v = Math.sin(angle) * narrow;
                double x = u * ct - v * st;
                double y = u * st + v * ct;
                for (int a = 0; a < 3; a++) {
                    out[(i * sides + j) * 3 + a] = (float) (axis[i * 3 + a] + n[a] * x + b[a] * y);
                }
            }
        }
        return out;
    }

    /** {@code v} without its share along {@code t}, one long. */
    private static float[] across(float[] v, float[] t) {
        float d = dot(v, t);
        return unit(v[0] - t[0] * d, v[1] - t[1] * d, v[2] - t[2] * d);
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] unit(float x, float y, float z) {
        float length = (float) Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-5F ? new float[] {1.0F, 0.0F, 0.0F} : new float[] {x / length, y / length, z / length};
    }
}
