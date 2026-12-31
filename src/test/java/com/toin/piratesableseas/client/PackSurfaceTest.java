package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PackSurfaceTest {
    @Test void guardsOnlyKnownWaterVertices() {
        String path = "/world0/gbuffers_water.vsh";
        for (String source : new String[]{
                "#define gTERRAIN\nvoid main() {\n#ifdef waterVertexWavesEnabled\nif (mc_Entity.x == 10001) pos.y += waterVertexWaves(worldPos, 0.55);\n#endif\n}",
                "#define GBUFFERS_WATER\nvoid main() {\n#ifdef WAVING_WATER_VERTEX\nDoWave(position.xyz, mat);\n#endif\n}"}) {
            String patched = PackSurface.patch(path, source);
            assertTrue(patched.contains("sableseasSurfacePass != 2 && sableseasSurfacePass != 3"));
            assertEquals(patched, PackSurface.patch(path, patched));
            assertEquals(source, PackSurface.patch("/world0/shadow.vsh", source));
            assertEquals(source + source, PackSurface.patch(path, source + source));
        }
    }
}
