package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import java.lang.reflect.Array;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullViewMaskTest {
    @Test void visibleWallTopsAreProtectedWithoutACutBeyondTheirScreenSilhouette() throws Exception {
        var hulls = hulls(new double[]{0, 0, 0, 0, 0, 0, 1, 1, 1, 1});
        HullSurfaceMask mask = new HullSurfaceMask(); mask.viewpoint(-6, 12, 3.5);
        mask.sample(hulls, -1.15, -1.10, 3.49, 3.51, 6, 6, 6, 6);
        assertTrue(mask.isEmpty(), "The wall top must remain visible below a high foreground crest");
        mask.sample(hulls, -2, -1.8, 3.49, 3.51, 6, 6, 6, 6);
        assertTrue(mask.isFull(), "Exterior water outside the projected wall must remain intact");
    }

    @Test void foregroundCrestOutsideTheHullSphereIsClippedThroughTheCompleteRenderPath() throws Exception {
        for (double offset : new double[]{0, 29_999_000}) for (double yaw : new double[]{0, 0.7}) {
            double[] pose = {offset, 60, offset, 0, Math.sin(yaw / 2), 0, Math.cos(yaw / 2), 1, 1, 1};
            var hulls = hulls(pose);
            double[] eye = new double[3], wave = new double[3];
            world(pose, -80, 40, -80, eye);
            double t = 10.0 / 36;
            world(pose, -80 + 83.5 * t, 30, -80 + 83.5 * t, wave);
            HullSurfaceMask mask = new HullSurfaceMask();
            mask.sample(hulls, wave[0] - 0.01, wave[0] + 0.01, wave[2] - 0.01, wave[2] + 0.01,
                    (float) wave[1], (float) wave[1], (float) wave[1], (float) wave[1]);
            assertTrue(mask.isFull()); // Outside the original finite/world column mask.
            mask.viewpoint(eye[0], eye[1], eye[2]);
            mask.sample(hulls, wave[0] - 0.01, wave[0] + 0.01, wave[2] - 0.01, wave[2] + 0.01,
                    (float) wave[1], (float) wave[1], (float) wave[1], (float) wave[1]);
            assertTrue(mask.isEmpty(), "Projected foreground contact was rejected by the world broad phase");
            mask.includeRaisedSurface(0.03);
            assertTrue(mask.isEmpty(), "Raised foam must use the same projected mask");
        }
    }

    @Test void aCrestBehindTheVisibleRoomKeepsItsWaterAndNormalOcclusionBelowStillWorks() throws Exception {
        var hulls = hulls(new double[]{0, 0, 0, 0, 0, 0, 1, 1, 1, 1});
        HullSurfaceMask mask = new HullSurfaceMask();
        mask.viewpoint(-6, 12, -6);
        mask.sample(hulls, 4, 5, 4, 5, 6, 6, 6, 6);
        assertTrue(mask.isFull());
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isFull());
        mask.sample(hulls, 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty());
    }

    private static HullInteriorQuery.RenderHulls hulls(double[] pose) throws Exception {
        var map = HullInteriorMap.computeStructural((x, y, z) -> x >= 0 && x <= 6 && z >= 0 && z <= 6
                && (y == 0 || (y >= 1 && y <= 3 && (x == 0 || x == 6 || z == 0 || z == 6))),
                0, 0, 0, 6, 4, 6, 0, Map.of(), null);
        var factory = HullInteriorQuery.class.getDeclaredMethod("candidate", Object.class,
                HullInteriorMap.class, HullInteriorMap.class, String.class, double[].class);
        factory.setAccessible(true);
        Object candidate = factory.invoke(null, null, map, map, "test", pose);
        Object candidates = Array.newInstance(factory.getReturnType(), 1);
        Array.set(candidates, 0, candidate);
        var constructor = HullInteriorQuery.RenderHulls.class.getDeclaredConstructor(candidates.getClass());
        constructor.setAccessible(true);
        return constructor.newInstance(candidates);
    }

    private static void world(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x, y, z, p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
}
