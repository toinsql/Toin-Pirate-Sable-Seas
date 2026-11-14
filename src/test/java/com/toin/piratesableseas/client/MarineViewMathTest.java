package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MarineViewMathTest {
    @Test void preservesHullCoordinatesAcrossByteBoundaries() {
        for (double value : new double[]{0, 0.5, 1, 63.999, 128, 255.9, 512}) {
            int encoded = MarineViewMath.encode(value, 512);
            int high = MarineViewMath.pack(encoded, encoded, encoded, true);
            int low = MarineViewMath.pack(encoded, encoded, encoded, false);
            for (int channel = 0; channel < 3; channel++) {
                int decoded = ((high >> (channel * 8)) & 255) * 256 + ((low >> (channel * 8)) & 255);
                assertEquals(value, MarineViewMath.decode(decoded, 512), 512.0 / 65535);
            }
        }
    }

    @Test void clampsEncodingToItsRepresentableRange() {
        assertEquals(0, MarineViewMath.encode(-1, 128));
        assertEquals(65535, MarineViewMath.encode(129, 128));
    }
}
