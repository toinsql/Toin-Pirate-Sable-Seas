package com.toin.piratesableseas.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Distant ocean haze: a ray/sea-plane background, then matching water absorption. */
final class OceanDistanceFog {
    private static ShaderInstance horizonShader;
    private static final Matrix4f inverseView = new Matrix4f();
    private static final BlockPos.MutableBlockPos samplePos = new BlockPos.MutableBlockPos();
    private static ClientLevel checkedLevel;
    private static long checkedTick;
    private static int checkedX, checkedZ, checkedSea;
    private static boolean waterNearby;
    private static float radius, horizonEnd, red, green, blue;
    private static float airRed, airGreen, airBlue;
    private OceanDistanceFog() {}

    static void registerShader(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath("sableseas", "ocean_horizon"), DefaultVertexFormat.POSITION),
                    loaded -> horizonShader = loaded);
        } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
    }

    static void release() { checkedLevel = null; }

    static boolean nearOcean(ClientLevel level, double x, double z) {
        int blockX = (int) Math.floor(x), blockZ = (int) Math.floor(z);
        int sea = (int) Math.floor(GerstnerOcean.getSeaLevel() - 1);
        long tick = level.getGameTime();
        if (checkedLevel == level && checkedTick == tick && checkedX == blockX && checkedZ == blockZ && checkedSea == sea) return waterNearby;
        checkedLevel = level;
        checkedTick = tick;
        checkedX = blockX;
        checkedZ = blockZ;
        checkedSea = sea;
        waterNearby = OceanRenderer.hasSourceWaterColumn(level, samplePos.set(blockX, sea, blockZ));
        for (int dx = -48; dx <= 48 && !waterNearby; dx += 16) for (int dz = -48; dz <= 48; dz += 16) {
            if (OceanRenderer.hasSourceWaterColumn(level, samplePos.set(blockX + dx, sea, blockZ + dz))) {
                waterNearby = true;
                break;
            }
        }
        return waterNearby;
    }

    static void renderHorizon(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        if (level == null || horizonShader == null || level.dimension() != Level.OVERWORLD
                || IrisCompat.isShaderPackActive(level.getGameTime())) return;
        var camera = event.getCamera().getPosition();
        double height = camera.y - GerstnerOcean.getSeaLevel();
        if (height <= 0 || !nearOcean(level, camera.x, camera.z)) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        prepare(level, camera.x, camera.z, 512, mc.options.getEffectiveRenderDistance() * 16, partial);
        // Infinite in screen space: no finite wall/disk edge and no far-plane
        // clipping at altitude. Opaque terrain drawn afterwards occludes this.
        inverseView.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix()).invert();
        horizonShader.getUniform("InverseView").set(inverseView);
        horizonShader.getUniform("Height").set((float) height);
        horizonShader.getUniform("Radius").set((float) OceanDistanceFogMath.radius(512, mc.options.getEffectiveRenderDistance() * 16));
        horizonShader.getUniform("HazeColour").set(airRed, airGreen, airBlue);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        try {
            RenderSystem.setShader(() -> horizonShader);
            var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            buffer.addVertex(-1, -1, 0);
            buffer.addVertex(1, -1, 0);
            buffer.addVertex(1, 1, 0);
            buffer.addVertex(-1, 1, 0);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
        }
    }
    static void captureAir(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor event) {
        airRed = event.getRed();
        airGreen = event.getGreen();
        airBlue = event.getBlue();
    }
    static void prepare(int oceanRadius, int terrainRadius,
            int fogColour, int waterColour, float daylight) {
        radius = (float) OceanDistanceFogMath.radius(oceanRadius, terrainRadius);
        horizonEnd = OceanDistanceFogMath.fogEnd(radius);
        red = (((fogColour >> 16) & 255) * 0.8f + ((waterColour >> 16) & 255) * 0.2f) / 255f * daylight;
        green = (((fogColour >> 8) & 255) * 0.8f + ((waterColour >> 8) & 255) * 0.2f) / 255f * daylight;
        blue = ((fogColour & 255) * 0.8f + (waterColour & 255) * 0.2f) / 255f * daylight;
    }
    static void prepare(ClientLevel level, double x, double z, int oceanRadius, int terrainRadius, float partial) {
        var biome = level.getBiome(samplePos.set(x, GerstnerOcean.getSeaLevel() - 1, z)).value();
        float daylight = 0.18f + 0.82f * Math.max(0, (float) Math.cos(level.getTimeOfDay(partial) * Math.PI * 2));
        prepare(oceanRadius, terrainRadius, biome.getWaterFogColor(), biome.getWaterColor(), daylight);
    }
    static void apply(ShaderInstance shader) {
        shader.getUniform("OceanFogRadius").set(radius);
        shader.getUniform("OceanHorizonEnd").set(horizonEnd);
        shader.getUniform("OceanFogColour").set(red, green, blue);
        shader.getUniform("OceanAirColour").set(airRed, airGreen, airBlue);
    }
}
