package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorMap;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.hull.HullTransformMath;
import java.lang.reflect.Array;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullViewMaskTest {
    @Test void ordinaryExteriorWaterInFrontOfAWallMustNeverBeErased() throws Exception {
        var mask = new HullSurfaceMask();
        mask.sample(hulls(identity()), -1.15, -1.10, 3.49, 3.51, 6, 6, 6, 6);
        assertTrue(mask.isFull(), "Camera projection must not erase ocean outside the physical hull");
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isFull());
    }
    @Test void aClosedRoofDoesNotProjectAHoleIntoTheOceanAboveIt() throws Exception {
        var mask = new HullSurfaceMask();
        mask.sample(hulls(identity(), true), 2.5, 3, 2.5, 3, 6, 6, 6, 6);
        assertTrue(mask.isFull(), "A roof already protects the interior; it must not cast an ocean cut");
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isFull());
        mask.sample(hulls(identity(), true), 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty(), "Normal finite occlusion remains inside the closed room");
    }
    @Test void openCompartmentsExcludeHighCrestsWhileTheirExteriorKeepsWater() throws Exception {
        var hulls = hulls(identity());
        var mask = new HullSurfaceMask();
        mask.sample(hulls, 2, 3, 2, 3, 6, 6, 6, 6);
        assertTrue(mask.isEmpty());
        mask.includeRaisedSurface(0.03);
        assertTrue(mask.isEmpty());
        mask.sample(hulls, -1, -0.5, 2, 3, 6, 6, 6, 6);
        assertTrue(mask.isFull());
        mask.sample(hulls, 2, 3, 2, 3, 2, 2, 2, 2);
        assertTrue(mask.isEmpty());
    }
    @Test void rotatedAndDistantShipsClipOnlyTheirPhysicalInterior() throws Exception {
        for (double offset : new double[]{0, 29_999_000}) for (double yaw : new double[]{0, 0.7}) {
            double[] pose = {offset, 60, offset, 0, Math.sin(yaw / 2), 0, Math.cos(yaw / 2), 1, 1, 1};
            var hulls = hulls(pose);
            var mask = new HullSurfaceMask();
            double[] point = new double[3];
            for (double x : new double[]{-1, 3.5}) {
                world(pose, x, 6, 3.5, point);
                mask.sample(hulls, point[0] - 0.01, point[0] + 0.01, point[2] - 0.01, point[2] + 0.01,
                        (float) point[1], (float) point[1], (float) point[1], (float) point[1]);
                assertEquals(x < 0, mask.isFull());
                assertEquals(x > 0, mask.isEmpty());
            }
        }
    }
    private static double[] identity() { return new double[]{0, 0, 0, 0, 0, 0, 1, 1, 1, 1}; }
    private static HullInteriorQuery.RenderHulls hulls(double[] pose) throws Exception { return hulls(pose, false); }
    private static HullInteriorQuery.RenderHulls hulls(double[] pose, boolean roof) throws Exception {
        var map = HullInteriorMap.computeStructural((x, y, z) -> x >= 0 && x <= 6 && z >= 0 && z <= 6
                && (y == 0 || (roof && y == 4) || (y >= 1 && y <= 3 && (x == 0 || x == 6 || z == 0 || z == 6))),
                0, 0, 0, 6, 5, 6, 0, Map.of(), null);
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
