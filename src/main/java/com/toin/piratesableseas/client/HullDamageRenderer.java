package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.ClientFloodCache;
import com.toin.piratesableseas.network.HullDamagePayload;
import com.toin.piratesableseas.network.HullLeakPayload;
import com.toin.piratesableseas.registry.ModItems;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** The decal, repair and leak all use the same Sable render transform and face anchor. */
public final class HullDamageRenderer {
    private static final RenderType HOLE = RenderType.entityTranslucent(
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png"));
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource.immediate(new ByteBufferBuilder(32768));
    private static final Map<Long, Leak> LEAKS = new HashMap<>();
    private static final ArrayList<LeakDraw> LEAK_EFFECTS = new ArrayList<>();
    private record Leak(String shipId, HullLeakMath.Pressure pressure) {}
    private record LeakDraw(PoseStack.Pose frame, ClientSubLevel ship, HullLeakRenderer.Pool pool, Vec3 source,
                            Direction face, double pressure, double time, float aperture, int light, BlockPos lightPos) {}

    private HullDamageRenderer() {}

    public static void clear() {
        LEAKS.clear();
        LEAK_EFFECTS.clear();
    }

    public static void refreshLeak(HullLeakPayload packet) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        var damage = HullDamagePayload.CLIENT.get(packet.pos());
        if (damage == null || !damage.leaks() || !damage.shipId().equals(packet.shipId())) return;
        double tick = level.getGameTime();
        Leak old = LEAKS.get(packet.pos());
        var pressure = old != null && old.shipId.equals(packet.shipId())
                ? old.pressure.refresh(tick, packet.head())
                : new HullLeakMath.Pressure(tick, 0, packet.head());
        LEAKS.put(packet.pos(), new Leak(packet.shipId(), pressure));
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            renderLeakEffects(event);
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        LEAK_EFFECTS.clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double time = mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        LEAKS.entrySet().removeIf(entry -> {
            var damage = HullDamagePayload.CLIENT.get(entry.getKey());
            Leak leak = entry.getValue();
            return damage == null || !damage.leaks() || !damage.shipId().equals(leak.shipId) || leak.pressure.expired(time);
        });
        if (HullDamagePayload.CLIENT.isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack stack = event.getPoseStack();
        Map<String, ClientSubLevel> ships = new HashMap<>();
        Map<String, Matrix4f> matrices = new HashMap<>();
        Map<String, HullLeakRenderer.Pool> pools = new HashMap<>();
        for (Object candidate : SableSubLevelHandler.getClientSubLevels(mc.level)) {
            if (candidate instanceof ClientSubLevel ship && ship.getPlot() != null && ship.getRenderData() != null
                    && !SableSubLevelHandler.isRemoved(ship)) ships.put(ship.getUniqueId().toString(), ship);
        }
        try {
            for (var damage : HullDamagePayload.CLIENT.values()) {
                ClientSubLevel ship = ships.get(damage.shipId());
                if (ship == null) continue;
                BlockPos pos = BlockPos.of(damage.pos());
                BlockState state = plotState(ship, pos);
                if (state == null || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(damage.blockId())) continue;
                var displayed = ship.renderPose();
                Vec3 world = displayed.transformPosition(Vec3.atCenterOf(pos));
                if (camera.distanceToSqr(world) > 96 * 96) continue;
                var lightPos = BlockPos.containing(world);
                int light = mc.level.hasChunk(lightPos.getX() >> 4, lightPos.getZ() >> 4)
                        ? LevelRenderer.getLightColor(mc.level, lightPos) : LightTexture.FULL_BRIGHT;
                boolean wood = state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS);
                var shape = state.getShape(mc.level, pos);
                if (shape.isEmpty()) continue;
                var boxes = shape.toAabbs();
                var pivot = displayed.rotationPoint();
                Matrix4f nativeMatrix = matrices.computeIfAbsent(damage.shipId(),
                        key -> ship.getRenderData().getTransformation(camera.x, camera.y, camera.z));
                Leak leak = LEAKS.get(damage.pos());
                stack.pushPose();
                try {
                    stack.mulPose(FloodRenderMath.anchored(new Matrix4f(nativeMatrix), pos.getX(), pos.getY(), pos.getZ(),
                            pivot.x(), pivot.y(), pivot.z()));
                    for (int side = 0; side < 2; side++) {
                        Direction face = side == 0 ? damage.outside() : damage.outside().getOpposite();
                        AABB bounds = faceBox(boxes, face);
                        double x = (bounds.minX + bounds.maxX) * 0.5;
                        double y = (bounds.minY + bounds.maxY) * 0.5;
                        double z = (bounds.minZ + bounds.maxZ) * 0.5;
                        double plane = facePlane(bounds, face);
                        if (face.getAxis() == Direction.Axis.X) x = plane;
                        else z = plane;
                        float width = (float) (face.getAxis() == Direction.Axis.X ? bounds.getZsize() : bounds.getXsize());
                        float height = (float) bounds.getYsize();
                        stack.pushPose();
                        try {
                            stack.translate(x, y, z);
                            stack.mulPose(Axis.YP.rotationDegrees(180 - face.toYRot()));
                            if (damage.patched(face)) {
                                stack.translate(0, 0, 0.498);
                                float fit=Math.min(width,height);
                                stack.scale(fit,fit,1);
                                stack.mulPose(Axis.ZP.rotationDegrees(damage.rotation(face)));
                                mc.getItemRenderer().renderStatic(new ItemStack(damage.thermal(face)?com.toin.piratesableseas.hull.NavalParts.PATCH.get():ModItems.REPAIR_PLANK.get()), ItemDisplayContext.NONE, light,
                                        OverlayTexture.NO_OVERLAY, stack, BUFFERS, mc.level, 0);
                            } else {
                                drawHole(stack.last(), width, height, wood, light,damage.grade());
                                if (side == 1 && leak != null && damage.leaks()) {
                                    Vec3 source = new Vec3(pos.getX() + x, pos.getY() + y, pos.getZ() + z);
                                    var pool = pools.computeIfAbsent(damage.shipId(), id -> {
                                        var flood = ClientFloodCache.get(id);
                                        return flood == null ? null : new HullLeakRenderer.Pool(flood, ClientFloodCache.renderLevels(id, time));
                                    });
                                    LEAK_EFFECTS.add(new LeakDraw(stack.last().copy(), ship, pool, source, face,
                                            leak.pressure.at(time), time, Math.min(width, height), light, lightPos));
                                }
                            }
                        } finally {
                            stack.popPose();
                        }
                    }
                } finally {
                    stack.popPose();
                }
            }
        } finally {
            // Do not leave the item or decal queued for another renderer's matrices/state.
            BUFFERS.endBatch();
        }
    }

