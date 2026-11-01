package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.toin.piratesableseas.SableSeasMod;
import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public class AnchorRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    public static final ModelResourceLocation HEAD_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "block/anchor_head"));
    private static final ResourceLocation ROPE_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            SableSeasMod.MOD_ID, "textures/item/steel_rope.png");
    private static final float HEAD_SCALE = 0.27F;

    public AnchorRenderer(BlockEntityRendererProvider.Context context) {}

    private Vec3 headLocal(AnchorBlockEntity anchor) {
        Level level = anchor.getLevel();
        BlockPos pos = anchor.getBlockPos();
        if (level == null) return Vec3.atCenterOf(pos);
        Vec3 localStart = Vec3.atCenterOf(pos);
        Vector3d start = SableSubLevelHandler.localToWorld(level, localStart);
        Vec3 worldStart = start == null ? localStart : new Vec3(start.x, start.y, start.z);
        Vec3 headWorld = anchor.getAnchorState() == AnchorBlockEntity.State.GROUNDED
                ? anchor.getHeadWorldPosition() : worldStart.add(0, -anchor.getRopeLength(), 0);
        Vector3d localHead = SableSubLevelHandler.worldToLocal(level, headWorld, pos);
        return localHead == null ? headWorld : new Vec3(localHead.x, localHead.y, localHead.z);
    }

    @Override
    public void render(AnchorBlockEntity anchor, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = anchor.getLevel();
        if (level == null) return;
        BlockPos pos = anchor.getBlockPos();
        Vec3 end = headLocal(anchor).subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 start = new Vec3(0.5, 0.5, 0.5);
        int worldLight = LevelRenderer.getLightColor(level, pos);
        Vec3 direction = end.subtract(start);
        if (direction.lengthSqr() > 1.0e-8) {
            Vec3 axis = direction.normalize();
            Vec3 reference = Math.abs(axis.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
            Vec3 side = axis.cross(reference).normalize().scale(0.04);
            Vec3 side2 = axis.cross(side).normalize().scale(0.04);
            VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(ROPE_TEXTURE));
            ribbon(pose, vertices, start, end, side, worldLight, overlay);
            ribbon(pose, vertices, start, end, side2, worldLight, overlay);
        }
        pose.pushPose();
        pose.translate(end.x, end.y, end.z);
        Quaterniond orientation = SableSubLevelHandler.getOrientationFor(level, pos);
        if (orientation != null) pose.mulPose(new Quaternionf(orientation).conjugate());
        pose.scale(HEAD_SCALE, HEAD_SCALE, HEAD_SCALE);
        pose.translate(-0.5, -2.5 / 16.0, -0.5);
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(HEAD_MODEL);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()),
                anchor.getBlockState(), model, 1.0F, 1.0F, 1.0F, worldLight, overlay);
        pose.popPose();
    }

    private static void ribbon(PoseStack pose, VertexConsumer vertices, Vec3 start, Vec3 end, Vec3 side, int light, int overlay) {
        vertex(pose, vertices, start.subtract(side), 0, 0, light, overlay);
        vertex(pose, vertices, end.subtract(side), 0, 1, light, overlay);
        vertex(pose, vertices, end.add(side), 1, 1, light, overlay);
        vertex(pose, vertices, start.add(side), 1, 0, light, overlay);
    }

    private static void vertex(PoseStack pose, VertexConsumer vertices, Vec3 p, float u, float v, int light, int overlay) {
        vertices.addVertex(pose.last(), (float) p.x, (float) p.y, (float) p.z)
                .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(overlay).setLight(light)
                .setNormal(pose.last(), 0, 1, 0);
    }

    @Override public boolean shouldRenderOffScreen(AnchorBlockEntity anchor) { return true; }
    @Override public int getViewDistance() { return 96; }

    @Override
    public AABB getRenderBoundingBox(AnchorBlockEntity anchor) {
        Vec3 head = headLocal(anchor);
        return new AABB(anchor.getBlockPos()).minmax(new AABB(head, head)).inflate(1.0);
    }
}
