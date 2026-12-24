package com.toin.piratesableseas.client;

import net.minecraft.world.level.block.Blocks;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * High-performance reflection bridge for Iris Shaderpack water detection.
 * <p>
 * Tags wave quads with blockId == 11102 (minecraft:water) and renderType == 1 (fluid),
 * allowing SuperDuperVanilla, Complementary, BSL, and other shaderpacks to detect
 * the dynamic waves as genuine water geometry with full PBR screen-space reflections (SSR),
 * normal maps, specular highlights, and water depth absorption.
 * <p>
 * Zero overhead and crash-safe when Iris is not installed.
 */
public final class IrisCompat {

    private static boolean initialized = false;
    private static boolean irisPresent = false;
    private static Class<?> blockSensitiveClass = null;
    private static Method beginBlockMethod = null;
    private static Method endBlockMethod = null;
    private static Field isRenderingLevelField = null;

    private static boolean cachedShaderPack = false;
    private static long lastShaderCheckTick = -1;
    private static int cachedWaterBlockId = 11102;
    private static long lastBlockIdCheckTick = -1;

    private IrisCompat() {}

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
        try {
            blockSensitiveClass = Class.forName("net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder");
            beginBlockMethod = blockSensitiveClass.getMethod("beginBlock", int.class, byte.class, byte.class, int.class, int.class, int.class);
            endBlockMethod = blockSensitiveClass.getMethod("endBlock");
            beginBlockMethod.setAccessible(true);
            endBlockMethod.setAccessible(true);

            try {
                Class<?> immediateStateClass = Class.forName("net.irisshaders.iris.vertices.ImmediateState");
                isRenderingLevelField = immediateStateClass.getField("isRenderingLevel");
                isRenderingLevelField.setAccessible(true);
            } catch (Throwable ignored) {
                isRenderingLevelField = null;
            }

            irisPresent = true;
        } catch (Throwable t) {
            irisPresent = false;
            blockSensitiveClass = null;
            beginBlockMethod = null;
            endBlockMethod = null;
            isRenderingLevelField = null;
        }
    }

    public static boolean isIrisPresent() {
        if (!initialized) init();
        return irisPresent;
    }

    public static boolean isShaderPackActive(long gameTime) {
        if (!isIrisPresent()) return false;
        if (lastShaderCheckTick < 0 || gameTime < lastShaderCheckTick || gameTime - lastShaderCheckTick > 40) {
            lastShaderCheckTick = gameTime;
            try {
                Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object instance = irisApiClass.getMethod("getInstance").invoke(null);
                cachedShaderPack = (Boolean) irisApiClass.getMethod("isShaderPackInUse").invoke(instance);
            } catch (Throwable t) {
                cachedShaderPack = false;
            }
        }
        return cachedShaderPack;
    }

    private static java.lang.invoke.MethodHandle shadowPass;
    private static boolean shadowPassResolved;

    /** True while Iris draws the scene from the sun. */
    public static boolean isShadowPass() {
        if (!shadowPassResolved) {
            shadowPassResolved = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object instance = api.getMethod("getInstance").invoke(null);
                shadowPass = java.lang.invoke.MethodHandles.publicLookup()
                        .unreflect(api.getMethod("isRenderingShadowPass")).bindTo(instance);
            } catch (Throwable ignored) {}
        }
        if (shadowPass == null) return false;
        try { return (boolean) shadowPass.invoke(); } catch (Throwable ignored) { return false; }
    }

    public static void invalidateShaderPackCache() {
        lastShaderCheckTick = lastBlockIdCheckTick = -1;
        cachedWaterBlockId = 11102;
        cachedShaderPack = false;
    }

    /**
     * Unwraps a VertexConsumer / BufferBuilder to find the underlying object implementing BlockSensitiveBufferBuilder.
     */
    public static Object findBlockSensitiveBuilder(Object consumer) {
        if (!isIrisPresent() || consumer == null) return null;
        if (blockSensitiveClass.isInstance(consumer)) {
            return consumer;
        }

        // Search delegating fields if wrapped by other mods
        try {
            Class<?> clazz = consumer.getClass();
            while (clazz != null && clazz != Object.class) {
                for (Field field : clazz.getDeclaredFields()) {
                    field.setAccessible(true);
                    Object inner = field.get(consumer);
                    if (inner != null && inner != consumer) {
                        if (blockSensitiveClass.isInstance(inner)) {
                            return inner;
                        }
                        if ("delegate".equalsIgnoreCase(field.getName()) || "consumer".equalsIgnoreCase(field.getName())) {
                            Object found = findBlockSensitiveBuilder(inner);
                            if (found != null) return found;
                        }
                    }
                }
                clazz = clazz.getSuperclass();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Queries the active shaderpack's water block ID from Iris WorldRenderingSettings,
     * defaulting to 11102 (standard Iris/OptiFine water ID in SuperDuperVanilla, etc.).
     */
    public static int getWaterBlockId(long gameTime) {
        if (!isIrisPresent()) return 11102;
        if (lastBlockIdCheckTick < 0 || gameTime < lastBlockIdCheckTick || gameTime - lastBlockIdCheckTick > 40) {
            lastBlockIdCheckTick = gameTime;
            try {
                Class<?> wrsClass = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
                Object instance = wrsClass.getField("INSTANCE").get(null);
                if (instance != null) {
                    Method m = wrsClass.getMethod("getBlockStateIds");
                    Object mapObj = m.invoke(instance);
                    if (mapObj instanceof Map<?, ?> map) {
                        Object val = map.get(Blocks.WATER.defaultBlockState());
                        if (val instanceof Number num && num.intValue() > 0) {
                            cachedWaterBlockId = num.intValue();
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return cachedWaterBlockId;
    }

    /**
     * Tags upcoming quad vertices as water geometry for Iris shaderpacks.
     *
     * @param builder      the BlockSensitiveBufferBuilder instance
     * @param waterBlockId shaderpack block ID for water (e.g. 11102)
     * @param localX       local block X coordinate
     * @param localY       local block Y coordinate
     * @param localZ       local block Z coordinate
     */
    public static void beginWaterBlock(Object builder, int waterBlockId, int localX, int localY, int localZ) {
        if (beginBlockMethod == null || builder == null) return;
        try {
            // renderType = 1 (FLUID_RENDER_TYPE), blockEmission = 0
            beginBlockMethod.invoke(builder, waterBlockId, (byte) 1, (byte) 0, localX, localY, localZ);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Clears block tagging after completing a quad.
     */
    public static void endWaterBlock(Object builder) {
        if (endBlockMethod == null || builder == null) return;
        try {
            endBlockMethod.invoke(builder);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Temporarily disables Iris's automatic face normal overwrite.
     * <p>
     * When ImmediateState.isRenderingLevel is true, Iris's MixinBufferBuilder flattens
     * the normals of every quad into a single flat geometric face normal, causing dynamic
     * wave meshes to appear as a checkered grid of 1x1 flat tiles under PBR shaders.
     * Setting this to false causes Iris to skip overwriting the vertex normals, preserving
     * the smooth continuous Gerstner wave normals across all vertices.
     *
     * @return the previous isRenderingLevel flag value
     */
    public static boolean disableFaceNormalOverwrite() {
        if (!isIrisPresent() || isRenderingLevelField == null) return false;
        try {
            boolean prev = isRenderingLevelField.getBoolean(null);
            if (prev) {
                isRenderingLevelField.setBoolean(null, false);
            }
            return prev;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Restores Iris's isRenderingLevel state to its previous value.
     *
     * @param prev the previous isRenderingLevel flag value returned by {@link #disableFaceNormalOverwrite()}
     */
    public static void restoreFaceNormalOverwrite(boolean prev) {
        if (!isIrisPresent() || isRenderingLevelField == null) return;
        try {
            isRenderingLevelField.setBoolean(null, prev);
        } catch (Throwable ignored) {
        }
    }
}
