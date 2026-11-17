package com.toin.piratesableseas.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.WaveImpactMath;
import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Two original density materials on ship-local ballistic curtains and settling droplets. */
public final class WaveImpactRenderer {
    private static final ResourceLocation[] MASKS = {
            id("textures/environment/wave_spray_sheets_v1.png"), id("textures/environment/wave_spray_mist_v1.png")};
    private static final ResourceLocation[] TEXTURES = {id("dynamic/wave_sheets"), id("dynamic/wave_mist")};
    private static final RenderType[] TYPES = {SprayType.create(TEXTURES[0]), SprayType.create(TEXTURES[1])};
    private static final MultiBufferSource.BufferSource BUFFERS = buffers();
    private static final Map<ClientSubLevel, State> STATES = new WeakHashMap<>();
    private static ClientLevel lastLevel;
    private static boolean prepared;
    private static final class State {
        HullCrestMask mask; long[] next; long tick = Long.MIN_VALUE, seen;
        final List<Burst> bursts = new ArrayList<>();
        final List<Drop> drops = new ArrayList<>();
    }
    private record Burst(HullCrestMask.Rim rim, double head, long start, double duration, double floor) {}
    private static final class Drop {
        double x, y, z, px, py, pz, vx, vy, vz;
        int age, life = 60; boolean grounded; float size;
    }
    private WaveImpactRenderer() {}
    public static void clear() { STATES.clear(); lastLevel = null; }
    private static MultiBufferSource.BufferSource buffers() {
        var fixed = new LinkedHashMap<RenderType, ByteBufferBuilder>();
        for (var type : TYPES) fixed.put(type, new ByteBufferBuilder(262144));
        return MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(256));
    }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("sableseas", path); }

    /** Called on the render thread by the resource reload listener. */
    public static void releaseTextures() {
        if (prepared) for (var id : TEXTURES) Minecraft.getInstance().getTextureManager().release(id);
        prepared = false;
    }
    private static boolean prepareTextures() {
        if (prepared) return true;
        Minecraft mc = Minecraft.getInstance();
        try {
            for (int i = 0; i < MASKS.length; i++) {
                try (var stream = mc.getResourceManager().open(MASKS[i])) {
                    NativeImage image = NativeImage.read(stream);
                    for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                        int density = (int) (255 * Math.pow((image.getPixelRGBA(x, y) & 255) / 255.0, 0.65));
                        image.setPixelRGBA(x, y, (density << 24) | 0xffffff); // Density is coverage, never an opaque black backdrop.
                    }
                    DynamicTexture texture = new DynamicTexture(image);
                    mc.getTextureManager().register(TEXTURES[i], texture);
                    texture.setFilter(true, false);
                }
            }
            prepared = true;
            return true;
        } catch (java.io.IOException ex) {
            for (var id : TEXTURES) mc.getTextureManager().release(id);
            return false;
        }
    }
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (lastLevel != level) { STATES.clear(); lastLevel = level; }
        if (level == null || !prepareTextures()) return;
        long tick = level.getGameTime();
        STATES.entrySet().removeIf(e -> tick - e.getValue().seen > 100 || SableSubLevelHandler.isRemoved(e.getKey()));
        int budget = Math.max(0, 512 - STATES.values().stream().mapToInt(s -> s.drops.size()).sum());
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        boolean drawn = false;
        for (Object object : SableSubLevelHandler.getClientSubLevels(level)) {
            if (!(object instanceof ClientSubLevel ship) || ship.getPlot() == null || ship.getRenderData() == null) continue;
            double[] pose = new double[10], world = new double[3], normal = new double[3];
            var displayed = ship.renderPose();
            Vec3 origin = displayed.transformPosition(Vec3.ZERO);
            var q = displayed.orientation(); var scale = displayed.scale();
            pose[0] = origin.x; pose[1] = origin.y; pose[2] = origin.z;
            pose[3] = q.x(); pose[4] = q.y(); pose[5] = q.z(); pose[6] = q.w();
            pose[7] = scale.x(); pose[8] = scale.y(); pose[9] = scale.z();
            var map = HullInteriorManager.getOrCompute(level, ship, tick);
            if (map == null || map.interiorCount() == 0) continue;
            transform(pose, (map.minX() + (double) map.maxX() + 1) * 0.5,
                    (map.minY() + (double) map.maxY() + 1) * 0.5, (map.minZ() + (double) map.maxZ() + 1) * 0.5, world);
            if (camera.distanceToSqr(world[0], world[1], world[2]) > 96 * 96) continue;
            Long2ObjectOpenHashMap<LevelChunk> chunks = new Long2ObjectOpenHashMap<>();
            for (PlotChunkHolder h : ship.getPlot().getLoadedChunks()) if (h != null && h.getChunk() != null && h.getPos() != null)
                chunks.put(ChunkPos.asLong(h.getPos().x, h.getPos().z), h.getChunk());
            State state = STATES.computeIfAbsent(ship, ignored -> new State());
            if (state.tick != Long.MIN_VALUE && tick - state.tick > 3) state.drops.clear();
            state.seen = tick;
            var mask = map.crestMask();
            if (state.mask != mask) {
                state.mask = mask;
                if (state.next == null || state.next.length != mask.rims().size()) state.next = new long[mask.rims().size()];
            }
            if (state.tick != tick) {
                state.tick = tick;
                state.bursts.removeIf(b -> (tick - b.start) / 20.0 > b.duration + 0.25);
                tickDrops(level, state, chunks);
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                HullInteriorMap.SolidQuery solid = (x, y, z) -> {
                    LevelChunk c = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
                    return c != null && c.getBlockState(pos.set(x, y, z)).blocksMotion();
                };
                int impacts = 0;
                for (int i = 0; i < mask.rims().size() && impacts < 8 && state.bursts.size() < 24; i++) {
                    if (tick < state.next[i]) continue;
                    var rim = mask.rims().get(i);
                    transform(pose, rim.x(), rim.y(), rim.z(), world);
                    transform(pose, rim.x() + rim.dx(), rim.y(), rim.z() + rim.dz(), normal);
                    var config = GerstnerOcean.getConfig();
                    if ((normal[0] - world[0]) * config.windDirX() + (normal[2] - world[2]) * config.windDirZ() >= -0.1) continue;
                    double surface = OceanRenderer.displayedSurfaceLocalHeight(level, pose,
                            rim.x() + rim.dx() * 0.04, rim.y(), rim.z() + rim.dz() * 0.04, world);
                    double head = surface - rim.y();
                    if (!Double.isFinite(head) || head <= 0.01) continue;
                    state.next[i] = tick + 8; impacts++;
                    var hit = WaveImpactMath.landing(map, solid, rim, head);
                    double duration = hit == null ? 1.2 : hit.time(), floor = hit == null ? rim.y() - 3 : hit.y();
                    state.bursts.add(new Burst(rim, head, tick, duration, floor));
                    Random random = new Random(ship.getUniqueId().hashCode() ^ tick ^ (i * 7919L));
                    for (int j = 0; j < 8 && budget > 0 && state.drops.size() < 128; j++, budget--) {
                        Drop d = new Drop();
                        double side = random.nextDouble() - 0.5;
                        d.px = d.x = rim.x() - rim.dx() * 0.06 + rim.dz() * side;
                        d.py = d.y = rim.y() + 0.04;
                        d.pz = d.z = rim.z() - rim.dz() * 0.06 - rim.dx() * side;
                        d.vx = -rim.dx() * WaveImpactMath.speed(head) / 20 + (random.nextDouble() - 0.5) * 0.05;
                        d.vz = -rim.dz() * WaveImpactMath.speed(head) / 20 + (random.nextDouble() - 0.5) * 0.05;
                        d.vy = WaveImpactMath.lift(head) / 20 + random.nextDouble() * 0.06;
                        d.size = 0.035f + random.nextFloat() * 0.045f;
                        state.drops.add(d);
                    }
                }
            }
            if (state.bursts.isEmpty() && state.drops.isEmpty()) continue;
            transform(pose, map.minX() + 0.5, map.maxY() + 1, map.minZ() + 0.5, world);
            BlockPos lightPos = BlockPos.containing(world[0], world[1], world[2]);
            int light = level.hasChunk(lightPos.getX() >> 4, lightPos.getZ() >> 4) ? LevelRenderer.getLightColor(level, lightPos) : LightTexture.FULL_BRIGHT;
            int colour = level.getBiome(lightPos).value().getWaterColor();
            float r = 0.65f + 0.35f * ((colour >> 16) & 255) / 255f;
            float g = 0.65f + 0.35f * ((colour >> 8) & 255) / 255f;
            float b = 0.65f + 0.35f * (colour & 255) / 255f;
            var stack = event.getPoseStack(); stack.pushPose();
            try {
                var pivot = displayed.rotationPoint();
                stack.mulPose(FloodRenderMath.anchored(ship.getRenderData().getTransformation(camera.x, camera.y, camera.z),
                        map.minX(), map.minY(), map.minZ(), pivot.x(), pivot.y(), pivot.z()));
                var frame = stack.last();
                Vector3f n = new Vector3f(); frame.transformNormal(0, 1, 0, n);
                Quaternionf localCamera = new Quaternionf((float) q.x(), (float) q.y(), (float) q.z(), (float) q.w()).conjugate().mul(event.getCamera().rotation());
                Vector3f right = new Vector3f(1, 0, 0).rotate(localCamera), up = new Vector3f(0, 1, 0).rotate(localCamera);
                Vector3f floorRight = new Vector3f(1, 0, 0), floorUp = new Vector3f(0, 0, 1);
                var sheets = BUFFERS.getBuffer(TYPES[0]); var mist = BUFFERS.getBuffer(TYPES[1]);
                for (Burst burst : state.bursts) {
                    double age = (tick + partial - burst.start) / 20.0;
                    float alpha = WaveImpactMath.fade(age, burst.duration) * (float) Math.min(1, burst.head / 0.3);
                    if (alpha <= 0) continue;
                    var rim = burst.rim;
                    double lo = Math.max(0, age - 0.22), hi = Math.min(age, burst.duration);
                    for (int strip = 0; strip < 8 && hi > lo; strip++) for (int c = 0; c < 4; c++) {
                        double t = lo + (hi - lo) * (strip + (c >= 2 ? 1 : 0)) / 8;
                        double side = (c == 0 || c == 3 ? -1 : 1) * (0.5 + t * 0.35);
                        double x = rim.x() - rim.dx() * (0.06 + WaveImpactMath.speed(burst.head) * t) + rim.dz() * side;
                        double z = rim.z() - rim.dz() * (0.06 + WaveImpactMath.speed(burst.head) * t) - rim.dx() * side;
                        double y = Math.max(burst.floor + 0.006, WaveImpactMath.height(rim.y() + 0.03, WaveImpactMath.lift(burst.head), t));
                        add(sheets, frame, n, map, x, y, z, c == 0 || c == 3 ? 0 : 1, (float) (t * 2 - age), r, g, b, alpha * 0.85f, light);
                    }
                    double t = Math.min(age, burst.duration);
                    double x = rim.x() - rim.dx() * WaveImpactMath.speed(burst.head) * t;
                    double z = rim.z() - rim.dz() * WaveImpactMath.speed(burst.head) * t;
                    double y = Math.max(burst.floor + 0.12, WaveImpactMath.height(rim.y() + 0.2, WaveImpactMath.lift(burst.head), t));
                    billboard(mist, frame, n, map, right, up, x, y, z, 0.65 + t * 0.3, 0.4, r, g, b, alpha * 0.65f, light);
                }
                for (Drop d : state.drops) {
                    double x = d.px + (d.x - d.px) * partial, y = d.py + (d.y - d.py) * partial, z = d.pz + (d.z - d.pz) * partial;
                    float alpha = Math.min(1, (d.life - d.age - partial) / 15f);
                    billboard(mist, frame, n, map, d.grounded ? floorRight : right,
                            d.grounded ? floorUp : up, x, y, z,
                            d.size * (d.grounded ? 2.5 : 1), d.size, r, g, b, alpha * 0.85f, light);
                }
                drawn = true;
            } finally { stack.popPose(); }
        }
        if (drawn) { BUFFERS.endBatch(TYPES[0]); BUFFERS.endBatch(TYPES[1]); }
    }

    private static void tickDrops(ClientLevel level, State state, Long2ObjectOpenHashMap<LevelChunk> chunks) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (var it = state.drops.iterator(); it.hasNext();) {
            Drop d = it.next();
            if (++d.age >= d.life) { it.remove(); continue; }
            d.px = d.x; d.py = d.y; d.pz = d.z;
            if (d.grounded) continue;
            d.vy -= WaveImpactMath.GRAVITY / 400;
            Vec3 from = new Vec3(d.x, d.y, d.z), to = from.add(d.vx, d.vy, d.vz);
            BlockHitResult nearest = null;
            double distance = Double.POSITIVE_INFINITY;
            for (int y = (int) Math.floor(Math.min(from.y, to.y)); y <= Math.floor(Math.max(from.y, to.y)); y++)
                for (int z = (int) Math.floor(Math.min(from.z, to.z)); z <= Math.floor(Math.max(from.z, to.z)); z++)
                    for (int x = (int) Math.floor(Math.min(from.x, to.x)); x <= Math.floor(Math.max(from.x, to.x)); x++) {
                        LevelChunk chunk = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
                        if (chunk == null) continue;
                        var shape = chunk.getBlockState(pos.set(x, y, z)).getCollisionShape(level, pos);
                        var hit = shape.clip(from, to, pos);
                        if (hit != null && hit.getLocation().distanceToSqr(from) < distance) {
                            nearest = hit; distance = hit.getLocation().distanceToSqr(from);
                        }
                    }
            if (nearest != null) {
                if (nearest.getDirection() != Direction.UP) { it.remove(); continue; }
                d.x = nearest.getLocation().x; d.y = nearest.getLocation().y + 0.006; d.z = nearest.getLocation().z;
                d.grounded = true; d.life = d.age + 35 + d.age % 20;
                d.px = d.x; d.py = d.y; d.pz = d.z;
            } else { d.x = to.x; d.y = to.y; d.z = to.z; }
        }
    }
    private static void billboard(VertexConsumer out, PoseStack.Pose frame, Vector3f n, HullInteriorMap map,
            Vector3f right, Vector3f up, double x, double y, double z, double width, double height,
            float r, float g, float b, float alpha, int light) {
        for (int c = 0; c < 4; c++) {
            double u = c == 0 || c == 3 ? -1 : 1, v = c < 2 ? -1 : 1;
            add(out, frame, n, map, x + right.x * u * width + up.x * v * height,
                    y + right.y * u * width + up.y * v * height, z + right.z * u * width + up.z * v * height,
                    (float) ((u + 1) * 0.5), (float) ((v + 1) * 0.5), r, g, b, alpha, light);
        }
    }
    private static void add(VertexConsumer out, PoseStack.Pose frame, Vector3f n, HullInteriorMap map,
            double x, double y, double z, float u, float v, float r, float g, float b, float alpha, int light) {
        out.addVertex(frame.pose(), (float) (x - map.minX()), (float) (y - map.minY()), (float) (z - map.minZ()))
                .setColor(r, g, b, Math.max(0, alpha)).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(n.x, n.y, n.z);
    }
    private static void transform(double[] p, double x, double y, double z, double[] out) {
        HullTransformMath.localToWorld(x * p[7], y * p[8], z * p[9], p[0], p[1], p[2], p[3], p[4], p[5], p[6], out);
    }
    private static final class SprayType extends RenderType {
        private SprayType() { super("unused", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 256, false, true, () -> {}, () -> {}); }
        static RenderType create(ResourceLocation texture) {
            return RenderType.create("sableseas_wave_impact_" + texture.getPath(), DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    262144, false, true, CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                            .setTextureState(new TextureStateShard(texture, true, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).setCullState(NO_CULL)
                            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }
}
