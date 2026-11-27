package com.toin.piratesableseas.client;

import com.toin.piratesableseas.flood.WaveImpactMath;
import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Directed horizontal rim edges. Shared endpoints let one impact turn a corner at the bow. */
final class RimSprayBands {
    static final double SPLASH_SCALE = 2.0;
    private record End(double x, double y, double z) {}
    static final class Face {
        final Rim rim;
        Face before, after;
        int uvBlock;
        double uvStep;
        double head, closing, height, previousHeight, wetness, previousWetness, weight, lipDistance;
        WaveImpactMath.Overflow overflow;
        RimRunoff runoff;
        boolean emit, wasStriking;
        Face(Rim rim) { this.rim = rim; }
    }

    final List<Face> faces = new ArrayList<>();
    final List<Rim> rims;
    private Face peak;
    private long pulseTick;
    private double force;
    private int dryTicks = 4;

    RimSprayBands(List<Rim> rims) {
        this.rims = rims;
        var starts = new HashMap<End, List<Face>>();
        for (var rim : rims) {
            var face = new Face(rim);
            faces.add(face);
            starts.computeIfAbsent(end(rim, -0.5), ignored -> new ArrayList<>(1)).add(face);
        }
        for (var f : faces) {
            var choices = starts.get(end(f.rim, 0.5));
            if (choices == null) continue;
            for (var next : choices) {
                // At a diagonal contact follow the same solid cell around its own corner.
                if (choices.size() > 1 && (f.rim.x() - 0.5 * f.rim.dx() != next.rim.x() - 0.5 * next.rim.dx()
                        || f.rim.z() - 0.5 * f.rim.dz() != next.rim.z() - 0.5 * next.rim.dz())) continue;
                if (next.before != null) continue;
                f.after = next;
                next.before = f;
                break;
            }
        }
        for (var f : faces) if (f.before == null) assignUvs(f);
        for (var f : faces) if (f.uvBlock == 0) assignUvs(f);
    }

    private static End end(Rim r, double t) {
        return new End(r.x() + t * r.dz(), r.y(), r.z() - t * r.dx());
    }

    private static void assignUvs(Face first) {
        int n = 1;
        for (Face f = first; f != null && f.uvBlock == 0; f = f.after) f.uvBlock = n++;
        int length = n - 1;
        double step = Math.max(1, Math.round(length / 4.0)) / (double) length;
        for (Face f = first; f != null && f.uvStep == 0; f = f.after) f.uvStep = step;
    }

    void update(long tick, boolean submerged) {
        Face strongest = null;
        Face newStrike = null;
        double best = 0;
        double bestNew = 0;
        for (var f : faces) {
            f.previousHeight = f.height;
            f.previousWetness = f.wetness;
            f.emit = false;
            double score = submerged ? 0 : f.closing * Math.sqrt(Math.min(3, f.head));
            if (score > best) {
                best = score;
                strongest = f;
            }
            if (!f.wasStriking && score > bestNew) {
                bestNew = score;
                newStrike = f;
            }
            f.wasStriking = score > 0;
        }
        long age = peak == null ? 30 : Math.max(0, tick - pulseTick);
        boolean ready = peak == null || (age >= 30 && (dryTicks >= 4 || newStrike != null));
        if (strongest != null && ready) {
            // The next crest can strike a different face while the previous one is still wet.
            if (peak != null && dryTicks < 4) {
                strongest = newStrike;
                best = bestNew;
            }
            peak = strongest;
            pulseTick = tick;
            age = 0;
            force = best / (best + 3);
            for (var f : faces) f.weight = 0;
            peak.weight = 1;
            Face left = peak.before, right = peak.after;
            for (int i = 1; i <= 3 * SPLASH_SCALE; i++) {
                double distance = i / SPLASH_SCALE;
                double weight = Math.exp(-0.48 * distance * distance);
                if (left != null && left.closing > 0) {
                    left.weight = Math.max(weight, left.weight);
                    left = left.before;
                }
                if (right != null && right.closing > 0) {
                    right.weight = Math.max(weight, right.weight);
                    right = right.after;
                }
            }
            peak.emit = peak.closing >= 1;
        }
        dryTicks = submerged || peak == null || peak.head <= 0.01 || peak.closing == 0 ? Math.min(4, dryTicks + 1) : 0;
        double decay = Math.max(0, (30 - age) / 29.0);
        double envelope = age == 0 ? 0.8 : decay * decay;
        for (var f : faces) {
            f.height = (0.55 + 2.7 * force) * f.weight * envelope;
            f.wetness = Math.sqrt(f.weight) * envelope;
        }
    }

    double age(long tick, float partial) { return (tick - pulseTick + partial) / 20; }
}
