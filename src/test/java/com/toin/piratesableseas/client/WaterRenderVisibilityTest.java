package com.toin.piratesableseas.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterRenderVisibilityTest {
    @Test
    void rejectsWaterBehindOpaqueTerrainAndKeepsAnOpening() {
        Vec3 eye = new Vec3(0.5, 66.5, 0.5);
        AABB water = new AABB(-8, 62, -48, 8, 66, -32);

        assertTrue(WaterRenderVisibility.occluded(eye, water, (x, y, z) -> z == -7 && y < 67));
        assertFalse(WaterRenderVisibility.occluded(eye, water, (x, y, z) -> z == -7 && y < 65));
        assertFalse(WaterRenderVisibility.occluded(eye, water, (x, y, z) -> z == -7 && !(x == 0 && y == 66)));
        assertFalse(WaterRenderVisibility.occluded(eye, water, (x, y, z) -> z < -48));
    }

    @Test
    void handlesNegativeCoordinatesRotationsAndOverheadViews() {
        Vec3 eye = new Vec3(-0.5, 66.5, -0.5);
        AABB east = new AABB(32, 62, -8, 48, 66, 8);
        AABB west = new AABB(-48, 62, -8, -32, 66, 8);
        assertTrue(WaterRenderVisibility.occluded(eye, east, (x, y, z) -> x == 6));
        assertTrue(WaterRenderVisibility.occluded(eye, west, (x, y, z) -> x == -8));
        AABB below = new AABB(-4, 48, -4, 4, 52, 4);
        assertTrue(WaterRenderVisibility.occluded(eye, below, (x, y, z) -> y == 63));
        assertFalse(WaterRenderVisibility.occluded(eye, below, (x, y, z) -> y == 63 && x > 0));
        assertFalse(WaterRenderVisibility.occluded(eye, new AABB(-1, 66, -1, 1, 67, 1), (x, y, z) -> true));
    }
}
