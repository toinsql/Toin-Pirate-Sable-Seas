package com.toin.piratesableseas.surf;

/** How the water of a beach moves at a point, worked out from a solved tile and the waves of the moment. */
public final class SurfMotion {
    /** What the surf does at one point. Speeds are in blocks per second. */
    public static final class Sample {
        /** Blocks over the sea around it, without the part of the lip that is thrown. */
        public double height;
        /** How fast that height changes, and how steep it is. */
        public double rise, slopeX, slopeZ;
        /** The water itself: out to sea before a crest, in with it, and slowly back. */
        public double flowX, flowZ;
        /** The tumbling water of a broken wave, near the surface. */
        public double boreX, boreZ;
        /** 0 to 1, how much of this is a wave that is breaking, and how tall its crest is. */
        public double breaking, crest;
        /** Way to the beach. */
        public double toX, toZ;

        void clear() {
            height = rise = slopeX = slopeZ = flowX = flowZ = boreX = boreZ = breaking = crest = toX = toZ = 0;
        }

        void copy(Sample o) {
            height = o.height;
            rise = o.rise;
            slopeX = o.slopeX;
            slopeZ = o.slopeZ;
            flowX = o.flowX;
            flowZ = o.flowZ;
            boreX = o.boreX;
            boreZ = o.boreZ;
            breaking = o.breaking;
            crest = o.crest;
            toX = o.toX;
            toZ = o.toZ;
        }

        /** Where the tables are being read: a corner and the weights of the four around that place. */
        private int c;
        private double a, b, d, e;

        private void move(SurfTile tile, double x, double z) {
            int cx = Math.min((int) Math.floor(x) - tile.x, SurfTile.SIZE - 1), cz = Math.min((int) Math.floor(z) - tile.z, SurfTile.SIZE - 1);
            double fx = x - tile.x - cx, fz = z - tile.z - cz;
            c = SurfTile.corner(cx, cz);
            a = (1 - fx) * (1 - fz);
            b = (1 - fx) * fz;
            d = fx * (1 - fz);
            e = fx * fz;
        }

        private double mix(float[] v) {
            return a * v[c] + b * v[c + 1] + d * v[c + SurfTile.N] + e * v[c + SurfTile.N + 1];
        }

        private double fell(SurfTile tile, double rung) {
            return a * tile.fell(c, rung) + b * tile.fell(c + 1, rung) + d * tile.fell(c + SurfTile.N, rung) + e * tile.fell(c + SurfTile.N + 1, rung);
        }

        private double kept(SurfTile tile, double rung) {
            return a * tile.kept(c, rung) + b * tile.kept(c + 1, rung) + d * tile.kept(c + SurfTile.N, rung) + e * tile.kept(c + SurfTile.N + 1, rung);
        }
    }

    /** The water that runs up the sand. */
    public static final class Film {
        public double thickness, flowX, flowZ;
        /** Whether it is on its way back to the sea. */
        public boolean back;
    }

    private SurfMotion() {}

    /** Blocks over which the steep face of a breaker is felt. A hull or a body is no point. */
    private static final double SOFT = 0.45;

    /** Outline of a crest this many blocks behind the point, 0 to 1. Negative while it is still on its way. */
    static double outline(double past, double height, double pose) {
        if (past >= 0) return SurfShape.heel(pose, past / SurfShape.back(pose, height));
        if (past < -4.3 * height - 2 * SOFT) return 0;
        return (SurfShape.face(pose, -past / height) + SurfShape.face(pose, Math.max(0, -past - SOFT) / height)
                + SurfShape.face(pose, Math.max(0, -past - 2 * SOFT) / height)) / 3;
    }

    /** Pull back out to sea under a broken wave, in parts of the speed of its crest. */
    private static final double UNDERTOW = 0.16;

    public static boolean sample(SurfTile tile, SurfTrain train, double x, double z, double strength, Sample out) {
        if (tile.dry((int) Math.floor(x), (int) Math.floor(z))) return false;
        out.move(tile, x, z);
        double swell = out.mix(tile.swell), time = out.mix(tile.time);
        if (!(swell > 0.01) || !(time == time)) return false;
        double toX = out.mix(tile.toX), toZ = out.mix(tile.toZ), length = Math.sqrt(toX * toX + toZ * toZ);
        if (length < 0.05) return false;
        out.clear();
        out.toX = toX /= length;
        out.toZ = toZ /= length;
        double pull = out.mix(tile.pull), speed = out.mix(tile.speed);
        double facing = SurfMath.exposure(toX, toZ, train.swellX, train.swellZ);
        pull *= facing;
        time = Math.max(time, 0);
        double flow = 0;
        for (int slot = 0; slot < SurfTrain.SLOTS; slot++) {
            double after = train.age[slot] + time;
            if (after < -4) continue;
            if (after > 7.8) break;
            out.move(tile, x, z);
            double offshore = train.height[slot] * swell * facing * SurfMesher.uneven(x, z, train.seed[slot]);
            double rung = SurfTile.level(offshore), broken = out.fell(tile, rung);
            broken = broken < -0.3 ? 0 : out.kept(tile, rung) * SurfMath.smooth(-0.3, 0.3, broken);
            // The same water that moves the drawn foam. Whatever floats stays longer with a crest that carries it than with the water that runs back. Before the
            // wave breaks both have to come out even, or the whole sea would drift ashore. After that it does.
            double pace = SurfMath.current(after) * SurfMath.slosh(train.height[slot] * pull, speed);
            flow += pace / (1 + (1 - broken) * pace / speed)
                    - UNDERTOW * speed * broken * SurfMath.smooth(1.2, 2.6, after) * (1 - SurfMath.smooth(5, 7.8, after));
            double past = after * speed;
            if (offshore > 0.03 && past > -2 - 8 * offshore && past < 3 + 4 * offshore) crest(tile, train, slot, x, z, speed, out);
        }
        out.flowX = toX * flow * strength;
        out.flowZ = toZ * flow * strength;
        out.boreX *= strength;
        out.boreZ *= strength;
        return true;
    }