    private static void renderLeakEffects(RenderLevelStageEvent event) {
        if (LEAK_EFFECTS.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        try {
            if (level == null) return;
            Vec3 camera = event.getCamera().getPosition();
            for (var draw : LEAK_EFFECTS) {
                HullLeakRenderer.draw(BUFFERS, draw.frame, level, draw.ship, draw.pool, draw.source, draw.face,
                        draw.pressure, draw.time, draw.aperture, draw.light, draw.lightPos, camera);
            }
        } finally {
            LEAK_EFFECTS.clear();
            BUFFERS.endBatch();
        }
    }

    static BlockState plotState(ClientSubLevel ship, BlockPos pos) {
        var plot = ship.getPlot();
        var chunk = plot.getChunk(plot.toLocal(new ChunkPos(pos)));
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    private static double facePlane(AABB box, Direction face) {
        return switch (face) {
            case NORTH -> box.minZ;
            case SOUTH -> box.maxZ;
            case WEST -> box.minX;
            case EAST -> box.maxX;
            default -> throw new IllegalArgumentException("Expected horizontal face");
        };
    }

    private static AABB faceBox(java.util.List<AABB> boxes, Direction face) {
        AABB best = boxes.getFirst();
        double sign = face.getAxisDirection().getStep();
        for (int i = 1; i < boxes.size(); i++) {
            AABB box = boxes.get(i);
            double difference = (facePlane(box, face) - facePlane(best, face)) * sign;
            if (difference > 0 || (difference == 0 && faceArea(box, face) > faceArea(best, face))) best = box;
        }
        return best;
    }

    private static double faceArea(AABB box, Direction face) {
        return box.getYsize() * (face.getAxis() == Direction.Axis.X ? box.getZsize() : box.getXsize());
    }

    // One texel per sixteenth, clipped in face space rather than stretched over slabs.
    private static final String[] CUT={
        "  2     1   ","   21 12    ","  1233322  1","12233333321 ",
        " 233333332  ","123333333321"," 2333333332 "," 123333332  ",
        "  223333221 "," 1 12122  1 ","   1   2    "};
    private static final int[] TIMBER={0,0xda9d55,0x603422,0x1b1011};
    private static final int[] ROCK={0,0xaba39a,0x514c49,0x18171d};
    private static void drawHole(PoseStack.Pose frame,float width,float height,boolean wood,int light,int grade) {
        var out=BUFFERS.getBuffer(HOLE);
        for(int row=0;row<CUT.length;row++)for(int col=0;col<CUT[row].length();col++){
            char mark=CUT[row].charAt(col);
            if(mark==' ' || Math.abs(col-5.5)+Math.abs(row-5)>5+grade)continue;
            int color=(wood?TIMBER:ROCK)[mark-'0'];
            float x=(col-6)/16f,y=(5-row)/16f;
            if(x<-.5f*width || x+.0625f>.5f*width || y<-.5f*height || y+.0625f>.5f*height)continue;
            for(int i=0;i<4;i++){
                int u=i<2?0:1,v=i==1||i==2?1:0;
                out.addVertex(frame.pose(),x+u/16f,y+v/16f,-.002f)
                        .setColor(0xff000000|color).setUv(.5f,.5f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(frame,0,0,-1);
            }
        }
    }
}
