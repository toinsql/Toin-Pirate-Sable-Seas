package com.toin.piratesableseas.surf;

/**
 * Side view of a wave through its life, drawn by hand as six poses and blended:
 * 0 swell, 1 upright, 2 lip thrown, 3 lip landing with the tube open, 4 splash, 5 rolling foam.
 * Baked into tables, so shaping a crest at run time is a copy and not a computation.
 */
public final class SurfShape {
    /** Poses reached by {@link #ROWS} table rows. */
    public static final double LAST = 5;
    private static final int STEP = 32;
    static final int ROWS = (int) LAST * STEP + 1;

    /** Back of the wave in back lengths, front in wave heights towards the beach. Then height and paint. */
    public final float[] back, front, up, foam, glow, shade;
    /** Distance along the skin from the crest, in the same two units, to unroll the foam. */
    public final float[] skinBack, skinFront;
    public final int points;

    // Sixteen control points: back toe to crest (0-5), over the lip (6-8), under it (9-10), down the face (11-15).
    private static final double[] BACK = {1, .70, .45, .25, .09, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
    private static final double[][] FRONT = {
            {0, 0, 0, 0, 0, 0, .32, .66, 1.0, 1.32, 1.64, 1.98, 2.36, 2.85, 3.5, 4.3},
            {0, 0, 0, 0, 0, 0, .07, .13, .18, .21, .24, .28, .36, .56, 1.0, 1.8},
            {0, 0, 0, 0, .02, .08, .36, .68, .95, .72, .46, .20, .10, .22, .68, 1.7},
            {0, 0, 0, 0, .05, .16, .56, 1.06, 1.42, .98, .58, .26, .14, .30, .84, 1.9},
            {0, 0, 0, 0, .05, .18, .52, .98, 1.42, 1.74, 1.92, 2.04, 2.16, 2.32, 2.6, 3.1},
            {0, 0, 0, 0, .02, .06, .34, .68, .98, 1.2, 1.36, 1.48, 1.6, 1.76, 2.05, 2.7}};
    private static final double[][] UP = {
            {0, .10, .36, .68, .94, 1, .97, .89, .77, .63, .48, .34, .21, .10, .03, 0},
            {0, .08, .30, .60, .91, 1, .99, .95, .89, .81, .71, .59, .42, .21, .05, 0},
            {0, .08, .28, .56, .86, .97, 1, .94, .78, .81, .85, .70, .46, .19, .03, 0},
            {0, .08, .26, .51, .79, .91, .95, .70, .08, .52, .78, .68, .42, .15, .02, 0},
            {0, .10, .27, .48, .68, .76, .82, .92, .90, .70, .50, .34, .21, .11, .03, 0},
            {0, .24, .50, .72, .90, .96, 1, .97, .87, .72, .55, .39, .25, .13, .04, 0}};
    private static final double[][] FOAM = {
            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
            {0, 0, 0, 0, .06, .24, .22, .10, .05, .02, 0, 0, .04, .08, .04, 0},
            {0, 0, 0, .02, .10, .24, .24, .38, 1, .95, .14, .08, .16, .24, .14, 0},
            {0, 0, .03, .09, .22, .34, .34, .50, 1, 1, .42, .20, .28, .62, .95, .35},
            {0, .10, .32, .56, .84, .96, 1, 1, 1, 1, 1, 1, 1, .95, .80, .2},
            {0, .42, .60, .76, .92, 1, 1, 1, 1, 1, 1, 1, .98, .92, .66, 0}};
    /** Light coming through thin water. */
    private static final double[][] GLOW = {
            {0, 0, .02, .08, .16, .20, .16, .10, .05, .02, 0, 0, 0, 0, 0, 0},
            {0, 0, .05, .20, .55, .82, .92, .86, .74, .58, .42, .28, .15, .06, 0, 0},
            {0, 0, .05, .22, .60, .88, 1, 1, .95, .85, .62, .44, .24, .10, 0, 0},
            {0, 0, .04, .16, .45, .70, .85, .80, .60, .55, .46, .34, .20, .10, 0, 0},
            {0, 0, .02, .08, .18, .25, .25, .22, .20, .15, .10, .08, .05, .02, 0, 0},
            {0, 0, 0, .02, .05, .08, .08, .06, .04, .02, 0, 0, 0, 0, 0, 0}};
    private static final double[][] SHADE = {
            {1, 1, 1.02, 1.05, 1.08, 1.06, 1.0, .95, .91, .88, .86, .86, .88, .92, .97, 1},
            {1, 1, 1.02, 1.05, 1.08, 1.06, .98, .90, .83, .77, .72, .68, .66, .70, .85, 1},
            {1, 1, 1.02, 1.05, 1.07, 1.06, 1.04, .98, .90, .62, .52, .52, .58, .66, .84, 1},
            {1, 1, 1.02, 1.04, 1.05, 1.04, 1.02, .94, .88, .55, .46, .46, .54, .64, .84, 1},
            {1, 1, 1, 1.02, 1.03, 1.03, 1.03, 1.03, 1.02, .96, .90, .86, .84, .85, .92, 1},
            {1, 1, 1, 1.01, 1.02, 1.03, 1.03, 1.02, .99, .95, .90, .86, .84, .86, .93, 1}};

    // After the poses: these two bake them.
    public static final SurfShape NEAR = new SurfShape(new double[] {
            0, 1, 2, 3, 3.6, 4.3, 5, 5.5, 6, 6.5, 7, 7.5, 8, 8.5, 9, 9.5, 10, 10.6, 11.2, 12, 12.8, 13.5, 14.2, 15});
    public static final SurfShape FAR = new SurfShape(new double[] {0, 1.5, 3, 4.3, 5, 6, 7, 8, 9.5, 11.2, 12.8, 14.2, 15});

    /** How far the outline is kept in front of the crest, in heights, and in how many steps. The back is one back length. */
    private static final double AHEAD = 4.3;
    private static final int CUTS = 64;
    private static final float[] FACE = new float[ROWS * (CUTS + 1)], HEEL = new float[FACE.length];
    static {
        double[] behind = new double[CUTS + 1];
        for (int k = 0; k <= CUTS; k++) {
            behind[k] = 5;
            while (behind[k] > 0 && curve(BACK, behind[k]) < k / (double) CUTS) behind[k] -= 0.01;
        }
        // Only the six drawn poses have a clear inside. Between them the body swells from one to the next.
        var drawn = new double[(int) LAST + 1][CUTS + 1];
        for (int pose = 0; pose <= LAST; pose++) {
            double x0 = FRONT[pose][5], y0 = UP[pose][5];
            for (int k = 0; k <= CUTS; k++) drawn[pose][k] = k * AHEAD / CUTS <= x0 ? y0 : 9;
            for (double at = 5.04; at < 15.02; at += 0.04) {
                double x1 = curve(FRONT[pose], Math.min(at, 15)), y1 = curve(UP[pose], Math.min(at, 15));
                for (int k = Math.max(0, (int) Math.ceil(Math.min(x0, x1) * CUTS / AHEAD)); k <= CUTS && k * AHEAD / CUTS <= Math.max(x0, x1); k++)
                    drawn[pose][k] = Math.min(drawn[pose][k], Math.max(0, x1 == x0 ? y1 : y0 + (y1 - y0) * (k * AHEAD / CUTS - x0) / (x1 - x0)));
                x0 = x1;
                y0 = y1;
            }
            for (int k = 0; k <= CUTS; k++) if (drawn[pose][k] > 2) drawn[pose][k] = 0;
        }
        for (int row = 0; row < ROWS; row++) {
            double pose = row / (double) STEP;
            int a = Math.min((int) pose, (int) LAST - 1), base = row * (CUTS + 1);
            for (int k = 0; k <= CUTS; k++) {
                HEEL[base + k] = (float) Math.max(0, blend(UP, pose, behind[k]));
                FACE[base + k] = (float) (drawn[a][k] + (drawn[a + 1][k] - drawn[a][k]) * share(pose, a));
            }
        }
    }

    /** Height of the body of the wave in front of its crest, by the distance in crest heights. The lip hangs over it. */
    static double face(double pose, double ahead) {
        return cut(FACE, pose, ahead * (CUTS / AHEAD));
    }

    /** Height behind the crest, by the distance in back lengths. */
    static double heel(double pose, double behind) {
        return cut(HEEL, pose, behind * CUTS);
    }

    private static double cut(float[] outline, double pose, double at) {
        int k = (int) at;
        if (k >= CUTS) return 0;
        int i = (int) (Math.clamp(pose, 0, LAST) * STEP + 0.5) * (CUTS + 1) + k;
        return outline[i] + (outline[i + 1] - outline[i]) * (at - k);
    }

    /** Length of the back of a crest in blocks. */
    static double back(double pose, double height) {
        return 2.4 + (2.1 - 0.12 * pose) * height;
    }

    private SurfShape(double[] at) {
        points = at.length;
        back = new float[ROWS * points];
        front = new float[back.length];
        up = new float[back.length];
        foam = new float[back.length];
        glow = new float[back.length];
        shade = new float[back.length];
        skinBack = new float[back.length];
        skinFront = new float[back.length];
        for (int row = 0; row < ROWS; row++) {
            double pose = row / (double) STEP;
            int crest = 0;
            for (int p = 0; p < points; p++) {
                int i = row * points + p;
                back[i] = (float) curve(BACK, at[p]);
                front[i] = (float) blend(FRONT, pose, at[p]);
                up[i] = (float) blend(UP, pose, at[p]);
                foam[i] = (float) Math.clamp(blend(FOAM, pose, at[p]), 0, 1);
                glow[i] = (float) Math.clamp(blend(GLOW, pose, at[p]), 0, 1);
                shade[i] = (float) blend(SHADE, pose, at[p]);
                if (at[p] <= 5) crest = p;
            }
            for (int p = crest - 1; p >= 0; p--) skinBack[row * points + p] = -back[row * points + p];
            for (int p = crest + 1; p < points; p++) {
                int i = row * points + p;
                skinFront[i] = skinFront[i - 1] + (float) Math.hypot(front[i] - front[i - 1], up[i] - up[i - 1]);
            }
        }
    }

    /** Row of the table for a pose, times the number of points. */
    public int row(double pose) {
        return (int) (Math.clamp(pose, 0, LAST) * STEP + 0.5) * points;
    }

    /** How far a pose is on its way from the drawn one before it to the next. */
    private static double share(double pose, int before) {
        double t = pose - before, s = t * t * (3 - 2 * t);
        return before == 2 ? t : 0.5 * (s + t);
    }

    private static double blend(double[][] poses, double pose, double at) {
        int a = Math.min((int) pose, poses.length - 2);
        double e = share(pose, a);
        return curve(poses[a], at) * (1 - e) + curve(poses[a + 1], at) * e;
    }

    /** Catmull-Rom through the control points. */
    private static double curve(double[] v, double at) {
        int i = Math.min((int) at, v.length - 2);
        double t = at - i;
        double a = v[Math.max(i - 1, 0)], b = v[i], c = v[i + 1], d = v[Math.min(i + 2, v.length - 1)];
        return b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }
}
