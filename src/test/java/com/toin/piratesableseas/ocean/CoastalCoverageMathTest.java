package com.toin.piratesableseas.ocean;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CoastalCoverageMathTest {
    @Test
    void missingAreaCannotHideANearerShore() {
        assertTrue(CoastalCoverageMath.missingCouldBeCloser(0.5, 0.5, 20, new int[]{1}, new int[]{0}, 1));
        assertFalse(CoastalCoverageMath.missingCouldBeCloser(0.5, 0.5, 10, new int[]{1}, new int[]{0}, 1));
        assertTrue(CoastalCoverageMath.missingCouldBeCloser(-0.5, -0.5, 1, new int[]{0}, new int[]{-1}, 1));
        assertFalse(CoastalCoverageMath.missingCouldBeCloser(0.5, 0.5, 52, new int[]{4}, new int[]{0}, 1));
        assertFalse(CoastalCoverageMath.missingCouldBeCloser(0.5, 0.5, 10, new int[0], new int[0], 0));
    }
}
