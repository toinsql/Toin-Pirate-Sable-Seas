package com.toin.piratesableseas.hull;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BreachMathTest {
    @Test void weakImpactsDoNotPunctureAndMetalNeedsMoreForceThanWood() {
        assertFalse(BreachMath.punctures(2, 3, 1, 1));
        assertTrue(BreachMath.punctures(2, 3, 12, 1));
        assertFalse(BreachMath.punctures(5, 6, 12, 1));
        assertTrue(BreachMath.punctures(5, 6, 25, 1));
        assertFalse(BreachMath.punctures(-1, 1, 1000, 10));
    }
    @Test void projectileKindMattersAndInvalidInputsDoNotMakeDamage() {
        assertFalse(BreachMath.punctures(2, 3, 40, 0.025));
        assertTrue(BreachMath.punctures(2, 3, 40, 0.35));
        assertFalse(BreachMath.punctures(2, 3, Double.NaN, 1));
    }
    @Test void repairingOneFaceSealsTheHoleButDoesNotPutAPlankOnTheOtherFace() {
        assertTrue(BreachMath.leaks(0, 2, 3));
        int inside = BreachMath.patch(0, 3);
        assertFalse(BreachMath.leaks(inside, 2, 3));
        assertTrue(BreachMath.patched(inside, 3)); assertFalse(BreachMath.patched(inside, 2));
        int both = BreachMath.patch(inside, 2);
        assertTrue(BreachMath.patched(both, 2)); assertTrue(BreachMath.patched(both, 3));
    }
    @Test void dryWavesAddNothingAndHighHeadsCannotCreateUnboundedWater() {
        assertEquals(0, BreachMath.inflow(-1, 0.3));
        assertTrue(BreachMath.inflow(2, 0.3) > 0);
        assertEquals(BreachMath.inflow(4, 0.3), BreachMath.inflow(1000, 0.3));
    }
    @Test void aRamOpensAPlankThatAPlainCollisionLeavesWholeAndAFenderHoldsIt() {
        assertFalse(BreachMath.punctures(2, 3, 3, 1));
        assertTrue(BreachMath.punctures(2, 3, 3, BreachMath.RAM));
        assertFalse(BreachMath.punctures(2, 3, 3, BreachMath.RAM * BreachMath.FENDER));
        assertTrue(BreachMath.punctures(2, 3, 12, BreachMath.RAM * BreachMath.FENDER));
    }
}
