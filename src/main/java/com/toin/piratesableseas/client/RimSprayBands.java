package com.toin.piratesableseas.client;

import com.toin.piratesableseas.flood.WaveImpactMath;
import com.toin.piratesableseas.hull.HullCrestMask.Rim;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** Directed horizontal rim edges. Shared endpoints let one impact turn a corner at the bow. */
final class RimSprayBands {
    private record End(double x, double y, double z) {}
    static final class Face {
        final Rim rim;
        Face before, after;
        int uvBlock;
        double uvStep;
        double head, closing, strength, height, previousHeight, wetness, previousWetness;
        long lastWet = Long.MIN_VALUE, lastDrop = -100, visited = Long.MIN_VALUE;
        boolean peak, emit;
        Face(Rim rim) { this.rim = rim; }
    }

    final List<Face> faces = new ArrayList<>();
    final List<Rim> rims;
    private final List<Face> run = new ArrayList<>();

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

    void update(long tick) {
        for (var f : faces) {
            f.previousHeight = f.height;
            f.previousWetness = f.wetness;
            f.emit = false;
            if (f.head > 0) {
                f.lastWet = tick;
            } else {
                f.peak = false;
                if (f.lastWet == Long.MIN_VALUE) continue;
                // Integrate the fade ratio so it reaches zero exactly at the end of the tail.
                double age = (tick - f.lastWet) / 20.0;
                double old = WaveImpactMath.splashScale(0.30 + Math.max(0, age - 0.05) * 0.8);
                double fade = old > 0 ? WaveImpactMath.splashScale(0.30 + age * 0.8) / old : 0;
                f.height *= fade;
                f.wetness *= fade;
            }
        }
        for (var f : faces) if (f.head > 0 && (f.before == null || f.before.head <= 0)) updateRun(f, tick);
        for (var f : faces) if (f.head > 0 && f.visited != tick) updateRun(f, tick);
    }

    private void updateRun(Face first, long tick) {
        run.clear();
        int peak = 0;
        double best = -1;
        long lastDrop = -100;
        for (Face f = first; f != null && f.head > 0 && f.visited != tick; f = f.after) {
            f.visited = tick;
            double score = Math.sqrt(Math.min(3, f.head)) * (0.3 + f.strength);
            if (f.peak) score *= 1.10; // Small wave ripples should not move the peak back and forth.
            if (score > best) { best = score; peak = run.size(); }
            lastDrop = Math.max(lastDrop, f.lastDrop);
            run.add(f);
        }
        boolean loop = run.getLast().after == first;
        for (int i = 0; i < run.size(); i++) {
            var f = run.get(i);
            f.peak = i == peak;
            double distance = Math.abs(i - peak);
            if (loop) distance = Math.min(distance, run.size() - distance);
            double reach = 0.8 + Math.min(2, run.size() * 0.16);
            double profile = Math.exp(-distance * distance / (reach * reach));
            double target = Math.min(1, f.head / 0.2) * (0.20 + (0.55 + 1.65 * best) * profile);
            f.height += (target - f.height) * 0.32;
            f.wetness += (Math.min(1, f.head / 0.25) - f.wetness) * 0.35;
        }
        var source = run.get(peak);
        if (source.closing >= 1 && tick - lastDrop >= 6) {
            source.emit = true;
            for (var f : run) f.lastDrop = tick;
        }
    }
}
