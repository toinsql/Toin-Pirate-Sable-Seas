package com.toin.piratesableseas.client;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated test suite verifying Iris shaderpack compatibility:
 * - Safe fallback and zero-crash execution when Iris is not on the test classpath.
 * - Accurate default water block ID (11102 matching SuperDuperVanilla, Complementary, BSL).
 * - Exact method signature verification against the Iris NeoForge mod JAR.
 */
public class IrisCompatTest {

    @Test
    @DisplayName("IrisCompat safely handles environment when Iris is absent")
    public void testSafeFallbackWhenIrisAbsent() {
        assertDoesNotThrow(() -> {
            boolean present = IrisCompat.isIrisPresent();
            assertFalse(present, "Iris should not be on standard test classpath");

            Object builder = IrisCompat.findBlockSensitiveBuilder(null);
            assertNull(builder, "findBlockSensitiveBuilder(null) must return null");

            int waterId = IrisCompat.getWaterBlockId(100);
            assertEquals(11102, waterId, "Default water block ID must be 11102");

            boolean shaderActive = IrisCompat.isShaderPackActive(100);
            assertFalse(shaderActive, "Shader pack should not be active when Iris is absent");

            // Calling begin and end with null or dummy objects must be completely crash-safe
            IrisCompat.beginWaterBlock(null, 11102, 0, 63, 0);
            IrisCompat.endWaterBlock(null);

            boolean prev = IrisCompat.disableFaceNormalOverwrite();
            assertFalse(prev, "disableFaceNormalOverwrite must return false when Iris is absent");
            IrisCompat.restoreFaceNormalOverwrite(prev);
        });
    }

    @Test
    @DisplayName("Iris NeoForge JAR contains expected BlockSensitiveBufferBuilder and ImmediateState method signatures")
    public void testIrisJarSignatures() {
        File irisJar = new File("run/mods/iris-neoforge-1.8.14-beta.1+mc1.21.1.jar");
        if (!irisJar.exists()) {
            return; // Skip if run/mods jar is not present in local directory
        }

        assertDoesNotThrow(() -> {
            try (URLClassLoader loader = new URLClassLoader(new URL[]{irisJar.toURI().toURL()})) {
                Class<?> blockSensitiveClass = Class.forName("net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder", true, loader);
                assertNotNull(blockSensitiveClass);
                assertTrue(blockSensitiveClass.isInterface(), "BlockSensitiveBufferBuilder must be an interface");

                Method beginBlockMethod = blockSensitiveClass.getMethod(
                        "beginBlock", int.class, byte.class, byte.class, int.class, int.class, int.class
                );
                assertNotNull(beginBlockMethod, "beginBlock(int, byte, byte, int, int, int) must exist");
                assertEquals(void.class, beginBlockMethod.getReturnType());

                Method endBlockMethod = blockSensitiveClass.getMethod("endBlock");
                assertNotNull(endBlockMethod, "endBlock() must exist");
                assertEquals(void.class, endBlockMethod.getReturnType());

                Class<?> helperClass = Class.forName("net.irisshaders.iris.vertices.ExtendedDataHelper", true, loader);
                assertNotNull(helperClass);
                short fluidType = helperClass.getField("FLUID_RENDER_TYPE").getShort(null);
                assertEquals(1, fluidType, "FLUID_RENDER_TYPE constant in Iris must be 1");

                Class<?> immediateStateClass = Class.forName("net.irisshaders.iris.vertices.ImmediateState", true, loader);
                assertNotNull(immediateStateClass);
                java.lang.reflect.Field isRenderingLevelField = immediateStateClass.getField("isRenderingLevel");
                assertNotNull(isRenderingLevelField, "ImmediateState.isRenderingLevel must exist");
                assertEquals(boolean.class, isRenderingLevelField.getType(), "isRenderingLevel must be boolean");
                assertTrue(java.lang.reflect.Modifier.isStatic(isRenderingLevelField.getModifiers()), "isRenderingLevel must be static");
            }
        });
    }
}
