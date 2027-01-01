package za.co.neroland.neropower.stellarator;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import za.co.neroland.neropower.multiblock.StellaratorShape;

/**
 * What a whole ring looks like, worked out once for each size: a twisted hull with windows, the plasma inside it, the
 * evenly spaced coils that wind round it, the light on each coil, and the feet and the rail it stands on. Pure numbers in
 * the ring's own space (out, up, side), with the middle of the core block as zero.
 *
 * <p>Everything follows one circle a little inside the vessel blocks, so that the front of the core stands free. The flat
 * cross-section makes five half turns on the way round and stands upright at the core; the coils follow it. The core sits
 * in the gap between two coils.
 */
public final class StellaratorLook {

    /** Numbers a corner holds: place, direction of the surface, place on the picture, place round the ring (0 to 1). */
    public static final int CORNER = 9;
    /** Numbers a quad holds: four corners and the direction it faces. */
    public static final int QUAD = 4 * CORNER + 3;

    /** How far up the ring's floor is from the middle of the core. */
    public static final float FLOOR = -1.5F;

    /** Flat surfaces, {@link #QUAD} numbers each. */
    public record Mesh(float[] data) {

        public int quads() {
            return this.data.length / QUAD;
        }
    }

    /**
     * One ring at one level of detail.
     *
     * @param hull   the vessel from outside
     * @param lining the vessel from inside; empty far away
     * @param plasma the plasma inside
     * @param coils  the cases of the coils
     * @param glow   the line of light round each coil
     * @param feet   the feet of the coils and the rail on the floor
     */
    public record Ring(Mesh hull, Mesh lining, Mesh plasma, Mesh coils, Mesh glow, Mesh feet) {
    }

    /** How finely a ring is drawn. */
    public enum Detail {
        NEAR(3, 12, 20, true), MIDDLE(2, 8, 12, true), FAR(1, 6, 8, false);

        private final int steps;
        private final int sides;
        private final int turns;
        private final boolean inside;

        Detail(int steps, int sides, int turns, boolean inside) {
            this.steps = steps;
            this.sides = sides;
            this.turns = turns;
            this.inside = inside;
        }
    }

    private static final int[] COILS = {20, 30, 40};
    /** How far the middle of the hull is inside the ring of vessel blocks. */
    private static final double INSET = 0.35D;
    /** How far the hull swings in and out, up and down, five times round. */
    private static final double SWING = 0.1D;
    private static final int TWISTS = 5;

    private static final double HULL_WIDE = 0.76D;
    private static final double HULL_NARROW = 0.56D;
    private static final double PLASMA_WIDE = 0.69D;
    private static final double PLASMA_NARROW = 0.48D;
    private static final double COIL_WIDE = 1.17D;
    private static final double COIL_NARROW = 0.93D;
    /** Half the height and half the width of a coil's case. */
    private static final double CASE_DEEP = 0.11D;
    private static final double CASE_BROAD = 0.15D;
    /** How far a coil leans along the ring and back, twice on its way round. */
    private static final double COIL_SWAY = 0.15D;

    private static final Map<Integer, Ring> RINGS = new ConcurrentHashMap<>();

    private final double radius;
    private final double line;
    private final int coils;
    private final Detail detail;

    private StellaratorLook(int size, Detail detail) {
        this.radius = StellaratorShape.plan(size).radius();
        this.line = this.radius - INSET;
        this.coils = COILS[size];
        this.detail = detail;
    }

    /** The ring of a size from 0 to 2; anything else is cut to that. */
    public static Ring of(int size, Detail detail) {
        int known = Math.max(0, Math.min(StellaratorShape.SIZES - 1, size));
        return RINGS.computeIfAbsent(known * Detail.values().length + detail.ordinal(),
                key -> new StellaratorLook(known, detail).build());
    }

    /** How many coils are drawn on a ring of this size. */
    public static int coils(int size) {
        return COILS[size];
    }

