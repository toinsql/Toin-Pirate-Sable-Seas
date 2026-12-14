package com.toin.piratesableseas.client;

import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanSamplingWorker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NearWavePrepassTest {
    @Test
    void predictionOnlySelectsWorkAndMissingColumnsUseCurrentSpectrum() {
        var pass = new NearWavePrepass(4);
        boolean[] wet = {true, false, true, true};
        float[] activity = {1, 0, 0, 1};
        float[] shore = {0, 0, 1, 0};
        float[] y = new float[4], foam = new float[4];
        int count = GerstnerOcean.getActiveOctaveCount();
        pass.start(-17, 2, 2, 10.25, wet, activity);
        wet[1] = true;
        wet[3] = false;
        activity[1] = 1;
        OceanSamplingWorker.prefetch(() -> {}).join();
        assertFalse(pass.copyIfReady(-17, 2, 2, 10.26, count, wet, activity, shore, y, foam));
        assertFalse(pass.copyIfReady(-1, 2, 2, 10.25, count, wet, activity, shore, y, foam));
        assertFalse(pass.copyIfReady(-17, 2, 2, 10.25, count + 1, wet, activity, shore, y, foam));
        assertTrue(pass.copyIfReady(-17, 2, 2, 10.25, count, wet, activity, shore, y, foam));
        var sample = new GerstnerOcean.MeshSample();
        for (int i = 0; i < 3; i++) {
            GerstnerOcean.sampleNearMesh(-17 + i / 2, 2 + i % 2, 10.25, count, new double[2], sample);
            assertEquals(sample.height(), y[i]);
            assertEquals(sample.crestFoam(), foam[i]);
        }
        assertEquals(0, y[3]);
    }
}
