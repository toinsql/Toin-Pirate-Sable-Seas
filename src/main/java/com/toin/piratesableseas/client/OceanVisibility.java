package com.toin.piratesableseas.client;

import org.joml.FrustumIntersection;
import org.joml.Matrix4f;

/** Conservative bounds for the immediate water and foam draws. */
final class OceanVisibility {
    private final Matrix4f clip = new Matrix4f();
    private final FrustumIntersection frustum = new FrustumIntersection();
    private boolean enabled;

    void prepare(boolean deferred, Matrix4f projection, Matrix4f view, Matrix4f pose) {
        // A pack can displace vertices or change the view before the deferred draw.
        enabled = !deferred;
        if (enabled) frustum.set(clip.set(projection).mul(view).mul(pose));
    }

    boolean outside(double x, double z, int step, double camY, float[] y, int a, int b) {
        if (!enabled) return false;
        float low = Math.min(Math.min(y[a], y[a+1]), Math.min(y[b], y[b+1])) - (float) camY;
        float high = Math.max(Math.max(y[a], y[a+1]), Math.max(y[b], y[b+1])) - (float) camY;
        // At 512 blocks on both axes, even the highest raised foam layer is below +0.4.
        // Keep extra room for roundoff at the edge of the view.
        return !frustum.testAab((float) x - 0.25f, low - 0.25f, (float) z - 0.25f,
                (float) x + step + 0.25f, high + 1f, (float) z + step + 0.25f);
    }
}
