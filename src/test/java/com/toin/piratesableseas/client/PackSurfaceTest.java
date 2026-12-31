package com.toin.piratesableseas.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PackSurfaceTest {
    @Test void neutralSpecularWhenGlossIsOff() {
        String path = "/world0/gbuffers_entities.fsh";
        String code = "vec3 computeRealLight(vec3 material){vec3 spec_energy; if(luma(material) > 0.0) spec_energy = material; return material*(1.0 + spec_energy);}";
        String fixed = PackSurface.patch(path, code);
        assertTrue(fixed.contains("vec3 spec_energy = vec3(0.0);"));
        assertEquals(fixed, PackSurface.patch(path, fixed));
        assertEquals("vec3 spec_energy;", PackSurface.patch(path, "vec3 spec_energy;"));
    }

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
