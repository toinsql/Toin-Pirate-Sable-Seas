package com.toin.piratesableseas.surf;

/**
 * Builds what moves on the water: one ribbon of skin per crest and the foam each broken wave leaves behind.
 * All output is camera-relative and lives in arrays that are reused every frame.
 */
public final class SurfMesher {
    /** Height of the sea the waves ride on. */
    @FunctionalInterface public interface Sea { double height(double x, double z); }
    /** True when a box, relative to the camera, cannot be seen. */
    @FunctionalInterface public interface Cull { boolean hidden(double x0, double y0, double z0, double x1, double y1, double z1); }

    public static final int MAX_FRAMES = 5000, MAX_SLICES = 5000, MAX_QUADS = 6000;
    public static final int P = SurfShape.NEAR.points;
    /** Blocks covered by one repeat of the foam texture. */
    public static final double FOAM_SPAN = 7.5;
    /** Seconds a crest spends in each pose while it falls. */
    static final double POSE = 0.46;
    /** Detail by distance: every block with the whole cross-section, then every second and every fourth block. */
    private static final double CREST_NEAR = 22, CREST_MID = 52, FOAM_NEAR = 16, FOAM_MID = 40;
    /** Foam patterns repeat after this many blocks, which keeps their coordinates short enough for a float. */
    public static final int WRAP = 1200;
    /** Points of the cross-section drawn at each level of detail. */
    public static final int[][] SKIN = {
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23},
            {0, 2, 4, 6, 8, 10, 12, 14, 16, 18, 20, 21, 23},
            {0, 3, 6, 10, 16, 19, 21, 23}};

    // One frame is the cross-section of a crest at one point along it.
    public final float[] x = new float[MAX_FRAMES * P], y = new float[x.length], z = new float[x.length];
    public final float[] foam = new float[x.length], glow = new float[x.length], shade = new float[x.length];
    public final float[] u = new float[x.length], v = new float[x.length], alpha = new float[x.length];
    public final float[] frameX = new float[MAX_FRAMES], frameZ = new float[MAX_FRAMES];
    public final float[] framePose = new float[MAX_FRAMES], frameHeight = new float[MAX_FRAMES];
    public final float[] frameToX = new float[MAX_FRAMES], frameToZ = new float[MAX_FRAMES];
    /** Which of the {@link SurfTrain} slots the crest belongs to. */
    public final byte[] frameSlot = new byte[MAX_FRAMES];
    /** Row of {@link #SKIN} whose points were filled in. */
    public final byte[] frameDetail = new byte[MAX_FRAMES];
    public int frames;
    /** Torn water over a crest: a sheet blown off the lip, then the splash where it lands. Three points per frame, root first. */
    public static final int VEIL = 3;
    public final float[] veilX = new float[MAX_FRAMES * VEIL * 2], veilY = new float[veilX.length], veilZ = new float[veilX.length];
    public final float[] veilU = new float[veilX.length], veilV = new float[veilX.length], veilA = new float[veilX.length];
    public final int[] sliceA = new int[MAX_SLICES], sliceB = new int[MAX_SLICES];
    /** Row of {@link #SKIN} to draw a slice with. */
    public final byte[] sliceDetail = new byte[MAX_SLICES];
    public int slices;

    /** Foam lying on the water, four vertices per quad. */
    public final float[] foamX = new float[MAX_QUADS * 4], foamY = new float[MAX_QUADS * 4], foamZ = new float[MAX_QUADS * 4];
    public final float[] foamU = new float[MAX_QUADS * 4], foamV = new float[MAX_QUADS * 4], foamA = new float[MAX_QUADS * 4];
    public int quads;

    /** Spray thrown up by the walls the waves run into, four vertices per quad. */
    public static final int MAX_SPRAY = 3000;
    public final float[] sprayX = new float[MAX_SPRAY * 4], sprayY = new float[MAX_SPRAY * 4], sprayZ = new float[MAX_SPRAY * 4];
    public final float[] sprayU = new float[MAX_SPRAY * 4], sprayV = new float[MAX_SPRAY * 4], sprayA = new float[MAX_SPRAY * 4];
    public int sprays;

    private static final int EDGES = SurfTile.N * SurfTile.N * 2;
    private final int[] edgeFrame = new int[EDGES], edgeStamp = new int[EDGES];
    private int stamp;
    private final float[] cornerA = new float[SurfTile.N * SurfTile.N], cornerU = new float[cornerA.length];
    private final float[] cornerV = new float[cornerA.length], cornerY = new float[cornerA.length];
    private final int[] cornerStamp = new int[cornerA.length];

    private SurfField field;
    private SurfTrain train;
    private Sea sea;
    private double camX, camY, camZ;
    private double wrapX, wrapZ;

    /** Nothing to draw this frame. */
    public void clear() {
        frames = slices = quads = cursor = sprays = 0;
    }

    public void build(SurfField field, SurfTrain train, double camX, double camY, double camZ, double radius, double seaLevel,
                      Sea sea, Cull cull) {
        this.field = field;
        this.train = train;
        this.sea = sea;
        this.camX = camX;
        this.camY = camY;
        this.camZ = camZ;
        wrapX = Math.floor(camX / WRAP) * WRAP;
        wrapZ = Math.floor(camZ / WRAP) * WRAP;
        clear();
        double low = seaLevel - 1 - camY, high = seaLevel + 5 - camY;
        for (var tile : field.tiles().values()) {
            if (!tile.hasWaves || gap(tile.x, tile.z, SurfTile.SIZE) > radius) continue;
            double tx = tile.x - camX, tz = tile.z - camZ;
            if (cull.hidden(tx - 8, low, tz - 8, tx + SurfTile.SIZE + 8, high, tz + SurfTile.SIZE + 8)) continue;
            if (tile.cliffCount > 0) for (int slot = 0; slot < SurfTrain.SLOTS; slot++)
                if (train.age[slot] > -EARLY && train.age[slot] < FLIGHT + CREEP) splash(tile, slot);
            for (int bx = 0; bx < SurfTile.BINS; bx++) for (int bz = 0; bz < SurfTile.BINS; bz++) {
                if (!(tile.binMax[bx * SurfTile.BINS + bz] > 0)) continue;
                double wx = tile.x + bx * SurfTile.BIN, wz = tile.z + bz * SurfTile.BIN;
                double near = gap(wx, wz, SurfTile.BIN), rx = wx - camX, rz = wz - camZ;
                if (near > radius || cull.hidden(rx, low, rz, rx + SurfTile.BIN, high, rz + SurfTile.BIN)) continue;
                lather(tile, bx * SurfTile.BIN, bz * SurfTile.BIN, near < FOAM_NEAR ? 0 : near < FOAM_MID ? 1 : 2);
            }
            stamp += 3;
            for (int slot = 0; slot < SurfTrain.SLOTS; slot++) {
                double iso = -train.age[slot];
                if (iso < -10) break;
                for (int bx = 0; bx < SurfTile.BINS; bx++) for (int bz = 0; bz < SurfTile.BINS; bz++) {
                    int bin = bx * SurfTile.BINS + bz;
                    float lo = tile.binMin[bin], hi = tile.binMax[bin];
                    if (hi < iso || hi <= 0) continue;
                    boolean crest = iso > -LANDING && Math.max(iso, SHORE) >= lo && Math.max(iso, SHORE) <= hi;
                    if (!crest) continue;
                    double wx = tile.x + bx * SurfTile.BIN, wz = tile.z + bz * SurfTile.BIN;
                    double near = gap(wx, wz, SurfTile.BIN);
                    double rx = wx - camX, rz = wz - camZ;
                    if (near > radius || cull.hidden(rx - 5, low, rz - 5, rx + SurfTile.BIN + 5, high, rz + SurfTile.BIN + 5)) continue;
                    crest(tile, slot, bx * SurfTile.BIN, bz * SurfTile.BIN,
                            near < CREST_NEAR ? 0 : near < CREST_MID ? 1 : 2, Math.max(iso, SHORE), iso);
                }
                stamp += 3;
            }
        }
    }

    /** A crest stops at the shoreline and sinks there while the swash takes over. */
    private static final double SHORE = 0.05, LANDING = 0.9;
    private static final double TRAIL = 10;

    private double gap(double x, double z, double size) {
        double dx = Math.max(0, Math.max(x - camX, camX - x - size)), dz = Math.max(0, Math.max(z - camZ, camZ - z - size));
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Offshore height of a wave where it is now, zero before the beach is felt. */
    static double swell(SurfTile tile, SurfTrain train, int slot, int c) {
        float part = tile.swell[c];
        if (part <= 0) return 0;
        return train.height[slot] * part * SurfMath.exposure(tile.toX[c], tile.toZ[c], train.swellX, train.swellZ)
                * uneven(tile.x + c / SurfTile.N, tile.z + c % SurfTile.N, train.seed[slot]);
    }

    private void crest(SurfTile tile, int slot, int x0, int z0, int detail, double iso, double real) {
        int mark = stamp + detail + 1, step = 1 << detail;
        float[] time = tile.time;
        for (int cx = x0; cx < x0 + SurfTile.BIN; cx += step) for (int cz = z0; cz < z0 + SurfTile.BIN; cz += step) {
            int c00 = SurfTile.corner(cx, cz), c01 = c00 + step, c10 = c00 + step * SurfTile.N, c11 = c10 + step;
            float t00 = time[c00], t01 = time[c01], t10 = time[c10], t11 = time[c11];
            if (!(t00 + t01 + t10 + t11 == t00 + t01 + t10 + t11)) continue;
            int mask = (t00 > iso ? 1 : 0) | (t01 > iso ? 2 : 0) | (t11 > iso ? 4 : 0) | (t10 > iso ? 8 : 0);
            if (mask == 0 || mask == 15) continue;
            // Edges in ring order: 00-01, 01-11, 11-10, 10-00.
            int a = -1, b = -1;
            for (int e = 0; e < 4; e++) {
                int next = e + 1 & 3;
                if ((mask >> e & 1) == (mask >> next & 1)) continue;
                int from = e == 0 || e == 3 ? c00 : e == 1 ? c01 : c10;
                int to = e == 0 ? c01 : e == 3 ? c10 : c11;
                int id = from * 2 + (e & 1);
                int frame = edgeStamp[id] == mark ? edgeFrame[id] : -2;
                if (frame == -2) {
                    frame = frame(tile, slot, from, to, iso, real, detail);
                    edgeStamp[id] = mark;
                    edgeFrame[id] = frame;
                }
                if (a < 0) a = frame; else if (b < 0) b = frame; else break;
            }
            if (a < 0 || b < 0 || slices == MAX_SLICES || frameHeight[a] <= 0 && frameHeight[b] <= 0) continue;
            // Keep one winding: the beach on the same side for every slice.
            boolean swap = (frameX[b] - frameX[a]) * frameToZ[a] - (frameZ[b] - frameZ[a]) * frameToX[a] < 0;
            sliceA[slices] = swap ? b : a;
            sliceB[slices] = swap ? a : b;
            sliceDetail[slices++] = (byte) detail;
        }
    }

    private int frame(SurfTile tile, int slot, int a, int b, double iso, double real, int detail) {
        if (frames == MAX_FRAMES) return -1;
        double s = Math.clamp((iso - tile.time[a]) / (tile.time[b] - tile.time[a]), 0.0, 1.0);
        double toX = mix(tile.toX, a, b, s), toZ = mix(tile.toZ, a, b, s);
        double length = Math.sqrt(toX * toX + toZ * toZ);
        double wx = tile.x + a / SurfTile.N + s * (b / SurfTile.N - a / SurfTile.N);
        double wz = tile.z + a % SurfTile.N + s * (b % SurfTile.N - a % SurfTile.N);
        int f = frames++;
        frameSlot[f] = (byte) slot;
        frameDetail[f] = (byte) detail;
        frameX[f] = (float) (wx - camX);
        frameZ[f] = (float) (wz - camZ);
        double offshore = swell(tile, train, slot, a) * (1 - s) + swell(tile, train, slot, b) * s;
        if (length < 0.05) offshore = 0; else { toX /= length; toZ /= length; }
        frameToX[f] = (float) toX;
        frameToZ[f] = (float) toZ;
        double depth = mix(tile.depth, a, b, s), strain = offshore * mix(tile.shoaling, a, b, s);
        double height = offshore * SurfMath.growth(depth);
        double rung = SurfTile.level(offshore), fallen = tile.fell(a, rung) * (1 - s) + tile.fell(b, rung) * s;
        double left = fallen <= 0 ? 0 : tile.kept(a, rung) * (1 - s) + tile.kept(b, rung) * s, pose = pose(fallen, strain);
        if (left > 0) {
            double low = Math.min(height, depth + 0.45), spent = SurfMath.smooth(3.2, 5, pose);
            low += (Math.min(low, SurfMath.boreHeight(depth)) - low) * spent;
            height += (low - height) * left;
        }
        if (real < SHORE) height *= 1 - SurfMath.smooth(-SHORE, LANDING, -real);
        framePose[f] = (float) pose;
        frameHeight[f] = height < 0.07 ? 0 : (float) height;
        if (height < 0.07) height = 0.001;

        var shape = SurfShape.NEAR;
        // A wave that broke and calms down is part roll and part swell.
        boolean calming = left > 0 && left < 1;
        float keep = (float) left;
        double stand = calming ? rising(-fallen, strain) : 0, mean = calming ? stand + (pose - stand) * left : pose;
        int row = shape.row(pose), other = calming ? shape.row(stand) : 0, base = f * P;
        double back = 2.4 + (2.1 - 0.12 * mean) * height;
        double sea0 = sea.height(wx - toX * back, wz - toZ * back), sea1 = sea.height(wx, wz);
        double reach = 2.2 * height, sea2 = sea.height(wx + toX * reach, wz + toZ * reach);
        double rough = SurfMath.smooth(3.1, 4, pose) * height * left, seconds = train.seconds;
        // Far out the wave is a swelling of the sea that is already drawn there. It gets a body of its own as it stands up.
        double solid = Math.min(1, height * 3.5) * (0.58 + 0.42 * SurfMath.smooth(0.25, 1.1, mean));
        // Phases use plain coordinates: projecting them on a turning direction would tear far from the origin.
        double place = wx * 1.31 + wz * 1.13, px = wx - wrapX, pz = wz - wrapZ;
        for (int p : SKIN[detail]) {
            int r = row + p, i = base + p;
            float ahead = shape.front[r], over = shape.up[r], white = shape.foam[r], lit = shape.glow[r], dark = shape.shade[r];
            float behindSkin = shape.skinBack[r], aheadSkin = shape.skinFront[r];
            if (calming) {
                int o = other + p;
                ahead = shape.front[o] + (ahead - shape.front[o]) * keep;
                over = shape.up[o] + (over - shape.up[o]) * keep;
                white = shape.foam[o] + (white - shape.foam[o]) * keep;
                lit = shape.glow[o] + (lit - shape.glow[o]) * keep;
                dark = shape.shade[o] + (dark - shape.shade[o]) * keep;
                aheadSkin = shape.skinFront[o] + (aheadSkin - shape.skinFront[o]) * keep;
            }
            double forward = ahead * height - shape.back[r] * back;
            double up = over * height;
            double skin = behindSkin * back + aheadSkin * height;
            if (rough > 0) {
                double bump = sin(place + skin * 2.3 - seconds * 5.1) + sin(wx * 2.9 - wz * 2.3 - skin * 1.4 + seconds * 6.7 + p);
                up += 0.075 * rough * bump * Math.min(1, over * 3);
                forward += 0.06 * rough * sin(place * 1.7 + seconds * 4.3 + p * 0.9);
            }
            double level = forward < 0 ? sea1 + (sea0 - sea1) * (-forward / back) : sea1 + (sea2 - sea1) * Math.min(1, forward / Math.max(reach, 0.01));
            x[i] = (float) (wx + toX * forward - camX);
            y[i] = (float) (level + up - camY);
            z[i] = (float) (wz + toZ * forward - camZ);
            foam[i] = white;
            glow[i] = lit;
            shade[i] = dark;
            alpha[i] = (float) (Math.min(1, Math.max(over * 6, white)) * solid);
            u[i] = (float) ((px + toX * skin) / FOAM_SPAN);
            v[i] = (float) ((pz + toZ * skin) / FOAM_SPAN);
        }
        if (detail < 2) veil(f, pose, height * solid * left, wx, sea1 - camY, wz, toX, toZ, seconds);
        return f;
    }

    private void veil(int f, double pose, double height, double wx, double level, double wz, double toX, double toZ,
                      double seconds) {
        // Spindrift trails off the lip while it is thrown. The splash jumps from the landing and falls back.
        double drift = SurfMath.smooth(1.1, 2.1, pose) * (1 - SurfMath.smooth(3, 3.8, pose));
        double leap = SurfMath.smooth(2.7, 3.5, pose) * (1 - SurfMath.smooth(3.9, 5, pose));
        double ragged = 0.70 + 0.30 * sin(wx * 1.7 + wz * 1.1 + seconds * 0.7) * sin(wx * 0.6 - wz * 0.8 + 2);
        for (int part = 0; part < 2; part++) {
            double strength = part == 0 ? drift : leap;
            double root = part == 0 ? 0.30 : 1.30 + 0.12 * (pose - 3), base = part == 0 ? 0.93 : 0.12;
            double lean = part == 0 ? -1.15 : 0.45, rise = (part == 0 ? 0.42 : 1.05) * strength * ragged;
            for (int k = 0; k < VEIL; k++) {
                int i = (f * 2 + part) * VEIL + k;
                double t = k / (double) (VEIL - 1), forward = (root + lean * t * Math.max(strength, 0.2)) * height;
                veilX[i] = (float) (wx + toX * forward - camX);
                veilY[i] = (float) (level + (base + rise * t * (part == 0 ? 1 : 2 - t)) * height);
                veilZ[i] = (float) (wz + toZ * forward - camZ);
                veilA[i] = (float) (strength * (part == 0 ? 0.50 : 0.86) * (1 - t) * Math.min(1, height * 1.4));
                double skin = (1.4 + 1.6 * t) * height - (part == 0 ? 0 : 1.1 * (pose - 3));
                veilU[i] = (float) ((wx - wrapX + toX * skin) / FOAM_SPAN);
                veilV[i] = (float) ((wz - wrapZ + toZ * skin) / FOAM_SPAN);
            }
        }
    }

    /** Seconds the spray stays up, and how uneven its start is along the wall. */
    private static final double FLIGHT = 1.9, CREEP = 0.35, EARLY = 0.7;

    private void splash(SurfTile tile, int slot) {
        double seconds = train.seconds;
        for (int c = 0; c < tile.cliffCount && sprays + 6 <= MAX_SPRAY; c++) {
            double ax = tile.x + tile.cliffEdge[c * 4], az = tile.z + tile.cliffEdge[c * 4 + 1];
            double bx = tile.x + tile.cliffEdge[c * 4 + 2], bz = tile.z + tile.cliffEdge[c * 4 + 3];
            if (gap(Math.min(ax, bx), Math.min(az, bz), 1) > CREST_MID) continue;
            double ox = tile.cliffOut[c * 2], oz = tile.cliffOut[c * 2 + 1];
            // Leaning along the path of the wave, not square to each block, joins the sheets of a stepped wall.
            int ca = SurfTile.corner((int) tile.cliffEdge[c * 4], (int) tile.cliffEdge[c * 4 + 1]);
            int cb = SurfTile.corner((int) tile.cliffEdge[c * 4 + 2], (int) tile.cliffEdge[c * 4 + 3]);
            double oxa = out(-tile.toX[ca], ox), oza = out(-tile.toZ[ca], oz), oxb = out(-tile.toX[cb], ox), ozb = out(-tile.toZ[cb], oz);
            double face = SurfMath.exposure(-ox, -oz, train.swellX, train.swellZ) * tile.cliffEnergy[c] * train.height[slot];
            for (int sheet = 0; sheet < 3; sheet++) {
                double a0 = burst(ax, az, slot, sheet), a1 = burst(bx, bz, slot, sheet);
                if (a0 <= 0 && a1 <= 0) continue;
                double h0 = face * uneven(ax, az, train.seed[slot]), h1 = face * uneven(bx, bz, train.seed[slot]);
                if (Math.max(h0, h1) < 0.35) continue;
                for (int k = 0; k < 2; k++) {
                    int n = sprays++ * 4;
                    spray(n, ax, az, oxa, oza, h0, a0, k * 0.5, sheet, seconds);
                    spray(n + 1, bx, bz, oxb, ozb, h1, a1, k * 0.5, sheet, seconds);
                    spray(n + 2, bx, bz, oxb, ozb, h1, a1, k * 0.5 + 0.5, sheet, seconds);
                    spray(n + 3, ax, az, oxa, oza, h0, a0, k * 0.5 + 0.5, sheet, seconds);
                }
            }
        }
    }

    private static double out(double path, double wall) {
        return path == path ? 0.9 * path + 0.1 * wall : wall;
    }

    /** Seconds since the water shot up at this point of the wall, in parts of its flight. */
    private double burst(double x, double z, int slot, int sheet) {
        double late = CREEP * (0.5 + 0.5 * sin(x * 0.9 + z * 1.1 + train.seed[slot] + sheet * 2)) + sheet * 0.12;
        double t = (train.age[slot] - late + EARLY) / FLIGHT;
        return t >= 1 ? 0 : t;
    }

    private void spray(int n, double x, double z, double ox, double oz, double height, double flight, double up, int sheet, double seconds) {
        double t = Math.max(flight, 0), ragged = 0.80 + 0.20 * sin(x * 0.83 + z * 0.71 + sheet * 1.9 + train.newest);
        double rise = height * (4.3 - 1.15 * sheet) * ragged * 4 * t * (1 - t);
        double lean = 0.25 + 0.55 * sheet + (0.3 + 0.9 * t) * up * up * height * (0.55 + 0.35 * sheet);
        sprayX[n] = (float) (x + ox * lean - camX);
        sprayY[n] = (float) (sea.height(x + ox * 0.5, z + oz * 0.5) - 0.1 + rise * up - camY);
        sprayZ[n] = (float) (z + oz * lean - camZ);
        double fade = SurfMath.smooth(0, 0.08, t) * (1 - t * t * t) * Math.min(1, height * 1.6);
        sprayA[n] = (float) (fade * (up < 0.9 ? 1 : 0.10));
        // The pattern climbs with the water and lags behind when it falls.
        sprayU[n] = (float) (((x - wrapX) + (z - wrapZ) + sheet * 3.1) / FOAM_SPAN);
        sprayV[n] = (float) ((rise * up * 0.8 - 2.2 * t) / FOAM_SPAN + 0.37 * sheet);
    }

    /** Pose of a crest the water still carries. It stands up as the bottom comes near, and in time for the fall ahead. */
    static double rising(double fallen, double strain) {
        return Math.max(SurfMath.smooth(0.55, 1, strain), SurfMath.smooth(-1.15, 0, fallen));
    }

    /** Pose of the crest, on its way up and then by the seconds since it broke. */
    static double pose(double fallen, double strain) {
        return fallen <= 0 ? rising(fallen, strain) : Math.min(SurfShape.LAST, 1 + fallen / POSE);
    }

    /** Density of the foam a wave leaves, by how long it had been falling when it came by and the seconds since. */
    private static double foam(double fallen, double left, double after) {
        return SurfMath.smooth(0, 0.6, fallen) * left * (after <= 0 ? 0 : FADING[(int) (after * FADE_STEPS)]);
    }

    private static final int FADE_STEPS = 48;
    private static final float[] FADING = new float[(int) (TRAIL * FADE_STEPS) + 1];
    static {
        for (int i = 0; i < FADING.length; i++) {
            double after = i / (double) FADE_STEPS;
            FADING[i] = (float) (0.38 * Math.exp(-after / 1.4) + 0.62 * Math.exp(-after / 6));
        }
    }

    /** Foam on the water of one square: what broken waves left there, and thin lines that show the water moving. */
    private void lather(SurfTile tile, int x0, int z0, int detail) {
        int mark = stamp + detail + 1, step = 1 << detail;
        for (int cx = x0; cx < x0 + SurfTile.BIN; cx += step) for (int cz = z0; cz < z0 + SurfTile.BIN; cz += step) {
            int c00 = SurfTile.corner(cx, cz), c01 = c00 + step, c10 = c00 + step * SurfTile.N, c11 = c10 + step;
            if (Math.max(Math.max(lay(tile, c00, mark), lay(tile, c01, mark)),
                    Math.max(lay(tile, c11, mark), lay(tile, c10, mark))) < 0.06 || quads == MAX_QUADS) continue;
            put(tile, c00);
            put(tile, c01);
            put(tile, c11);
            put(tile, c10);
        }
    }

    private float lay(SurfTile tile, int c, int mark) {
        if (cornerStamp[c] == mark) return cornerA[c];
        cornerStamp[c] = mark;
        float time = tile.time[c];
        cornerY[c] = Float.NaN;
        if (!(time > -0.5) || tile.swell[c] <= 0) return cornerA[c] = 0;
        int cx = tile.x + c / SurfTile.N, cz = tile.z + c % SurfTile.N;
        double density = 0, moved = 0;
        // Oldest first: a wave that breaks here sweeps the foam before it away.
        for (int slot = SurfTrain.SLOTS - 1; slot >= 0; slot--) {
            double after = train.age[slot] + time;
            if (after < -2.6) break;
            if (after > TRAIL) continue;
            double offshore = swell(tile, train, slot, c);
            moved += SurfMath.carry(after) * SurfMath.slosh(offshore * tile.growth[c], tile.speed[c]);
            if (after <= -0.3) continue;
            double level = SurfTile.level(offshore), fallen = tile.fell(c, level);
            if (fallen <= 0) continue;
            double left = tile.kept(c, level);
            density *= 1 - left * SurfMath.smooth(-0.3, 0.4, after);
            density = Math.max(density, foam(fallen, left, after));
        }
        cornerU[c] = (float) ((cx - wrapX - tile.toX[c] * moved) / FOAM_SPAN);
        cornerV[c] = (float) ((cz - wrapZ - tile.toZ[c] * moved) / FOAM_SPAN);
        return cornerA[c] = Math.max((float) density, tile.lines[c]);
    }

    private void put(SurfTile tile, int c) {
        int cx = tile.x + c / SurfTile.N, cz = tile.z + c % SurfTile.N;
        int n = foamCursor();
        foamX[n] = (float) (cx - camX);
        foamZ[n] = (float) (cz - camZ);
        if (cornerY[c] != cornerY[c]) cornerY[c] = (float) (sea.height(cx, cz) - camY);
        foamY[n] = cornerY[c];
        foamU[n] = cornerU[c];
        foamV[n] = cornerV[c];
        foamA[n] = cornerA[c];
    }

    private int cursor;

    private int foamCursor() {
        int n = quads * 4 + cursor;
        if (++cursor == 4) {
            cursor = 0;
            quads++;
        }
        return n;
    }

    private static double mix(float[] v, int a, int b, double s) {
        return v[a] + (v[b] - v[a]) * s;
    }

    private static final float[] SINE = new float[4096];
    static {
        for (int i = 0; i < SINE.length; i++) SINE[i] = (float) Math.sin(i * 2 * Math.PI / SINE.length);
    }

    static double sin(double a) {
        return SINE[(int) Math.floor(a * (4096 / (2 * Math.PI))) & 4095];
    }

    /** {@link SurfMath#unevenness} from the table. */
    static double uneven(double x, double z, double seed) {
        return 1 + 0.17 * sin(x * 0.083 + z * 0.047 + seed * 2.1) + 0.15 * sin(z * 0.091 - x * 0.039 + seed * 3.7)
                + 0.09 * sin((x + z) * 0.23 + seed * 5.3);
    }
}
