package com.toin.piratesableseas.ocean;

import com.toin.piratesableseas.network.LakeEnclosureSyncPayload;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for LakeEnclosureSyncPayload, OceanEnvironment lake caches, and macro enclosure bilinear interpolation.
 */
public class LakeEnclosureSyncTest {

    @BeforeEach
    public void setup() {
        OceanEnvironment.clearCache();
    }

    @Test
    @DisplayName("Client lake cache default value is 1.0f for uncached chunks")
    public void testDefaultClientLakeAmplitude() {
        assertEquals(1.0f, OceanEnvironment.getClientLakeAmplitude(0, 0), 1e-6f);
        assertEquals(1.0f, OceanEnvironment.getClientLakeAmplitude(100, -50), 1e-6f);
    }

    @Test
    @DisplayName("putClientLakeEnclosures updates client cache and quantizes accurately")
    public void testPutClientLakeEnclosures() {
        long key1 = ChunkPos.asLong(5, 10);
        long key2 = ChunkPos.asLong(-3, 8);
        long[] keys = new long[]{key1, key2};

        // 0.05f (lake) and 0.50f (strait)
        byte b1 = EnclosureMath.factorToByte(0.05f);
        byte b2 = EnclosureMath.factorToByte(0.50f);
        byte[] amps = new byte[]{b1, b2};

        OceanEnvironment.putClientLakeEnclosures(keys, amps);

        assertEquals(0.05f, OceanEnvironment.getClientLakeAmplitude(5, 10), 0.005f);
        assertEquals(0.50f, OceanEnvironment.getClientLakeAmplitude(-3, 8), 0.005f);
        // Uncached chunk remains 1.0f
        assertEquals(1.0f, OceanEnvironment.getClientLakeAmplitude(0, 0), 1e-6f);
    }

    @Test
    @DisplayName("Macro enclosure factor bilinearly interpolates across 4 chunk centers")
    public void testMacroEnclosureInterpolation() {
        // Chunks (0,0), (1,0), (0,1), (1,1)
        // Chunk centers: (8, 8), (24, 8), (8, 24), (24, 24)
        long k00 = ChunkPos.asLong(0, 0);
        long k10 = ChunkPos.asLong(1, 0);
        long k01 = ChunkPos.asLong(0, 1);
        long k11 = ChunkPos.asLong(1, 1);

        long[] keys = new long[]{k00, k10, k01, k11};
        // All enclosed lake (0.05f)
        byte bLake = EnclosureMath.factorToByte(0.05f);
        byte[] amps = new byte[]{bLake, bLake, bLake, bLake};
        OceanEnvironment.putClientLakeEnclosures(keys, amps);

        // At center of (0,0) -> (8, 8)
        float factorCenter = OceanEnvironment.getMacroEnclosureFactor(null, 8.0, 8.0);
        assertEquals(0.05f, factorCenter, 0.005f);

        // Halfway between (8, 8) and (24, 24) -> (16, 16)
        float factorMid = OceanEnvironment.getMacroEnclosureFactor(null, 16.0, 16.0);
        assertEquals(0.05f, factorMid, 0.005f);

        // Heterogeneous: k00=0.0f, k10=1.0f, k01=0.0f, k11=1.0f
        byte[] mixedAmps = new byte[]{
                EnclosureMath.factorToByte(0.0f),
                EnclosureMath.factorToByte(1.0f),
                EnclosureMath.factorToByte(0.0f),
                EnclosureMath.factorToByte(1.0f)
        };
        OceanEnvironment.putClientLakeEnclosures(keys, mixedAmps);

        // At (16, 8): halfway in X (tx=0.5), at z=8 (tz=0)
        float factorHalfX = OceanEnvironment.getMacroEnclosureFactor(null, 16.0, 8.0);
        assertEquals(0.50f, factorHalfX, 0.005f);
    }

    @Test
    @DisplayName("clearCache resets client lake cache back to default 1.0f")
    public void testClearCacheResetsLakeCache() {
        long key = ChunkPos.asLong(1, 1);
        OceanEnvironment.putClientLakeEnclosures(
                new long[]{key},
                new byte[]{EnclosureMath.factorToByte(0.05f)}
        );
        assertEquals(0.05f, OceanEnvironment.getClientLakeAmplitude(1, 1), 0.005f);

        OceanEnvironment.clearCache();
        assertEquals(1.0f, OceanEnvironment.getClientLakeAmplitude(1, 1), 1e-6f);
    }

    @Test
    @DisplayName("LakeEnclosureSyncPayload record holds chunk keys and byte amplitudes")
    public void testPayloadStructure() {
        long[] keys = new long[]{10L, 20L};
        byte[] amps = new byte[]{(byte) 12, (byte) 200};
        LakeEnclosureSyncPayload payload = new LakeEnclosureSyncPayload(keys, amps);

        assertArrayEquals(keys, payload.chunkKeys());
        assertArrayEquals(amps, payload.amplitudes());
        assertNotNull(payload.type());
        assertEquals("sableseas:lake_enclosure_sync", payload.type().id().toString());
    }
}
