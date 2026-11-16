package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Render-thread bridge. Iris types deliberately stay in the optional mixins. */
public final class SdvMarineView {
    public static final Vector4f PARAMETERS = new Vector4f();
    public static final Vector3f CAMERA = new Vector3f(), SIZE = new Vector3f();
    public static final Vector3f WATER_FOG = new Vector3f();
    public static final Vector2f GRID = new Vector2f();
    public static final Matrix4f TO_HULL = new Matrix4f();
    private static final Quaternionf ROTATION = new Quaternionf();
    private static final BlockPos.MutableBlockPos SAMPLE = new BlockPos.MutableBlockPos();
    private static int patched;
    private static boolean uniformsReady, samplersReady;
    public static int boxCount;

    private SdvMarineView() {}

    public static void reset() { patched = 0; uniformsReady = samplersReady = false; PARAMETERS.zero(); }
    public static void uniformsReady() { uniformsReady = true; }
    public static void samplersReady() { samplersReady = true; }

    public static void patched(String path) {
        if (path.equals("/world0/deferred1.fsh")) patched |= 1;
        if (path.equals("/world0/composite.fsh")) patched |= 2;
        if (path.equals("/world0/gbuffers_water.fsh")) patched |= 4;
    }

    public static boolean isActive() { return patched == 7 && PARAMETERS.x > 0.5f; }

    /** Called before Iris starts the level, before either deferred program reads uniforms. */
    public static void prepare() {
        PARAMETERS.zero();
        try {
            Minecraft mc = Minecraft.getInstance();
            if (patched != 7 || !uniformsReady || !samplersReady || mc.level == null || mc.level.dimension() != Level.OVERWORLD
                    || ModList.get().isLoaded("distanthorizons")) return;
            var camera = mc.gameRenderer.getMainCamera().getPosition();
            if (ShipWindowViewRenderer.handlesCamera(camera.y)) return;
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
            if (camera.y > GerstnerOcean.getSeaLevel() + 96) return;
            var view = HullInteriorQuery.renderHulls(mc.level, partial).waterView(camera.x, camera.y, camera.z);
            if (view == null) return;
            MarineViewRenderer.prepareNativeTextures(view.map(), view.sublevel(), mc.level, camera.x, camera.z);
            if (MarineViewRenderer.nativeGlassCount() == 0) return;
            int fog = mc.level.getBiome(SAMPLE.set(camera.x, camera.y, camera.z)).value().getWaterFogColor();
            WATER_FOG.set(((fog >> 16) & 255) / 255f, ((fog >> 8) & 255) / 255f, (fog & 255) / 255f);
            CAMERA.set((float) view.x(), (float) view.y(), (float) view.z());
            SIZE.set(view.map().maxX() - view.map().minX() + 1f, view.map().maxY() - view.map().minY() + 1f,
                    view.map().maxZ() - view.map().minZ() + 1f);
            GRID.set(MarineViewRenderer.nativeGridX() - (float) camera.x, MarineViewRenderer.nativeGridZ() - (float) camera.z);
            ROTATION.set((float) -view.qx(), (float) -view.qy(), (float) -view.qz(), (float) view.qw());
            TO_HULL.identity().scale((float) (1 / view.sx()), (float) (1 / view.sy()), (float) (1 / view.sz())).rotate(ROTATION);
            boxCount = view.map().renderBoxes().size();
            PARAMETERS.set(1, (float) GerstnerOcean.getSeaLevel(), partial, (float) camera.y);
        } catch (Throwable ignored) { PARAMETERS.zero(); }
    }
}
