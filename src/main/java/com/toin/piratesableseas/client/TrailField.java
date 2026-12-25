package com.toin.piratesableseas.client;

import java.util.Arrays;

/** World-space foam and entrained air. One raster per client tick, independent of mesh resolution. */
final class TrailField {
    private static final int SIZE = 256, MASK = SIZE - 1;
    private final float[] white = new float[SIZE * SIZE], air = new float[SIZE * SIZE];
    private int originX, originZ, low, high = MASK;
    private boolean active;

    void begin(int cameraX, int cameraZ) { begin(cameraX, cameraZ, SIZE / 2); }

    /** @param reach how far from the camera anybody will ask. Nothing is painted beyond it */
    void begin(int cameraX, int cameraZ, int reach) {
        reach = Math.clamp(reach, 16, SIZE / 2);
        low = SIZE / 2 - reach;
        high = Math.min(MASK, SIZE / 2 + reach);
        if (active) {
            Arrays.fill(white, 0);
            Arrays.fill(air, 0);
            active = false;
        }
        originX = cameraX - SIZE / 2;
        originZ = cameraZ - SIZE / 2;
    }

    private int index(int x, int z) {
        x -= originX;
        z -= originZ;
        return ((x | z) & ~MASK) == 0 ? x + z * SIZE : -1;
    }

    float foam(int x, int z) {
        int i = active ? index(x,z) : -1;
        return i < 0 ? 0 : white[i];
    }

    float wash(int x, int z) {
        int i = active ? index(x,z) : -1;
        return i < 0 ? 0 : air[i];
    }

    // Keep biome differences visible in the aerated water, even under the textured white edges.
    int tint(int rgb, int x, int z) {
        float a = wash(x,z);
        if (a == 0) return rgb;
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        return (r + (int)((176-r)*a)) << 16 | (g + (int)((247-g)*a)) << 8 | (b + (int)((239-b)*a));
    }

    private void dab(double x, double z, double radius, float foam, float tint) {
        int x0 = Math.max(low, (int)Math.ceil(x - originX - radius));
        int x1 = Math.min(high, (int)Math.floor(x - originX + radius));
        int z0 = Math.max(low, (int)Math.ceil(z - originZ - radius));
        int z1 = Math.min(high, (int)Math.floor(z - originZ + radius));
        if (x0 > x1 || z0 > z1) return;
        double inv = 1 / (radius * radius);
        for (int j = z0; j <= z1; j++) {
            double dz = j + originZ - z;
            for (int i = x0; i <= x1; i++) {
                double dx = i + originX - x;
                float f = (float)(1 - (dx*dx + dz*dz)*inv);
                if (f <= 0) continue;
                int k = i + j*SIZE;
                white[k] = Math.max(white[k], Math.min(1,foam*f*f));
                air[k] = Math.max(air[k], tint*f);
            }
        }
        active = true;
    }

    /** One block of the moving water: its foam, and how much light shines through where it stands high. */
    void cell(int x, int z, float foam, float glow) {
        x -= originX;
        z -= originZ;
        if (((x | z) & ~MASK) != 0) return;
        int k = x + z*SIZE;
        white[k] = Math.max(white[k], foam);
        air[k] = Math.max(air[k], Math.max(glow, .8f*foam));
        active = true;
    }

    void contact(double x, double z, float strength) {
        if (strength > .005f) dab(x,z,1.6,strength,.72f*strength);
    }

    /** A sample retains its outgoing normal when the vessel changes heading. */
    static final class Track {
        private static final int CAP = 128;
        private final double[] px = new double[CAP], pz = new double[CAP], nx = new double[CAP], nz = new double[CAP];
        private final double[] width = new double[CAP], velocity = new double[CAP], energy = new double[CAP];
        private final long[] birth = new long[CAP];
        private int count, head;
        private double lastX, lastZ, vx, vz;
        private long last = Long.MIN_VALUE;

        double velocityX() { return vx; }
        double velocityZ() { return vz; }

        float contactStrength() {
            return (float)Math.clamp((Math.sqrt(vx*vx+vz*vz)-.012)*18,0,1);
        }

        void move(long tick, double x, double z, double beam, double power) {
            if (tick == last || !Double.isFinite(x+z+beam+power)) return;
            double dx = x-lastX, dz = z-lastZ;
            boolean jump = tick != last+1 || dx*dx+dz*dz > 4;
            lastX = x;
            lastZ = z;
            last = tick;
            if (jump) { vx = vz = 0; return; }
            vx += (dx-vx)*.28;
            vz += (dz-vz)*.28;
            double speed = Math.sqrt(vx*vx+vz*vz);
            if (speed < .018) return;
            int prev = (head+CAP-1)%CAP;
            if (count > 0 && tick-birth[prev] < 10 && Math.hypot(x-px[prev],z-pz[prev]) < Math.min(.75,.32+.07*beam)) return;
            int i = head;
            head = (head+1)%CAP;
            count = Math.min(CAP,count+1);
            px[i] = x;
            pz[i] = z;
            nx[i] = -vz/speed;
            nz[i] = vx/speed;
            width[i] = Math.clamp(beam,.28,22);
            velocity[i] = speed;
            energy[i] = power * Math.min(1,(speed-.018)*18);
            birth[i] = tick;
        }

        boolean draw(TrailField field, long tick) {
            double lastCoreX = Double.POSITIVE_INFINITY, lastCoreZ = lastCoreX;
            for (int k = 0; k < count; k++) {
                int i = (head+CAP-1-k)%CAP;
                double age = tick-birth[i];
                if (age >= 700) { count = k; break; }
                double w = width[i], life = Math.min(700, 60 + 126*w + 160*velocity[i]);
                if (age >= life) continue;
                // Fade the oldest stamps before ring-buffer eviction, even on very fast ships.
                double t = Math.max(age/life, k/(double)CAP);
                float fade = (float)(energy[i]*(1-t*t)*(1-t*t));
                // An old cross-section stays on the original course; never rotate it with the ship.
                double run = age*velocity[i];
                double spread = w + Math.max(0,run-w*.85)*(.235-.045*t);
                double radius = 1.10 + Math.min(w,6)*.14 + t*1.45;
                double x = px[i], z = pz[i];
                // Broken crests on the two shoulders, softer aerated turbulence down the middle.
                double phase = x*.79 + z*1.13 + age*.055;
                double ripple = Math.sin(phase);
                for (int side = -1; side <= 1; side+=2) {
                    double offset = side*spread + ripple*(.24+.35*t);
                    float strength = fade*(float)(.87+.12*Math.sin(phase*1.9+side*2)+.09*side*ripple);
                    field.dab(x+nx[i]*offset,z+nz[i]*offset,radius,strength,.84f*strength);
                }
                double core = Math.min(8,1.3+w*.96+run*.12);
                // Broad overlapping disks only need one stamp every fraction of a radius.
                double dx = x-lastCoreX, dz = z-lastCoreZ;
                if (dx*dx+dz*dz > core*core*.12) {
                    field.dab(x,z,core,fade*(float)(.135+.065*ripple),fade*.53f);
                    lastCoreX = x;
                    lastCoreZ = z;
                }
            }
            return count > 0 || tick == last;
        }
    }
}
