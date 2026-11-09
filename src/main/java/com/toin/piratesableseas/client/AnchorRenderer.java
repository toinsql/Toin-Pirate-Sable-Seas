package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.RopeStrandRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Quaternionf;
import com.toin.piratesableseas.anchor.CableGuideMath;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.core.Direction;

public class AnchorRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    private static final ThreadLocal<Boolean> STEEL_ROPE_RENDER = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<RopeRenderContext> ROPE_CONTEXT = new ThreadLocal<>();
    private record RopeRenderContext(AnchorBlockEntity anchor, float partialTick) {}
    public static final PartialModel STEEL_SEGMENT = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "block/steel_rope_segment"));
    public static final PartialModel STEEL_KNOT = PartialModel.of(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "block/steel_rope_knot"));
    public static final ModelResourceLocation ROTOR_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "block/anchor_rotor"));

    public AnchorRenderer(BlockEntityRendererProvider.Context context) {}

    public static void registerPartials() {
        // Force initialization before Flywheel collects models to bake.
    }

    public static boolean renderingSteelRope() { return STEEL_ROPE_RENDER.get(); }

    private static Vector3d attachmentWorld(AnchorBlockEntity anchor, Vec3 attachment, Vector3d fallback) {
        if (attachment == null) return fallback;
        Vector3d point = new Vector3d(attachment.x, attachment.y, attachment.z);
        if (Sable.HELPER.getContaining(anchor.getLevel(), attachment) instanceof ClientSubLevel body) {
            body.renderPose().transformPosition(point);
        }
        return point;
    }

    /** Keeps endpoints on their rendered mounts and removes transverse solver noise under tension. */
    public static List<ClientRopePoint> stabilizeRopePoints(List<ClientRopePoint> points) {
        RopeRenderContext context = ROPE_CONTEXT.get();
        if (context == null || points.size() < 2) return points;
        ClientRopeStrand rope = context.anchor().getBehavior().getClientStrand();
        if (rope == null) return points;
        float partial = context.partialTick();
        Vector3d oldStart = points.getFirst().renderPos(partial, new Vector3d());
        Vector3d oldEnd = points.getLast().renderPos(partial, new Vector3d());
        Vector3d start = attachmentWorld(context.anchor(), context.anchor().getAttachmentPoint(
                context.anchor().getBlockPos(), context.anchor().getBlockState()), oldStart);
        Vector3d end = attachmentWorld(context.anchor(), rope.endAttachment, oldEnd);
        double length = Math.max(1.0, context.anchor().getVisualRopeLength(partial) - context.anchor().getGuidedLength());
        double slack = Math.max(0.0, length - start.distance(end));
        double bendWeight = Math.min(1.0, slack / Math.max(0.25, length * 0.1));
        List<ClientRopePoint> result = new ObjectArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) {
            double fraction = (double) i / (points.size() - 1);
            Vector3d baseline = new Vector3d(oldStart).lerp(oldEnd, fraction);
            Vector3d deviation = points.get(i).renderPos(partial, new Vector3d()).sub(baseline);
            Vector3d position = new Vector3d(start).lerp(end, fraction).add(deviation.mul(bendWeight));
            result.add(new ClientRopePoint(position, new Vector3d(position), new ObjectArrayList<>()));
        }
        return result;
    }

    @Override
    public void render(AnchorBlockEntity anchor, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (anchor.getLevel() == null) return;
        Minecraft mc = Minecraft.getInstance();
        int worldLight = LevelRenderer.getLightColor(anchor.getLevel(), anchor.getBlockPos());
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        float angle = (float) (anchor.getVisualRopeLength(partialTick) * 45.0);
        pose.mulPose(Axis.YP.rotationDegrees(-angle));
        pose.translate(-0.5, 0.0, -0.5);
        BakedModel rotor = mc.getModelManager().getModel(ROTOR_MODEL);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()),
                anchor.getBlockState(), rotor, 1.0F, 1.0F, 1.0F, worldLight, overlay);
        pose.popPose();

        if (anchor.getBehavior() != null) {
            if (anchor.hasRope()) renderGuidedCable(anchor, pose, buffers, worldLight);
            STEEL_ROPE_RENDER.set(true);
            ROPE_CONTEXT.set(new RopeRenderContext(anchor, partialTick));
            try {
                RopeStrandRenderer.render(anchor, anchor.getBehavior(), partialTick, pose, buffers);
            } finally {
                STEEL_ROPE_RENDER.remove();
                ROPE_CONTEXT.remove();
            }
        }
    }

    @Override public boolean shouldRenderOffScreen(AnchorBlockEntity anchor) { return true; }

    private static void renderGuidedCable(AnchorBlockEntity anchor, PoseStack pose, MultiBufferSource buffers, int light) {
        List<CableGuideMath.Point> points = anchor.getGuideRoute().points();
        for (int i = 1; i < points.size(); i++) {
            var a = points.get(i - 1);
            var b = points.get(i);
            Vector3d direction = new Vector3d(b.x() - a.x(), b.y() - a.y(), b.z() - a.z());
            double length = direction.length();
            if (length < 1.0e-6) continue;
            direction.div(length);
            pose.pushPose();
            pose.translate(a.x() - anchor.getBlockPos().getX(), a.y() - anchor.getBlockPos().getY(), a.z() - anchor.getBlockPos().getZ());
            pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) direction.x, (float) direction.y, (float) direction.z));
            pose.translate(-0.5, 0.0, -0.5);
            pose.scale(1, (float) length, 1);
            CachedBuffers.partialFacing(STEEL_SEGMENT, anchor.getBlockState(), Direction.NORTH)
                    .light(light).renderInto(pose, buffers.getBuffer(RenderType.solid()));
            pose.popPose();
        }
    }
    @Override public int getViewDistance() { return 96; }

    @Override
    public AABB getRenderBoundingBox(AnchorBlockEntity anchor) {
        if (anchor.getBehavior() != null && anchor.getBehavior().ownsRope()) {
            ClientRopeStrand rope = anchor.getBehavior().getClientStrand();
            if (rope != null && rope.getBounds() != null) {
                AABB bounds = rope.getBounds().inflate(3.0);
                for (var point : anchor.getGuideRoute().points()) {
                    Vector3d world = attachmentWorld(anchor, new Vec3(point.x(), point.y(), point.z()), new Vector3d(point.x(), point.y(), point.z()));
                    bounds = bounds.minmax(new AABB(world.x, world.y, world.z, world.x, world.y, world.z).inflate(1));
                }
                return bounds;
            }
        }
        return new AABB(anchor.getBlockPos()).inflate(1.0);
    }
}
