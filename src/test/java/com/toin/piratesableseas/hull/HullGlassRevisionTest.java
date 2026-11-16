package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullGlassRevisionTest {
    @Test void editsInvalidateOnlyTheirPlotAndOrdinaryReadsKeepTheRevision() {
        Object first = new Object(), second = new Object();
        long secondBefore = HullGlassRevision.get(second);
        HullGlassRevision.changed(first);
        long firstEdit = HullGlassRevision.get(first);
        assertTrue(firstEdit > 0);
        assertEquals(firstEdit, HullGlassRevision.get(first));
        assertEquals(secondBefore, HullGlassRevision.get(second));
        HullGlassRevision.changed(first);
        assertTrue(HullGlassRevision.get(first) > firstEdit);
        assertEquals(secondBefore, HullGlassRevision.get(second));
    }
}
