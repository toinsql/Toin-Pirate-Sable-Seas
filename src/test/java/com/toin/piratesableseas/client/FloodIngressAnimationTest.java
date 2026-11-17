package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FloodIngressAnimationTest {
    // Two adjacent patches, with the ocean contact on the left edge.
    private static final boolean[] CONTACTS = {true, false, false, true, false, false};

    @Test void oneFrameContactGapDoesNotEraseTheReceivingWaterOrSwitchItsSprite() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new float[]{1, 0.5f, 0, 1, 0.5f, 0}, new boolean[]{true, true}, CONTACTS, new float[2], 0);
        float[] next = new float[6];
        boolean[] cells = new boolean[2];
        animation.apply(next, cells, new boolean[6], new float[2], 1.0 / 3);
        assertTrue(next[1] > 0.35f);
        assertTrue(cells[0] && cells[1]);
        assertEquals(0, next[0]); // Never hold a source above the current wave.
        assertEquals(0, next[3]);
    }

    @Test void sourceFollowsCurrentWaveImmediatelyWhileInteriorRunsDown() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new float[]{1, 0.5f, 0, 1, 0.5f, 0}, new boolean[]{true, true}, CONTACTS, new float[2], 0);
        float[] next = {0.2f, 0.1f, 0, 0.3f, 0.1f, 0};
        animation.apply(next, new boolean[]{true, true}, CONTACTS, new float[2], 1.0 / 3);
        assertEquals(0.2f, next[0]);
        assertEquals(0.3f, next[3]);
        assertTrue(next[1] > 0.1f && next[1] < 0.5f);
    }

    @Test void repeatedShortContactGapsDoNotToggleTheWholeFootprint() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new float[]{1, 0.5f, 0, 1, 0.5f, 0}, new boolean[]{true, true}, CONTACTS, new float[2], 0);
        for (int frame = 1; frame <= 120; frame++) {
            boolean wet = frame % 2 == 0;
            float[] vertices = wet ? new float[]{1, 0.5f, 0, 1, 0.5f, 0} : new float[6];
            boolean[] cells = {wet, wet};
            animation.apply(vertices, cells, wet ? CONTACTS : new boolean[6], new float[2], frame / 3.0);
            assertTrue(cells[0] && cells[1]);
            assertTrue(vertices[1] > 0.15f);
        }
    }

    @Test void runoffSettlesWithoutChangingStoredWaterAndDoesNotDependOnFrameRate() {
        assertEquals(decay(30), decay(120), 0.000001f);
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        float[] water = {0.2f, 0.2f}, before = water.clone();
        animation.apply(new float[]{1, 0.5f, 0, 1, 0.5f, 0}, new boolean[]{true, true}, CONTACTS, water, 0);
        float[] next = new float[6];
        boolean[] cells = new boolean[2];
        animation.apply(next, cells, new boolean[6], water, 8);
        assertFalse(cells[0] || cells[1]);
        assertEquals(0.18f, next[1], 0.001f);
        assertArrayEquals(before, water);
    }

    @Test void clearingOrReturningAfterALongGapDoesNotResurrectOldFlow() {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new float[]{1, 0.5f, 0, 1, 0.5f, 0}, new boolean[]{true, true}, CONTACTS, new float[2], 0);
        float[] next = new float[6];
        boolean[] cells = new boolean[2];
        animation.apply(next, cells, new boolean[6], new float[2], 11);
        assertArrayEquals(new float[6], next);
        assertFalse(cells[0] || cells[1]);
        animation.clear();
        animation.apply(next, cells, new boolean[6], new float[2], 0);
        assertArrayEquals(new float[6], next);
    }

    private static float decay(int fps) {
        FloodIngressAnimation animation = new FloodIngressAnimation(2, 1, 1);
        animation.apply(new float[]{1, 0.5f, 0, 1, 0.5f, 0}, new boolean[]{true, true}, CONTACTS, new float[2], 0);
        float[] next = null;
        for (int frame = 1; frame <= fps / 5; frame++) {
            next = new float[6];
            animation.apply(next, new boolean[2], new boolean[6], new float[2], frame * 20.0 / fps);
        }
        return next[1];
    }
}
