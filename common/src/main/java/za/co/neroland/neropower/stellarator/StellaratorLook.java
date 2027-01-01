package za.co.neroland.neropower.stellarator;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import za.co.neroland.neropower.multiblock.StellaratorShape;

/**
 * What a whole ring looks like, worked out once for each size. Everything is blocky: eight straight sides, each a row of
 * square hull boxes with windows, a square beam of plasma inside them, a square coil frame at every joint with a heavy
 * block in each corner and a strip of light on its back, and the feet and the rail it stands on. Pure numbers in the
 * ring's own space (out, up, side), with the middle of the core block as zero.
 *
 * <p>Everything follows a line a little inside the vessel blocks, so that the front of the core stands free. The boxes
 * step up and down and in and out five times on the way round, which is the twist of the ring. The core sits in the
 * middle of a side, in the gap between two coils.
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
     * One ring.
     *
     * @param hull   the boxes of the vessel from outside
     * @param lining the same from inside
     * @param plasma the plasma inside
     * @param coils  the bars of the coil frames
     * @param glow   the strip of light round each coil
     * @param steel  the corners of the coils, the collars between the boxes, the feet and the rail
     */
    public record Ring(Mesh hull, Mesh lining, Mesh plasma, Mesh coils, Mesh glow, Mesh steel) {
    }

    private static final int SIDES = 8;
    /** Hull boxes on each side; odd, so that the core looks at the middle of one. */
    private static final int BOXES = 3;
    /** Windows along one box. */
    private static final int[] WINDOWS = {1, 2, 2};
    private static final int TWISTS = 5;
    private static final double PIXEL = 1.0D / 16.0D;
    /** How far the line of the ring is inside the vessel blocks. */
    private static final double INSET = 0.35D;

    // Half sizes, out and up.
    private static final double HULL_OUT = 0.6D;
    private static final double HULL_UP = 0.63D;
    private static final double WALL = 0.06D;
    private static final double PLASMA = 0.49D;
    private static final double COLLAR = 0.07D;
    private static final double FRAME_OUT = 0.9D;
    private static final double FRAME_UP = 0.93D;
    private static final double BAR = 0.1D;
    private static final double BAR_LONG = 0.12D;
    private static final double BLOCK = 0.16D;
    private static final double BLOCK_LONG = 0.17D;
    private static final double STRIP = 0.045D;

    private static final Map<Integer, Ring> RINGS = new ConcurrentHashMap<>();

    private final double line;
    private final double radius;
    private final int windows;
    private final Builder hull = new Builder();
    private final Builder lining = new Builder();
    private final Builder plasma = new Builder();
    private final Builder coils = new Builder();
    private final Builder glow = new Builder();
    private final Builder steel = new Builder();

    private StellaratorLook(int size) {
        this.radius = StellaratorShape.plan(size).radius();
        this.line = this.radius - INSET;
        this.windows = WINDOWS[size];
    }

    /** The ring of a size from 0 to 2; anything else is cut to that. */
    public static Ring of(int size) {
        return RINGS.computeIfAbsent(Math.max(0, Math.min(StellaratorShape.SIZES - 1, size)),
                known -> new StellaratorLook(known).build());
    }

    private Ring build() {
        int all = BOXES * SIDES;
        for (int i = 0; i < all; i++) {
            box(i);
            coil(i);
        }
        for (int side = 0; side < SIDES; side++) {
            rail(side);
        }
        return new Ring(this.hull.mesh(), this.lining.mesh(), this.plasma.mesh(), this.coils.mesh(), this.glow.mesh(),
                this.steel.mesh());
    }

    // ------------------------------------------------------------ the boxes

    /** How far a box is moved out or up, in whole pixels; box 0 is the one behind the core. */
    private double step(int box, boolean up) {
        double turn = Math.PI * 2.0D * TWISTS * box / (BOXES * SIDES);
        return PIXEL * Math.round(up ? 3.0D * Math.sin(turn) : -1.5D * Math.cos(turn));
    }

    /** One hull box from joint to joint, and the piece of plasma in it. */
    private void box(int i) {
        double out = step(i, false);
        double up = step(i, true);
        prism(this.hull, i, new double[] {out, up, out, up}, HULL_OUT, HULL_UP, false, this.windows, 0.25D);
        prism(this.lining, i, new double[] {out, up, out, up}, HULL_OUT - WALL, HULL_UP - WALL, true, this.windows, 0.25D);
        // The plasma bends at the joints instead of stepping, so it has no gap.
        prism(this.plasma, i, new double[] {(out + step(i - 1, false)) / 2.0D, (up + step(i - 1, true)) / 2.0D,
            (out + step(i + 1, false)) / 2.0D, (up + step(i + 1, true)) / 2.0D}, PLASMA, PLASMA, false, this.windows / 2.0D, 0.5D);
    }

    /** Four walls from one joint to the next. {@code at} is how far the middle is moved out and up at both ends. */
    private void prism(Builder to, int i, double[] at, double halfOut, double halfUp, boolean inside, double wide,
            double high) {
        double[][] corner = {{-1, 1}, {1, 1}, {1, -1}, {-1, -1}};
        double[] dir = outward(sideOf(i) * Math.PI * 2.0D / SIDES);
        double[][] faces = {{0, 1, 0}, dir, {0, -1, 0}, flip(dir)};
        double u = i * wide % 1.0D;
        for (int s = 0; s < 4; s++) {
            double[] a = corner[s];
            double[] b = corner[(s + 1) % 4];
            double[] n = inside ? flip(faces[s]) : faces[s];
            double v = s * high % 1.0D;
            to.quad(new double[][] {
                joint(i, 0, at[0] + a[0] * halfOut, at[1] + a[1] * halfUp),
                joint(i, 0, at[0] + b[0] * halfOut, at[1] + b[1] * halfUp),
                joint(i, 1, at[2] + b[0] * halfOut, at[3] + b[1] * halfUp),
                joint(i, 1, at[2] + a[0] * halfOut, at[3] + a[1] * halfUp)}, n,
                    new double[][] {{u - wide * slant(i, 0, at[0] + a[0] * halfOut), v},
                        {u - wide * slant(i, 0, at[0] + b[0] * halfOut), v + high},
                        {u + wide + wide * slant(i, 1, at[2] + b[0] * halfOut), v + high},
                        {u + wide + wide * slant(i, 1, at[2] + a[0] * halfOut), v}});
        }
    }

    /** The side a box belongs to. */
    private int sideOf(int i) {
        return Math.floorDiv(i + BOXES / 2, BOXES);
    }

    /** How much longer a box is than usual at one end, as a share of its length: only where two sides meet. */
    private double slant(int i, int end, double out) {
        int at = i + BOXES / 2 - sideOf(i) * BOXES + end;
        return at == 0 || at == BOXES ? out * BOXES / (2.0D * this.line) : 0.0D;
    }

    /** A point of the cross-section at the joint before ({@code end} 0) or after ({@code end} 1) a box. */
    private double[] joint(int i, int end, double out, double up) {
        int side = sideOf(i);
        int at = i + BOXES / 2 - side * BOXES + end;
        double angle = side * Math.PI * 2.0D / SIDES;
        // At the two ends of a side the joint is cut slanting, so that it meets the next side.
        double reach = at == 0 || at == BOXES ? this.line + out : this.line;
        double along = reach * Math.tan(Math.PI / SIDES) * (2.0D * at / BOXES - 1.0D);
        return place(angle, this.line + out, up, along);
    }

    // ------------------------------------------------------------ the coils

    /** The frame round the joint after box {@code i}, its collar and its foot. */
    private void coil(int i) {
        int side = sideOf(i);
        int at = i + BOXES / 2 - side * BOXES + 1;
        double half = this.line * Math.tan(Math.PI / SIDES);
        boolean corner = at == BOXES;
        double angle = (side + (corner ? 0.5D : 0.0D)) * Math.PI * 2.0D / SIDES;
        double far = corner ? this.line / Math.cos(Math.PI / SIDES) : this.line;
        double along = corner ? 0.0D : half * (2.0D * at / BOXES - 1.0D);
        double out = far + (step(i, false) + step(i + 1, false)) / 2.0D;
        double up = (step(i, true) + step(i + 1, true)) / 2.0D;
        Local local = new Local(angle, along);

        double stretch = corner ? 1.0D / Math.cos(Math.PI / SIDES) : 1.0D;
        double collarOut = HULL_OUT * stretch + 1.5D * PIXEL;
        double collarUp = HULL_UP + 1.5D * PIXEL;
        local.box(this.steel, out - collarOut, out + collarOut, up - collarUp, up + collarUp, corner ? 2.0D * COLLAR : COLLAR);

        for (int s = -1; s <= 1; s += 2) {
            double barUp = up + s * FRAME_UP;
            double barOut = out + s * FRAME_OUT;
            local.box(this.coils, out - FRAME_OUT, out + FRAME_OUT, barUp - BAR, barUp + BAR, BAR_LONG);
            local.box(this.coils, barOut - BAR, barOut + BAR, up - FRAME_UP, up + FRAME_UP, BAR_LONG);
            for (int t = -1; t <= 1; t += 2) {
                double blockUp = up + t * FRAME_UP;
                local.box(this.steel, barOut - BLOCK, barOut + BLOCK, blockUp - BLOCK, blockUp + BLOCK, BLOCK_LONG);
            }
            strip(local, out, up, s);
        }

        double foot = up - FRAME_UP - BLOCK;
        local.box(this.steel, out - 0.25D, out + 0.25D, FLOOR, foot + BLOCK, 0.1D);
    }

    /** The light on the back of a frame: one strip on a flat bar and one on an upright one. */
    private void strip(Local local, double out, double up, int s) {
        double lift = BAR + 0.012D;
        double wide = FRAME_OUT - BLOCK;
        double high = FRAME_UP - BLOCK;
        double y = up + s * (FRAME_UP + lift);
        double x = out + s * (FRAME_OUT + lift);
        double[][] uv = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};
        this.glow.quad(new double[][] {local.at(out - wide, y, -STRIP), local.at(out - wide, y, STRIP),
            local.at(out + wide, y, STRIP), local.at(out + wide, y, -STRIP)}, new double[] {0, s, 0}, uv);
        double[] n = outward(local.angle);
        this.glow.quad(new double[][] {local.at(x, up - high, -STRIP), local.at(x, up - high, STRIP),
            local.at(x, up + high, STRIP), local.at(x, up + high, -STRIP)}, s > 0 ? n : flip(n), uv);
    }

    /** A low rail on the floor under one side. */
    private void rail(int side) {
        double angle = side * Math.PI * 2.0D / SIDES;
        double in = this.line - 0.3125D;
        double over = this.line + 0.3125D;
        double top = FLOOR + 0.125D;
        double slant = Math.tan(Math.PI / SIDES);
        for (int k = 0; k < BOXES; k++) {
            double a = slant * (2.0D * k / BOXES - 1.0D);
            double b = slant * (2.0D * (k + 1) / BOXES - 1.0D);
            double[] n = outward(angle);
            double size = this.windows;
            double[][] thin = {{0, 0}, {0, 0.2D}, {size, 0.2D}, {size, 0}};
            this.steel.quad(new double[][] {place(angle, in, top, in * a), place(angle, over, top, over * a),
                place(angle, over, top, over * b), place(angle, in, top, in * b)}, new double[] {0, 1, 0},
                    new double[][] {{0, 0}, {0, 1}, {size, 1}, {size, 0}});
            this.steel.quad(new double[][] {place(angle, over, FLOOR, over * a), place(angle, over, top, over * a),
                place(angle, over, top, over * b), place(angle, over, FLOOR, over * b)}, n, thin);
            this.steel.quad(new double[][] {place(angle, in, FLOOR, in * a), place(angle, in, top, in * a),
                place(angle, in, top, in * b), place(angle, in, FLOOR, in * b)}, flip(n), thin);
        }
    }

    // ------------------------------------------------------------ places

    private double[] place(double angle, double out, double up, double along) {
        return new double[] {-this.radius + out * Math.cos(angle) - along * Math.sin(angle), up,
            out * Math.sin(angle) + along * Math.cos(angle)};
    }

    private static double[] outward(double angle) {
        return new double[] {Math.cos(angle), 0.0D, Math.sin(angle)};
    }

    private static double[] flip(double[] v) {
        return new double[] {-v[0], -v[1], -v[2]};
    }

    /** The space of one coil: straight boxes that look along the coil's own direction. */
    private final class Local {
        private final double angle;
        private final double along;

        Local(double angle, double along) {
            this.angle = angle;
            this.along = along;
        }

        double[] at(double out, double up, double ahead) {
            return place(this.angle, out, up, this.along + ahead);
        }

        /** A box with all six sides. The picture is laid on with as many pixels a block as on any other block. */
        void box(Builder to, double out0, double out1, double up0, double up1, double half) {
            double[][] c = new double[8][];
            for (int k = 0; k < 8; k++) {
                c[k] = at((k & 1) == 0 ? out0 : out1, (k & 2) == 0 ? up0 : up1, (k & 4) == 0 ? -half : half);
            }
            double wide = out1 - out0;
            double high = up1 - up0;
            double[] n = outward(this.angle);
            double[] t = {-n[2], 0.0D, n[0]};
            // On the long sides the whole depth of the picture goes across the bar, so its edges are always there.
            boolean upright = high > wide;
            double[][] across = upright ? new double[][] {{0, 0}, {0, 1}, {high, 1}, {high, 0}}
                    : new double[][] {{0, 0}, {wide, 0}, {wide, 1}, {0, 1}};
            to.quad(new double[][] {c[0], c[1], c[3], c[2]}, flip(t), across);
            to.quad(new double[][] {c[4], c[5], c[7], c[6]}, t, across);
            double[][] tall = {{0, 0}, {high, 0}, {high, 1}, {0, 1}};
            to.quad(new double[][] {c[0], c[2], c[6], c[4]}, flip(n), tall);
            to.quad(new double[][] {c[1], c[3], c[7], c[5]}, n, tall);
            double[][] flat = {{0, 0}, {wide, 0}, {wide, 1}, {0, 1}};
            to.quad(new double[][] {c[0], c[1], c[5], c[4]}, new double[] {0, -1, 0}, flat);
            to.quad(new double[][] {c[2], c[3], c[7], c[6]}, new double[] {0, 1, 0}, flat);
        }
    }

    /** Collects quads and turns each one so that its corners run the right way round for the side it shows. */
    private final class Builder {
        private float[] data = new float[QUAD * 64];
        private int used;

        void quad(double[][] at, double[] n, double[][] uv) {
            double[] p = minus(at[2], at[0]);
            double[] q = minus(at[3], at[1]);
            double[] face = {p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]};
            double length = Math.sqrt(face[0] * face[0] + face[1] * face[1] + face[2] * face[2]);
            boolean turn = face[0] * n[0] + face[1] * n[1] + face[2] * n[2] < 0.0D;
            double phi = Math.atan2(at[0][2] + at[2][2], at[0][0] + at[2][0] + 2.0D * StellaratorLook.this.radius);
            if (this.used + QUAD > this.data.length) {
                this.data = Arrays.copyOf(this.data, this.data.length * 2);
            }
            for (int i = 0; i < 4; i++) {
                int from = turn ? 3 - i : i;
                for (int a = 0; a < 3; a++) {
                    this.data[this.used + a] = (float) at[from][a];
                    this.data[this.used + 3 + a] = (float) n[a];
                }
                this.data[this.used + 6] = (float) uv[from][0];
                this.data[this.used + 7] = (float) uv[from][1];
                this.data[this.used + 8] = (float) (phi / (Math.PI * 2.0D));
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
