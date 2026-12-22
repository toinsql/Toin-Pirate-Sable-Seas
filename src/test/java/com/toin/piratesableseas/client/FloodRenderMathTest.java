package com.toin.piratesableseas.client;

import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FloodRenderMathTest {
    @Test void staysOnNativeHullWithLargePivotAndChangingOrientation() {
        int minX = 24000000, minY = 60, minZ = -24000000;
        double px = minX + 3.25, py = 62.5, pz = minZ + 4.75;
        for (int frame = 0; frame < 100; frame++) {
            Quaterniond q = new Quaterniond().rotationXYZ(frame * 0.001, frame * 0.03, -frame * 0.002);
            Matrix4f nativeTransform = new Matrix4f().translation(5, -3, 8).rotate(new Quaternionf(q)).scale(1.1f, 1, 0.9f);
            Matrix4f original = new Matrix4f(nativeTransform);
            Matrix4f water = FloodRenderMath.anchored(nativeTransform, minX, minY, minZ, px, py, pz);
            assertEquals(original, nativeTransform);
            Vector3f actual = water.transformPosition(2.5f, 0.25f, 1.5f, new Vector3f());
            Vector3d expected = q.transform(new Vector3d((minX + 2.5 - px) * 1.1, minY + 0.25 - py,
                    (minZ + 1.5 - pz) * 0.9)).add(5, -3, 8);
            assertEquals(expected.x, actual.x, 0.00001);
            assertEquals(expected.y, actual.y, 0.00001);
            assertEquals(expected.z, actual.z, 0.00001);
        }
    }
}
