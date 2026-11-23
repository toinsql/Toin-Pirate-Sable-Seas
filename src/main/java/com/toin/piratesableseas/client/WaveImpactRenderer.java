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
            id("textures/environment/wave_spray_sheets_v1.png"), id("textures/environment/wave_spray_mist_v1.png"), id("textures/environment/hull_leak_spray_v1.png")};
    private static final ResourceLocation[] TEXTURES = {id("dynamic/wave_sheets"), id("dynamic/wave_mist_cards"), id("dynamic/wave_wet_cards"), id("dynamic/hull_leak_stream")};
    private static final RenderType[] TYPES = {SprayType.create(TEXTURES[0], false), SprayType.create(TEXTURES[1], false),
            SprayType.create(TEXTURES[2], false), SprayType.create(TEXTURES[3], true),
            SprayType.create(id("textures/environment/hull_crest_splash.png"), false)};
    private static final MultiBufferSource.BufferSource BUFFERS = buffers();
    private static final Map<ClientSubLevel, State> STATES = new WeakHashMap<>();
    private static ClientLevel lastLevel;
    private static boolean prepared;
    private static final class State {
        HullCrestMask mask; long[] next; long tick = Long.MIN_VALUE, seen;
        int rimCursor;
        final double[] previousPose = new double[10];
        double previousTime = Double.NaN;
        final List<Burst> bursts = new ArrayList<>();
        final List<Drop> drops = new ArrayList<>();
    }
    private record Burst(HullCrestMask.Rim rim, double head, long start, double duration, double floor, int style, boolean crestContact, double strength) {}
    private static final class Drop {
        double x, y, z, px, py, pz, vx, vy, vz;
        int age, life = 60, style; boolean grounded; float size, angle;
    }
    private WaveImpactRenderer() {}
    public static void clear() { STATES.clear(); lastLevel = null; }
    private static MultiBufferSource.BufferSource buffers() {
        var fixed = new LinkedHashMap<RenderType, ByteBufferBuilder>();
        for (var type : TYPES) fixed.put(type, new ByteBufferBuilder(262144));
        return MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(256));
    }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("sableseas", path); }
    static RenderType sprayType(int material) { return prepareTextures() ? TYPES[material == 1 ? 1 : 2] : null; }
    static RenderType leakType() { return prepareTextures() ? TYPES[3] : null; }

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
                    if (i == 2) {
                        try (image) {
                            register(mc, TEXTURES[3], streamTexture(image));
                        }
                        continue;
                    }
                    // Bake small varied crops with organic transparent perimeters.
                    // The complete material tile is never stamped onto a droplet/deck patch.
                    NativeImage cards = new NativeImage(WaveSprayMath.ATLAS, WaveSprayMath.ATLAS, false);
                    for (int variant = 0; variant < 16; variant++) {
                        double span = WaveSprayMath.cropSpan(variant);
                        for (int y = 0; y < WaveSprayMath.TILE; y++) for (int x = 0; x < WaveSprayMath.TILE; x++) {
                            double u = x / (double) (WaveSprayMath.TILE - 1), v = y / (double) (WaveSprayMath.TILE - 1);
                            double density = sample(image, WaveSprayMath.cropStart(variant, 0) + u * span,
                                    WaveSprayMath.cropStart(variant, 1) + v * span);
                            int alpha = WaveSprayMath.alpha(density, WaveSprayMath.feather(u, v, variant));
                            cards.setPixelRGBA((variant & 3) * WaveSprayMath.TILE + x, (variant >>> 2) * WaveSprayMath.TILE + y, (alpha << 24) | 0xffffff);
                        }
                    }
                    register(mc, TEXTURES[i == 0 ? 2 : 1], cards);
                    if (i == 0) {
                        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++)
                            image.setPixelRGBA(x, y, (WaveSprayMath.alpha((image.getPixelRGBA(x, y) & 255) / 255.0, 1) << 24) | 0xffffff);
                        register(mc, TEXTURES[0], image);
                    } else image.close();
                }
            }
            prepared = true;
            return true;
        } catch (java.io.IOException ex) {
            for (var id : TEXTURES) mc.getTextureManager().release(id);
            return false;
        }
    }
    private static void register(Minecraft mc, ResourceLocation id, NativeImage image) {
        DynamicTexture texture = new DynamicTexture(image);
        mc.getTextureManager().register(id, texture);
        texture.setFilter(true, false);
    }
    private static NativeImage streamTexture(NativeImage source) {
        int size = 128;
        NativeImage texture = new NativeImage(size, size, false);
        // Mirror a crop so it tiles around and along the jet without exposing a texture edge.
        // Keep a translucent core underneath the highlights so the flow stays connected.
        for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
            double u = 1 - Math.abs(2.0 * x / (size - 1) - 1);
            double v = 1 - Math.abs(2.0 * y / (size - 1) - 1);
            double density = sample(source, 0.35 + 0.23 * u, 0.19 + 0.58 * v);
            int alpha = 107 + WaveSprayMath.alpha(density, 0.58);
            int brightness = 190 + (int) (65 * density);
            texture.setPixelRGBA(x, y, (alpha << 24) | (brightness * 0x010101));
        }
        return texture;
    }
    private static double sample(NativeImage image, double u, double v) {
        double x = u * (image.getWidth() - 1), y = v * (image.getHeight() - 1);
        int x0 = (int) x, y0 = (int) y, x1 = Math.min(x0 + 1, image.getWidth() - 1), y1 = Math.min(y0 + 1, image.getHeight() - 1);
        double a = x - x0, b = y - y0;
        return (((image.getPixelRGBA(x0, y0) & 255) * (1 - a) + (image.getPixelRGBA(x1, y0) & 255) * a) * (1 - b)
                + ((image.getPixelRGBA(x0, y1) & 255) * (1 - a) + (image.getPixelRGBA(x1, y1) & 255) * a) * b) / 255.0;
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
                double elapsed = (tick + partial - state.previousTime) / 20.0;
                state.tick = tick;
                state.bursts.removeIf(b -> (tick - b.start) / 20.0 > Math.max(b.duration + 0.25,
                        b.crestContact ? WaveImpactMath.SPLASH_SECONDS + 0.11 : 0));
                tickDrops(level, state, chunks);
                BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
                HullInteriorMap.SolidQuery solid = (x, y, z) -> {
                    LevelChunk c = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
                    return c != null && c.getBlockState(pos.set(x, y, z)).blocksMotion();
                };
                int impacts = 0;
                int rimCount = mask.rims().size(), start = state.rimCursor;
                // Resume after the previous site when the burst budget fills.
                for (int visited = 0; visited < rimCount && impacts < 8 && state.bursts.size() < 24; visited++) {
                    int i = (start + visited) % rimCount;
                    state.rimCursor = (i + 1) % rimCount;
                    if (tick < state.next[i]) continue;
                    var rim = mask.rims().get(i);
                    transform(pose, rim.x(), rim.y(), rim.z(), world);
                    transform(pose, rim.x() + rim.dx(), rim.y(), rim.z() + rim.dz(), normal);
                    var config = GerstnerOcean.getConfig();
                    double nx = normal[0] - world[0], ny = normal[1] - world[1], nz = normal[2] - world[2];
                    double x = world[0], y = world[1], z = world[2];
                    double head = OceanRenderer.displayedRimHead(level, pose, rim, world);
                    if (!Double.isFinite(head) || head <= 0.01) continue;
                    double vx = 0, vy = 0, vz = 0;
                    if (elapsed > 0 && elapsed <= 0.15) {
                        transform(state.previousPose, rim.x(), rim.y(), rim.z(), world);
                        vx = (x - world[0]) / elapsed;
                        vy = (y - world[1]) / elapsed;
                        vz = (z - world[2]) / elapsed;
                    }
                    var water = GerstnerOcean.getWaterFlowVelocity(level, x, z, tick, partial);
                    double closing = WaveImpactMath.closingSpeed(vx - water.x(), vy - water.y(), vz - water.z(), nx, ny, nz);
                    if (closing < 0.15 && !WaveImpactMath.facesWave(nx, nz, config.windDirX(), config.windDirZ())) continue;
                    double strength = closing * closing / (9 + closing * closing);
                    boolean crestContact = false;
                    for (int sample = -1; sample <= 1 && !crestContact; sample++) {
                        double side = sample * 0.49;
                        transform(pose, rim.x() + rim.dx() * 0.04 + rim.dz() * side, rim.y(),
                                rim.z() + rim.dz() * 0.04 - rim.dx() * side, world);
                        crestContact = OceanRenderer.hasCrestContact(level, world[0], world[2]);
                    }
                    state.next[i] = tick + WaveImpactMath.COOLDOWN_TICKS; impacts++;
                    var hit = WaveImpactMath.landing(map, solid, rim, head);
                    double duration = hit == null ? 1.2 : hit.time(), floor = hit == null ? rim.y() - 3 : hit.y();
                    state.bursts.add(new Burst(rim, head, tick, duration, floor, ((int) tick ^ i * 23) & 15, crestContact, strength));
                    if (closing < 1.0) continue; // Relative approach speed in blocks per second.
                    Random random = new Random(ship.getUniqueId().hashCode() ^ tick ^ (i * 7919L));
                    for (int j = 0; j < 6 + (int) (18 * strength) && budget > 0 && state.drops.size() < 128; j++, budget--) {
                        Drop d = new Drop();
                        double side = random.nextDouble() - 0.5;
                        d.px = d.x = rim.x() - rim.dx() * 0.06 + rim.dz() * side;
                        d.py = d.y = rim.y() + 0.04;
                        d.pz = d.z = rim.z() - rim.dz() * 0.06 - rim.dx() * side;
                        d.vx = -rim.dx() * WaveImpactMath.speed(head) / 20 + (random.nextDouble() - 0.5) * 0.05;
                        d.vz = -rim.dz() * WaveImpactMath.speed(head) / 20 + (random.nextDouble() - 0.5) * 0.05;
                        d.vy = WaveImpactMath.lift(head) / 20 + random.nextDouble() * (0.08 + strength * 0.21);
                        d.size = 0.035f + random.nextFloat() * 0.045f;
                        d.style = random.nextInt(16); d.angle = random.nextFloat() * (float) (Math.PI * 2);
                        state.drops.add(d);
                    }
                }
                System.arraycopy(pose, 0, state.previousPose, 0, pose.length);
                state.previousTime = tick + partial;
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
                var sheets = BUFFERS.getBuffer(TYPES[0]); var mist = BUFFERS.getBuffer(TYPES[1]); var wet = BUFFERS.getBuffer(TYPES[2]);
                var splash = BUFFERS.getBuffer(TYPES[4]);
                for (Burst burst : state.bursts) {
                    double age = (tick + partial - burst.start) / 20.0;
                    float alpha = WaveImpactMath.fade(age, burst.duration) * (float) Math.min(1, burst.head / 0.3);
                    var rim = burst.rim;
                    if (burst.crestContact) {
                        int fans = 1 + (int) (burst.strength * 2.9);
                        for (int fan = 0; fan < fans; fan++)
                            renderRisingSplash(splash, frame, n, map, burst, age - fan * 0.055, fan, r, g, b, light);
                    }
                    if (alpha <= 0) continue;
                    double lo = Math.max(0, age - 0.22), hi = Math.min(age, burst.duration);
                    for (int strip = 0; strip < 8 && hi > lo; strip++) for (int band = 0; band < 6; band++) for (int c = 0; c < 4; c++) {
                        double along = (strip + (c >= 2 ? 1 : 0)) / 8.0;
                        double t = lo + (hi - lo) * along;
                        double across = -1 + (band + (c == 1 || c == 2 ? 1 : 0)) / 3.0;
                        double width = (0.5 + t * 0.35) * (0.92 + 0.08 * Math.sin(t * 8 + burst.style));
                        double side = across * width;
                        double x = rim.x() - rim.dx() * (0.06 + WaveImpactMath.speed(burst.head) * t) + rim.dz() * side;
                        double z = rim.z() - rim.dz() * (0.06 + WaveImpactMath.speed(burst.head) * t) - rim.dx() * side;
                        double y = Math.max(burst.floor + 0.006, WaveImpactMath.height(rim.y() + 0.03, WaveImpactMath.lift(burst.head), t));
                        float u = (float) (side / WaveSprayMath.METRES_PER_TILE + burst.style * 0.137);
                        float v = (float) (WaveSprayMath.pathLength(WaveImpactMath.speed(burst.head), WaveImpactMath.lift(burst.head), WaveImpactMath.GRAVITY, t)
                                / WaveSprayMath.METRES_PER_TILE - age * 0.2 + burst.style * 0.193);
                        add(sheets, frame, n, map, x, y, z, u, v, r, g, b, alpha * 0.85f * (float) WaveSprayMath.ribbonFeather(across, along), light);
                    }
                    for (int piece = 0; piece < 3; piece++) {
                        double t = Math.max(0, Math.min(age, burst.duration) - piece * 0.035);
                        double side = (piece - 1) * 0.22;
                        double x = rim.x() - rim.dx() * WaveImpactMath.speed(burst.head) * t + rim.dz() * side;
                        double z = rim.z() - rim.dz() * WaveImpactMath.speed(burst.head) * t - rim.dx() * side;
                        double y = Math.max(burst.floor + 0.12, WaveImpactMath.height(rim.y() + 0.2, WaveImpactMath.lift(burst.head), t));
                        double radius = 0.32 + t * 0.08;
                        billboard(mist, frame, n, map, right, up, x, y, z, radius, radius,
                                (burst.style + piece * 5) & 15, burst.style * 0.71 + piece, r, g, b, alpha * 0.38f, light);
                    }
                }
                for (Drop d : state.drops) {
                    double x = d.px + (d.x - d.px) * partial, y = d.py + (d.y - d.py) * partial, z = d.pz + (d.z - d.pz) * partial;
                    float alpha = Math.min(1, (d.life - d.age - partial) / 15f);
                    double radius = d.size * (d.grounded ? 1.8 : 1);
                    billboard(d.grounded || d.style % 3 != 0 ? wet : mist, frame, n, map, d.grounded ? floorRight : right,
                            d.grounded ? floorUp : up, x, y, z,
                            radius, radius, d.style, d.angle, r, g, b, alpha * 0.85f, light);
                }
                drawn = true;
            } finally { stack.popPose(); }
        }
        if (drawn) for (var type : TYPES) BUFFERS.endBatch(type);
    }

    private static void renderRisingSplash(VertexConsumer out, PoseStack.Pose frame, Vector3f n, HullInteriorMap map,
            Burst burst, double age, int fan, float red, float green, float blue, int light) {
        double rise = WaveImpactMath.splashScale(age);
        if (rise <= 0) return;
        double phase = age / WaveImpactMath.SPLASH_SECONDS;
        var rim = burst.rim;
        double height = (0.48 + 1.12 * Math.sqrt(Math.min(2.5, burst.head))) * (1 + 0.7 * burst.strength) * rise / (1 + 0.35 * fan);
        double width = height * 0.82;
        float opacity = (float) (Math.min(1, burst.head / 0.3) * 0.84 * (1 - phase * phase));
        // Curled sheet rooted on the wet outside face. Its lip peels over the rail.
        for (int row = 0; row < 4; row++) for (int col = 0; col < 4; col++) {
            for (int corner = 0; corner < 4; corner++) {
                double u = (col + (corner == 1 || corner == 2 ? 1 : 0)) * 0.25;
                double v = (row + (corner >= 2 ? 1 : 0)) * 0.25;
                double side = (u - 0.5) * width + (fan == 0 ? 0 : fan == 1 ? -0.32 : 0.32) * (1 + v);
                double inward = -0.08 + v * v * height * (0.16 + 0.38 * phase)
                        + (u - 0.5) * (u - 0.5) * width * 0.24;
                double x = rim.x() - rim.dx() * inward + rim.dz() * side;
                double z = rim.z() - rim.dz() * inward - rim.dx() * side;
                double y = rim.y() - HullWaveContact.CLEARANCE + v * height;
                float texU = (float) (((burst.style + fan) & 1) == 0 ? u : 1 - u);
                float edge = (float) Math.min(1, Math.min(v, Math.min(u, 1 - u)) * 8);
                add(out, frame, n, map, x, y, z, texU, (float) (1 - v), red, green, blue, opacity * edge, light);
            }
        }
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
            int variant, double angle, float r, float g, float b, float alpha, int light) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int c = 0; c < 4; c++) {
            double u = c == 0 || c == 3 ? -1 : 1, v = c < 2 ? -1 : 1;
            double a = u * width * cos - v * height * sin, b0 = u * width * sin + v * height * cos;
            add(out, frame, n, map, x + right.x * a + up.x * b0,
                    y + right.y * a + up.y * b0, z + right.z * a + up.z * b0,
                    WaveSprayMath.atlasU(variant, (u + 1) * 0.5), WaveSprayMath.atlasV(variant, (v + 1) * 0.5), r, g, b, alpha, light);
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
        static RenderType create(ResourceLocation texture, boolean cull) {
            return RenderType.create("sableseas_wave_impact_" + texture.getPath(), DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    262144, false, true, CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                            .setTextureState(new TextureStateShard(texture, true, false)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).setCullState(cull ? CULL : NO_CULL)
                            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }
}
