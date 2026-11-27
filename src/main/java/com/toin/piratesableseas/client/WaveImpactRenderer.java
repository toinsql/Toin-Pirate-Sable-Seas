package com.toin.piratesableseas.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.flood.WaveImpactMath;
import com.toin.piratesableseas.hull.*;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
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
    private static final ResourceLocation[] TEXTURES = {id("dynamic/wave_wet_cards"), id("dynamic/wave_mist_cards"),
            id("dynamic/hull_leak_stream"), id("dynamic/wave_runoff")};
    private static final RenderType[] TYPES = {SprayType.create(TEXTURES[0], false), SprayType.create(TEXTURES[1], false),
            SprayType.create(TEXTURES[2], true),
            SprayType.create(id("textures/environment/rim_sheet.png"), false),
            SprayType.create(id("textures/environment/rim_foam.png"), false),
            SprayType.create(TextureAtlas.LOCATION_BLOCKS, false), SprayType.create(TEXTURES[3], false)};
    private static final ResourceLocation WATER = ResourceLocation.withDefaultNamespace("block/water_flow");
    private static final MultiBufferSource.BufferSource BUFFERS = buffers();
    private static final Map<ClientSubLevel, State> STATES = new WeakHashMap<>();
    private static ClientLevel lastLevel;
    private static boolean prepared;
    private static final class State {
        HullCrestMask mask; RimSprayBands bands; long tick = Long.MIN_VALUE, seen;
        final List<Drop> drops = new ArrayList<>();
    }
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
    static RenderType sprayType(int material) { return prepareTextures() ? TYPES[material == 1 ? 1 : 0] : null; }
    static RenderType leakType() { return prepareTextures() ? TYPES[2] : null; }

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
                            register(mc, TEXTURES[2], streamTexture(image));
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
                    register(mc, TEXTURES[i], cards);
                    if (i == 0) {
                        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                            int alpha = WaveSprayMath.alpha((image.getPixelRGBA(x, y) & 255) / 255.0, 1);
                            image.setPixelRGBA(x, y, (alpha << 24) | 0xffffff);
                        }
                        register(mc, TEXTURES[3], image);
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
        render(event, false);
    }

    static void renderSubmerged(RenderLevelStageEvent event) {
        render(event, true);
    }

    private static void render(RenderLevelStageEvent event, boolean submerged) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (lastLevel != level) { STATES.clear(); lastLevel = level; }
        if (level == null) return;
        boolean dropTextures = prepareTextures();
        long tick = level.getGameTime();
        STATES.entrySet().removeIf(e -> tick - e.getValue().seen > 100 || SableSubLevelHandler.isRemoved(e.getKey()));
        int budget = Math.max(0, 512 - STATES.values().stream().mapToInt(s -> s.drops.size()).sum());
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        boolean drawn = false;
        for (Object object : SableSubLevelHandler.getClientSubLevels(level)) {
            if (!(object instanceof ClientSubLevel ship) || ship.getPlot() == null || ship.getRenderData() == null) continue;
            if (OceanRenderer.isSubmergedHull(level, ship) != submerged) continue;
            double[] pose = new double[10], world = new double[3];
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
            if (submerged || (state.tick != Long.MIN_VALUE && tick - state.tick > 3)) state.drops.clear();
            state.seen = tick;
            var mask = map.crestMask();
            if (state.mask != mask) {
                state.mask = mask;
                if (state.bands == null || !state.bands.rims.equals(mask.rims())) state.bands = new RimSprayBands(mask.rims());
                for (var face : state.bands.faces) {
                    var lip = WaveImpactMath.overflow(map, face.rim);
                    face.lipDistance = lip == null ? 0 : lip.lipDistance();
                }
            }
            var contacts = OceanRenderer.rimContacts(level, ship);
            if (state.tick != tick) {
                state.tick = tick;
                tickDrops(level, state, chunks);
                for (var face : state.bands.faces) {
                    var contact = contacts.get(face.rim);
                    face.head = contact == null ? 0 : contact.head();
                    face.closing = contact == null || submerged ? 0 : contact.speed();
                }
                state.bands.update(tick);
                for (var face : state.bands.faces) {
                    if (!face.emit || !dropTextures) continue;
                    var rim = face.rim;
                    double head = face.head, strength = face.closing / (face.closing + 3);
                    Random random = new Random(ship.getUniqueId().hashCode() ^ tick ^ rim.hashCode());
                    for (int j = 0; j < 6 + (int) (18 * strength) && budget > 0 && state.drops.size() < 128; j++, budget--) {
                        Drop d = new Drop();
                        double side = random.nextDouble() - 0.5;
                        d.px = d.x = rim.x() - rim.dx() * (face.lipDistance + 0.06) + rim.dz() * side;
                        d.py = d.y = rim.y() + Math.max(0.04, face.height * 0.7);
                        d.pz = d.z = rim.z() - rim.dz() * (face.lipDistance + 0.06) - rim.dx() * side;
                        d.vx = -rim.dx() * WaveImpactMath.speed(head) / 20 + (random.nextDouble() - 0.5) * 0.05;
                        d.vz = -rim.dz() * WaveImpactMath.speed(head) / 20 + (random.nextDouble() - 0.5) * 0.05;
                        d.vy = WaveImpactMath.lift(head) / 20 + random.nextDouble() * (0.08 + strength * 0.21);
                        d.size = 0.035f + random.nextFloat() * 0.045f;
                        d.style = random.nextInt(16); d.angle = random.nextFloat() * (float) (Math.PI * 2);
                        state.drops.add(d);
                    }
                }
            }
            if (contacts.isEmpty() && state.drops.isEmpty()
                    && state.bands.faces.stream().noneMatch(f -> f.wetness + f.previousWetness > 0.001)) continue;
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
                var mist = BUFFERS.getBuffer(TYPES[1]); var wet = BUFFERS.getBuffer(TYPES[0]);
                var sheet = BUFFERS.getBuffer(TYPES[3]); var foam = BUFFERS.getBuffer(TYPES[4]);
                var overflow = BUFFERS.getBuffer(TYPES[5]);
                var runoff = dropTextures ? BUFFERS.getBuffer(TYPES[6]) : null;
                var water = mc.getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(WATER);
                double time = (tick + partial) / 20.0;
                String shipId = ship.getUniqueId().toString();
                BlockPos.MutableBlockPos block = new BlockPos.MutableBlockPos();
                HullInteriorMap.SolidQuery solid = (x, y, z) -> {
                    var chunk = chunks.get(ChunkPos.asLong(x >> 4, z >> 4));
                    return chunk == null || chunk.getBlockState(block.set(x, y, z)).blocksMotion();
                };
                var flood = ClientFloodCache.get(shipId);
                var floodLevels = flood == null ? null : ClientFloodCache.renderLevels(shipId, tick + partial);
                for (var face : state.bands.faces) {
                    var contact = contacts.get(face.rim);
                    if (contact != null && contact.overflow() != null) {
                        var rim = face.rim;
                        var opening = contact.overflow();
                        double receiver = WaveImpactMath.receivingSurface(map, solid,
                                (x, y, z) -> floodDepth(flood, floodLevels, x, y, z), opening);
                        if (runoff != null) renderRunoff(runoff, frame, n, map, rim, contact, receiver, time, r, g, b, light);
                        if (!submerged && contact.speed() == 0) {
                            renderOverflow(overflow, frame, n, map, rim, contact, water, colour, light, time);
                            renderOuterSeam(overflow, frame, n, map, rim, water, colour, light, level, pose, world);
                        }
                    }
                    if (submerged || face.wetness + face.previousWetness <= 0.001) continue;
                    double age = state.bands.age(tick, partial);
                    renderBand(sheet, frame, n, map, face, partial, age, false, r, g, b, light);
                    renderBand(foam, frame, n, map, face, partial, age, true, r, g, b, light);
                }
                if (dropTextures) for (Drop d : state.drops) {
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

    private static double floodDepth(ClientFloodCache.ClientFlood flood, float[] levels, int x, int y, int z) {
        if (levels == null) return 0;
        int a = x - flood.minX(), b = y - flood.minY(), c = z - flood.minZ();
        if (a < 0 || b < 0 || c < 0 || a >= flood.sizeX() || b >= flood.sizeY() || c >= flood.sizeZ()) return 0;
        return FloodSurfaceMath.depth(levels[(b * flood.sizeZ() + c) * flood.sizeX() + a]);
    }

    private static void renderOverflow(VertexConsumer out, PoseStack.Pose frame, Vector3f normal, HullInteriorMap map,
            HullCrestMask.Rim rim, HullWaveContact.Contact contact, TextureAtlasSprite sprite, int colour, int light, double time) {
        double lip = contact.overflow().lipDistance();
        float r = 0.25f + 0.75f * ((colour >> 16) & 255) / 255f;
        float g = 0.25f + 0.75f * ((colour >> 8) & 255) / 255f;
        float b = 0.25f + 0.75f * (colour & 255) / 255f;
        double h1 = contact.headAt(0);
        for (int col = 0; col < 4; col++) {
            float u0 = col * 0.25f, u1 = (col + 1) * 0.25f;
            double h0 = h1;
            h1 = contact.headAt(u1);
            if (Math.max(h0, h1) < 0.002) continue;
            for (int row = 0; row < 4; row++) for (int k = 0; k < 4; k++) {
                boolean right = k == 1 || k == 2;
                float u = right ? u1 : u0;
                float v = (row + (k >= 2 ? 1 : 0)) * 0.25f;
                double head = right ? h1 : h0;
                double across = WaveSprayMath.overflowAcross(v);
                double along = rim.x() * rim.dz() - rim.z() * rim.dx() + u;
                double ripple = 0.75 + 0.25 * Math.sin(along * 7.5 - time * 8);
                double y = rim.y() + WaveSprayMath.overflowElevation(head, v);
                float alpha = (float) (Math.min(0.83, head * 9) * ripple * (1 - OceanMeshMath.smoothstep(0.45, 1, v)));
                add(out, frame, normal, map, rim.inwardX(lip + across) + (u - 0.5) * rim.dz(), y,
                        rim.inwardZ(lip + across) - (u - 0.5) * rim.dx(), sprite.getU(u * 0.5f), sprite.getV(v * 0.55f),
                        r, g, b, alpha, light);
            }
        }
    }

    /** Close the exposed edge of the clipped crest without putting water over the wall top. */
    private static void renderOuterSeam(VertexConsumer out, PoseStack.Pose frame, Vector3f normal, HullInteriorMap map,
            HullCrestMask.Rim rim, TextureAtlasSprite sprite, int colour, int light, ClientLevel level,
            double[] pose, double[] world) {
        final double outside = -0.003;
        float r = ((colour >> 16) & 255) / 255f, g = ((colour >> 8) & 255) / 255f, b = (colour & 255) / 255f;
        double x = rim.inwardX(outside), z = rim.inwardZ(outside);
        double previous = 0;
        for (int i = 0; i <= 4; i++) {
            float t = i * 0.25f;
            double y = OceanRenderer.displayedSurfaceLocalHeight(level, pose, x + (t - 0.5) * rim.dz(),
                    rim.y(), z - (t - 0.5) * rim.dx(), world);
            double height = Double.isFinite(y) ? Math.clamp(y - rim.y(), 0, WaveImpactMath.RIM_OVERFLOW) : 0;
            if (i > 0 && Math.max(previous, height) > 0.004) {
                for (int k = 0; k < 4; k++) {
                    boolean right = k == 1 || k == 2;
                    float along = right ? t : t - 0.25f;
                    boolean upper = k >= 2;
                    add(out, frame, normal, map, x + (along - 0.5) * rim.dz(),
                            rim.y() + (upper ? (right ? height : previous) : 0), z - (along - 0.5) * rim.dx(),
                            sprite.getU(along * 0.5f), sprite.getV(upper ? 0 : 0.12f), r, g, b, upper ? 0.62f : 0.32f, light);
                }
            }
            previous = height;
        }
    }

    /** Moving texture on the falling sheet as long as the top opening is feeding it. */
    private static void renderRunoff(VertexConsumer out, PoseStack.Pose frame, Vector3f n, HullInteriorMap map,
            HullCrestMask.Rim rim, HullWaveContact.Contact contact, double receiver, double time,
            float r, float g, float b, int light) {
        double head = WaveImpactMath.inflowHead(contact.head(), rim.y(), receiver);
        if (head <= 0.01 || receiver >= rim.y() - 0.01) return;
        double lip = contact.overflow().lipDistance();
        double width = 0.20 + 0.23 * Math.min(1, head / 0.25);
        double phase = (time * (0.9 + Math.min(1, head))) % 1;
        for (int row = 0; row < 6; row++) for (int col = 0; col < 4; col++) for (int k = 0; k < 4; k++) {
            double t = (row + (k >= 2 ? 1 : 0)) / 6.0;
            double across = (col + (k == 1 || k == 2 ? 1 : 0)) * 0.5 - 1;
            double side = across * width * (1 - 0.24 * t);
            double incoming = contact.headAt(0.5 + side);
            double start = rim.y() + WaveImpactMath.overflowHeight(incoming, 0.10);
            double height = FloodSurfaceMath.fallingHeight(start, receiver + 0.01, t);
            double inward = lip + 0.10 + 0.10 * (1 - (1 - t) * (1 - t));
            float u = (float) (0.48 + side / WaveSprayMath.METRES_PER_TILE);
            float v = (float) ((start - height) / WaveSprayMath.METRES_PER_TILE - phase);
            float alpha = (float) (0.83 * Math.min(1, incoming / 0.12)
                    * WaveSprayMath.ribbonFeather(across, 0.15 + 0.85 * t));
            add(out, frame, n, map, rim.inwardX(inward) + rim.dz() * side, height,
                    rim.inwardZ(inward) - rim.dx() * side, u, v, r, g, b, alpha, light);
        }
    }

    private static void renderBand(VertexConsumer out, PoseStack.Pose frame, Vector3f normal, HullInteriorMap map,
            RimSprayBands.Face f, float partial, double age, boolean foam, float r, float g, float b, int light) {
        var rim = f.rim;
        double throwProgress = 1 - Math.exp(-6 * age);
        double height = lerp(f.previousHeight, f.height, partial);
        double wet = lerp(f.previousWetness, f.wetness, partial);
        for (int col = 0; col < 4; col++) for (int row = 0; row < 4; row++) for (int k = 0; k < 4; k++) {
            double u = (col + (k == 1 || k == 2 ? 1 : 0)) * 0.25;
            double v = (row + (k >= 2 ? 1 : 0)) * 0.25;
            var neighbor = u < 0.5 ? f.before : f.after;
            double weight = Math.abs(u - 0.5);
            double otherHeight = neighbor == null ? 0 : lerp(neighbor.previousHeight, neighbor.height, partial);
            double otherWet = neighbor == null ? 0 : lerp(neighbor.previousWetness, neighbor.wetness, partial);
            double h = lerp(height, otherHeight, weight);
            double density = lerp(wet, Math.min(wet, otherWet), weight * 2);
            double nx = rim.dx(), nz = rim.dz();
            if (neighbor != null) {
                nx = lerp(nx, neighbor.rim.dx(), weight);
                nz = lerp(nz, neighbor.rim.dz(), weight);
            }
            double along = f.uvBlock + u;
            double travel = foam ? -0.16 + v * 0.08
                    : f.lipDistance + 0.015 + v * v * (0.22 + h * (0.64 + 0.65 * throwProgress));
            double rise = foam ? (0.04 + h * 0.23) * v : h * (Math.sin(v * 2.8) - 0.42 * v * v * v);
            double highlight = foam ? 0 : 0.44 * v;
            add(out, frame, normal, map, rim.x() + (u - 0.5) * rim.dz() - nx * travel,
                    rim.y() + rise - (foam || f.lipDistance == 0 ? HullWaveContact.CLEARANCE : 0),
                    rim.z() - (u - 0.5) * rim.dx() - nz * travel,
                    (float) (along * f.uvStep - throwProgress * (foam ? 0.33 : 0.22)), (float) (1 - v),
                    (float) lerp(r, 1, highlight), (float) lerp(g, 1, highlight), (float) lerp(b, 1, highlight),
                    (float) (density * (foam ? 0.78 : 0.94) * Math.min(1, v * 6)), light);
        }
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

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
            boolean atlas = texture.equals(TextureAtlas.LOCATION_BLOCKS);
            return RenderType.create("sableseas_wave_impact_" + texture.getPath(), DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS,
                    262144, false, true, CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                            .setTextureState(new TextureStateShard(texture, !atlas, atlas)).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                            .setLightmapState(LIGHTMAP).setOverlayState(OVERLAY).setCullState(cull ? CULL : NO_CULL)
                            .setDepthTestState(LEQUAL_DEPTH_TEST).setWriteMaskState(COLOR_WRITE).createCompositeState(false));
        }
    }
}