    private Ring build() {
        Builder coilCases = new Builder();
        Builder glow = new Builder();
        Builder feet = new Builder();
        for (int i = 0; i < this.coils; i++) {
            double phi = Math.PI * 2.0D * (i + 0.5D) / this.coils;
            coil(coilCases, glow, phi);
            foot(feet, phi);
        }
        rail(feet);
        return new Ring(tube(HULL_WIDE, HULL_NARROW, this.detail.sides, false),
                this.detail.inside ? tube(HULL_WIDE, HULL_NARROW, this.detail.sides, true) : new Mesh(new float[0]),
                tube(PLASMA_WIDE, PLASMA_NARROW, Math.min(10, this.detail.sides), false),
                coilCases.mesh(), glow.mesh(), feet.mesh());
    }

    /** A closed tube along the ring. The picture repeats from coil to coil and goes once round the tube. */
    private Mesh tube(double wide, double narrow, int sides, boolean inside) {
        Builder out = new Builder();
        int rings = this.coils * this.detail.steps;
        for (int i = 0; i < rings; i++) {
            // Started half a step between two coils, so that a seam of the picture lies under each coil.
            double a = Math.PI * 2.0D * (i / (double) this.detail.steps + 0.5D) / this.coils;
            double b = Math.PI * 2.0D * ((i + 1) / (double) this.detail.steps + 0.5D) / this.coils;
            double u0 = (i % this.detail.steps) / (double) this.detail.steps;
            double u1 = u0 + 1.0D / this.detail.steps;
            for (int j = 0; j < sides; j++) {
                double t0 = Math.PI * 2.0D * j / sides;
                double t1 = Math.PI * 2.0D * (j + 1) / sides;
                double v0 = j / (double) sides;
                double v1 = (j + 1) / (double) sides;
                double[][] at = {section(a, t0, wide, narrow, 0.0D), section(a, t1, wide, narrow, 0.0D),
                    section(b, t1, wide, narrow, 0.0D), section(b, t0, wide, narrow, 0.0D)};
                double[][] n = {normal(a, t0, wide, narrow), normal(a, t1, wide, narrow),
                    normal(b, t1, wide, narrow), normal(b, t0, wide, narrow)};
                double[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
                out.quad(at, inside ? new double[][] {flip(n[0]), flip(n[1]), flip(n[2]), flip(n[3])} : n, uv, a, b);
            }
        }
        return out.mesh();
    }

    /** One coil: a closed case of four sides round the hull, and a line of light on its back. */
    private void coil(Builder cases, Builder glow, double phi) {
        int turns = this.detail.turns;
        double[][][] corner = new double[turns + 1][][];
        double[][] outward = new double[turns + 1][];
        double[][] light = new double[turns + 1][];
        double[][] dark = new double[turns + 1][];
        double[] along = tangent(phi);
        for (int i = 0; i <= turns; i++) {
            double t = Math.PI * 2.0D * i / turns;
            double sway = COIL_SWAY * Math.sin(2.0D * t);
            double[] mid = section(phi, t, COIL_WIDE, COIL_NARROW, sway);
            double[] n = normal(phi, t, COIL_WIDE, COIL_NARROW);
            outward[i] = n;
            corner[i] = new double[][] {
                add(mid, n, CASE_DEEP, along, -CASE_BROAD), add(mid, n, CASE_DEEP, along, CASE_BROAD),
                add(mid, n, -CASE_DEEP, along, CASE_BROAD), add(mid, n, -CASE_DEEP, along, -CASE_BROAD)};
            light[i] = add(mid, n, CASE_DEEP + 0.012D, along, -0.055D);
            dark[i] = add(mid, n, CASE_DEEP + 0.012D, along, 0.055D);
        }
        double[] back = flip(along);
        for (int i = 0; i < turns; i++) {
            double u0 = i * 8.0D / turns;
            double u1 = (i + 1) * 8.0D / turns;
            double[][][] n = {{outward[i], outward[i + 1]}, {along, along}, {flip(outward[i]), flip(outward[i + 1])},
                {back, back}};
            for (int side = 0; side < 4; side++) {
                int next = (side + 1) % 4;
                cases.quad(new double[][] {corner[i][side], corner[i][next], corner[i + 1][next], corner[i + 1][side]},
                        new double[][] {n[side][0], n[side][0], n[side][1], n[side][1]},
                        new double[][] {{u0, 0.0D}, {u0, 1.0D}, {u1, 1.0D}, {u1, 0.0D}}, phi, phi);
            }
            glow.quad(new double[][] {light[i], dark[i], dark[i + 1], light[i + 1]},
                    new double[][] {outward[i], outward[i], outward[i + 1], outward[i + 1]},
                    new double[][] {{u0, 0.0D}, {u0, 1.0D}, {u1, 1.0D}, {u1, 0.0D}}, phi, phi);
        }
    }

    /** A foot from the lowest point of a coil down to the rail. */
    private void foot(Builder out, double phi) {
        double[] low = null;
        for (int i = 0; i < 48; i++) {
            double t = Math.PI * 2.0D * i / 48;
            double[] at = section(phi, t, COIL_WIDE, COIL_NARROW, COIL_SWAY * Math.sin(2.0D * t));
            if (low == null || at[1] < low[1]) {
                low = at;
            }
        }
        double[] outward = {Math.cos(phi), 0.0D, Math.sin(phi)};
        double[] along = tangent(phi);
        double[] mid = {low[0], FLOOR, low[2]};
        double height = low[1] - FLOOR;
        double[][] corner = {add(mid, outward, 0.2D, along, -0.11D), add(mid, outward, 0.2D, along, 0.11D),
            add(mid, outward, -0.2D, along, 0.11D), add(mid, outward, -0.2D, along, -0.11D)};
        double[][] n = {outward, along, flip(outward), flip(along)};
        for (int side = 0; side < 4; side++) {
            double[] a = corner[side];
            double[] b = corner[(side + 1) % 4];
            out.quad(new double[][] {a, b, {b[0], FLOOR + height, b[2]}, {a[0], FLOOR + height, a[2]}},
                    new double[][] {n[side], n[side], n[side], n[side]},
                    new double[][] {{0.0D, 0.0D}, {0.5D, 0.0D}, {0.5D, 1.0D}, {0.0D, 1.0D}}, phi, phi);
        }
    }

    /** A low rail on the floor that joins the feet. */
    private void rail(Builder out) {
        double in = this.line - 0.3D;
        double over = this.line + 0.3D;
        double top = FLOOR + 0.09D;
        double[] up = {0.0D, 1.0D, 0.0D};
        for (int i = 0; i < this.coils; i++) {
            double a = Math.PI * 2.0D * i / this.coils;
            double b = Math.PI * 2.0D * (i + 1) / this.coils;
            double[] na = {Math.cos(a), 0.0D, Math.sin(a)};
            double[] nb = {Math.cos(b), 0.0D, Math.sin(b)};
            double[][] uv = {{0.0D, 0.0D}, {0.0D, 1.0D}, {2.0D, 1.0D}, {2.0D, 0.0D}};
            out.quad(new double[][] {flat(a, in, top), flat(a, over, top), flat(b, over, top), flat(b, in, top)},
                    new double[][] {up, up, up, up}, uv, a, b);
            out.quad(new double[][] {flat(a, over, FLOOR), flat(a, over, top), flat(b, over, top), flat(b, over, FLOOR)},
                    new double[][] {na, na, nb, nb}, uv, a, b);
            out.quad(new double[][] {flat(a, in, FLOOR), flat(a, in, top), flat(b, in, top), flat(b, in, FLOOR)},
                    new double[][] {flip(na), flip(na), flip(nb), flip(nb)}, uv, a, b);
        }
    }

    private double[] flat(double phi, double away, double up) {
        return new double[] {-this.radius + away * Math.cos(phi), up, away * Math.sin(phi)};
    }

    /** The direction along the ring. */
    private static double[] tangent(double phi) {
        return new double[] {-Math.sin(phi), 0.0D, Math.cos(phi)};
    }

    /** How far the cross-section has turned: upright at the core. */
    private static double lean(double phi) {
        return Math.PI / 2.0D + phi * TWISTS / 2.0D;
    }

    /** A point of the cross-section at {@code phi}, moved {@code ahead} blocks along the ring. */
    private double[] section(double phi, double t, double wide, double narrow, double ahead) {
        double lean = lean(phi);
        double a = Math.cos(t) * wide;
        double b = Math.sin(t) * narrow;
        double away = this.line - SWING * Math.cos(TWISTS * phi) + a * Math.cos(lean) - b * Math.sin(lean);
        double up = -SWING * 0.6D * Math.sin(TWISTS * phi) + a * Math.sin(lean) + b * Math.cos(lean);
        double[] at = flat(phi, away, up);
        double[] along = tangent(phi);
        return new double[] {at[0] + along[0] * ahead, at[1], at[2] + along[2] * ahead};
    }

    private static double[] normal(double phi, double t, double wide, double narrow) {
        double lean = lean(phi);
        double a = Math.cos(t) * narrow;
        double b = Math.sin(t) * wide;
        double length = Math.hypot(a, b);
        double away = (a * Math.cos(lean) - b * Math.sin(lean)) / length;
        return new double[] {away * Math.cos(phi), (a * Math.sin(lean) + b * Math.cos(lean)) / length,
            away * Math.sin(phi)};
    }

    private static double[] add(double[] at, double[] a, double howFar, double[] b, double andFar) {
        return new double[] {at[0] + a[0] * howFar + b[0] * andFar, at[1] + a[1] * howFar + b[1] * andFar,
            at[2] + a[2] * howFar + b[2] * andFar};
    }

    private static double[] flip(double[] v) {
        return new double[] {-v[0], -v[1], -v[2]};
    }

    /** Collects quads and turns each one so that its corners run the right way round for the side it shows. */
    private static final class Builder {
        private float[] data = new float[QUAD * 64];
        private int used;

        void quad(double[][] at, double[][] n, double[][] uv, double phi0, double phi1) {
            double[] p = minus(at[2], at[0]);
            double[] q = minus(at[3], at[1]);
            double[] face = {p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]};
            double length = Math.sqrt(face[0] * face[0] + face[1] * face[1] + face[2] * face[2]);
            double side = 0.0D;
            for (int i = 0; i < 4; i++) {
                side += face[0] * n[i][0] + face[1] * n[i][1] + face[2] * n[i][2];
            }
            boolean turn = side < 0.0D;
            if (this.used + QUAD > this.data.length) {
                this.data = Arrays.copyOf(this.data, this.data.length * 2);
            }
            for (int i = 0; i < 4; i++) {
                int from = turn ? 3 - i : i;
                for (int a = 0; a < 3; a++) {
                    this.data[this.used + a] = (float) at[from][a];
                    this.data[this.used + 3 + a] = (float) n[from][a];
                }
                this.data[this.used + 6] = (float) uv[from][0];
                this.data[this.used + 7] = (float) uv[from][1];
                this.data[this.used + 8] = (float) ((from < 2 ? phi0 : phi1) / (Math.PI * 2.0D));
                this.used += CORNER;
            }
            for (int a = 0; a < 3; a++) {
                this.data[this.used++] = (float) (face[a] / (turn ? -length : length));
            }
        }

        private static double[] minus(double[] a, double[] b) {
            return new double[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
        }

        Mesh mesh() {
            return new Mesh(Arrays.copyOf(this.data, this.used));
        }
    }
}
