package com.toin.piratesableseas.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class AnchorSoundProgressTest {
    @Test void fractionalTravelAndPausesProduceExactlyOneClickPerBlock() {
        AnchorSoundProgress progress = new AnchorSoundProgress();
        double length = 20.0;
        int clicks = 0;
        for (int i = 0; i < 100; i++) {
            clicks += progress.reel(length, length - 0.02);
            length -= 0.02;
            assertEquals(0, progress.reel(length, length));
        }
        assertEquals(2, clicks);
    }

    @Test void fastReelRetainsRemainderAndNewDropResetsIt() {
        AnchorSoundProgress progress = new AnchorSoundProgress();
        assertEquals(3, progress.reel(10.0, 6.6));
        assertEquals(1, progress.reel(6.6, 6.0));
        assertEquals(0, progress.reel(6.0, 5.5));
        progress.reset();
        assertEquals(0, progress.reel(12.0, 11.5));
    }
}