    /** Adds the body of one wave. What it looks like depends on the ground under its crest, and that is blocks away. */
    private static void crest(SurfTile tile, SurfTrain train, int slot, double x, double z, double speed, Sample out) {
        double age = train.age[slot], lag = age + Math.max(out.mix(tile.time), 0), past = 0, px = x, pz = z, pace = speed;
        for (int step = 0; step < 2; step++) {
            double nx = Math.clamp(px + out.toX * lag * pace, tile.x, tile.x + SurfTile.SIZE), nz = Math.clamp(pz + out.toZ * lag * pace, tile.z, tile.z + SurfTile.SIZE);
            out.move(tile, nx, nz);
            double there = out.mix(tile.time);
            if (!(there > 0)) {
                // It ran up the sand already.
                out.move(tile, px, pz);
                break;
            }
            past += (nx - px) * out.toX + (nz - pz) * out.toZ;
            px = nx;
            pz = nz;
            lag = age + there;
            pace = out.mix(tile.speed);
        }
        past += lag * pace;
        double offshore = train.height[slot] * out.mix(tile.swell) * SurfMath.exposure(out.toX, out.toZ, train.swellX, train.swellZ)
                * SurfMesher.uneven(px, pz, train.seed[slot]);
        double rung = SurfTile.level(offshore), fallen = out.fell(tile, rung), left = fallen <= 0 ? 0 : out.kept(tile, rung);
        double pose = SurfMesher.pose(fallen, offshore * out.mix(tile.shoaling));
        double height = SurfMath.standing(offshore, out.mix(tile.depth), pose, left) * SurfMath.landed(age);
        if (height < 0.05) return;
        double shape = outline(past, height, pose);
        if (shape > 0) {
            double rise = (outline(past + 0.05 * speed, height, pose) - shape) * 20 * height;
            out.height += height * shape;
            out.rise += rise;
            out.slopeX -= rise * out.toX / speed;
            out.slopeZ -= rise * out.toZ / speed;
        }
        if (left <= 0) return;
        double here = past < 0 ? shape : 1 - SurfMath.smooth(0.2, 1.5, past / speed);
        double breaking = left * SurfMath.smooth(0, 0.5, fallen) * here * Math.min(1, height * 2);
        if (breaking <= out.breaking) return;
        out.breaking = breaking;
        out.crest = height;
        out.boreX = out.toX * 0.8 * speed * breaking;
        out.boreZ = out.toZ * 0.8 * speed * breaking;
    }

    static boolean film(SurfTile tile, SurfTrain train, double x, double up, double z, double strength, Film out) {
        int cx = (int) Math.floor(x) - tile.x, cz = (int) Math.floor(z) - tile.z, i = tile.shoreAt[cx * SurfTile.SIZE + cz] - 1;
        if (i < 0 || tile.shoreWater[i] || up < tile.shoreTop[i] - 0.1 || up > tile.shoreTop[i] + 0.4) return false;
        double fx = x - Math.floor(x), fz = z - Math.floor(z);
        double run = Math.max(0, (1 - fx) * ((1 - fz) * tile.shoreRun[i * 4] + fz * tile.shoreRun[i * 4 + 1])
                + fx * (fz * tile.shoreRun[i * 4 + 2] + (1 - fz) * tile.shoreRun[i * 4 + 3]));
        double toX = tile.shoreToX[i], toZ = tile.shoreToZ[i];
        double energy = tile.shoreEnergy[i] * SurfMath.exposure(toX, toZ, train.swellX, train.swellZ);
        out.thickness = 0;
        for (int slot = 0; slot < SurfTrain.SLOTS; slot++) {
            double age = train.age[slot];
            if (age <= 0) continue;
            if (age >= SurfMath.UP + SurfMath.DOWN) break;
            double height = train.height[slot] * energy * SurfMesher.uneven(x, z, train.seed[slot]);
            double reach = SurfMath.reach(height), edge = reach * SurfMath.rush(age);
            if (edge <= run) continue;
            // As deep as the sheet that is drawn.
            double thickness = Math.min(0.40, 0.27 * height) * (1 - 0.75 * age / (SurfMath.UP + SurfMath.DOWN)) * Math.pow(1 - run / edge, 0.7);
            if (thickness <= out.thickness) continue;
            double pace = age < SurfMath.UP ? 2 * (1 - age / SurfMath.UP) / SurfMath.UP
                    : -2 * (age - SurfMath.UP) / (SurfMath.DOWN * SurfMath.DOWN);
            double flow = Math.clamp(reach * pace * (0.35 + 0.65 * run / edge), -3, 4) * strength;
            out.thickness = thickness;
            out.back = pace < 0;
            out.flowX = toX * flow;
            out.flowZ = toZ * flow;
        }
        return out.thickness > 0.01;
    }
}
