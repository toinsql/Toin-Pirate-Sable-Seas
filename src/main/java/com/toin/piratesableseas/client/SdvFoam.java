package com.toin.piratesableseas.client;

import com.toin.piratesableseas.ocean.FoamSettings;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Render-thread settings shared with the unmodified foam material; no density conversion. */
public final class SdvFoam {
    public static final Vector4f PARAMS = new Vector4f(), DYNAMICS = new Vector4f(), STATE = new Vector4f();
    public static final Vector3f WIND = new Vector3f();
    private static int patched;
    private static boolean uniforms, sampler;
    private SdvFoam() {}

    // Iris reuses the expanded shader sources across dimension/pipeline changes.
    // Only a new IncludeProcessor invalidates the four source patches.
    public static void reset() { patched = 0; releasePipeline(); }
    public static void releasePipeline() { uniforms = sampler = false; STATE.zero(); }
    public static void uniformsReady() { uniforms = true; }
    public static void samplerReady() { sampler = true; }
    public static void patched(String path) {
        if (path.equals("/world0/gbuffers_water.vsh")) patched |= 1;
        if (path.equals("/world0/gbuffers_water.fsh")) patched |= 2;
        if (path.equals("/world0/gbuffers_entities.fsh")) patched |= 4;
        if (path.equals("/world0/gbuffers_block.fsh")) patched |= 8;
    }
    public static boolean ready() { return patched == 15 && uniforms && sampler; }
    public static boolean active() { return ready() && STATE.w > 0.5f; }

    /** Before any native program updates its per-frame uniforms, including ordinary entities. */
    public static void prepare() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) { STATE.zero(); return; }
        var settings = FoamSettings.get();
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        var config=com.toin.piratesableseas.ocean.RegionalSea.config(eye.x,eye.z);
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
        PARAMS.set((float) settings.density(), (float) settings.opacity(), (float) settings.contrast(), (float) settings.textureScale());
        DYNAMICS.set((float) settings.drift(), (float) settings.mixing(), (float) settings.stretch(), (float) settings.heightGain());
        WIND.set((float) config.windDirX(), (float) config.windDirZ(), (float) config.windSpeed());
        STATE.set((mc.level.getGameTime() + partial) / (float) GerstnerOcean.TICKS_PER_SECOND,
                (float) GerstnerOcean.getSeaLevel(), (float) settings.brightness(), ready() ? 1 : 0);
    }

    public static int texture() {
        return Minecraft.getInstance().getTextureManager().getTexture(OceanFoamRenderType.FOAM_TEXTURE).getId();
    }
}
