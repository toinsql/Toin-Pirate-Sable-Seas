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

public class AnchorRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    private static final ThreadLocal<Boolean> STEEL_ROPE_RENDER = ThreadLocal.withInitial(() -> false);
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
            STEEL_ROPE_RENDER.set(true);
            try {
                RopeStrandRenderer.render(anchor, anchor.getBehavior(), partialTick, pose, buffers);
            } finally {
                STEEL_ROPE_RENDER.remove();
            }
        }
    }

    @Override public boolean shouldRenderOffScreen(AnchorBlockEntity anchor) { return true; }
    @Override public int getViewDistance() { return 96; }

    @Override
    public AABB getRenderBoundingBox(AnchorBlockEntity anchor) {
        if (anchor.getBehavior() != null && anchor.getBehavior().ownsRope()) {
            ClientRopeStrand rope = anchor.getBehavior().getClientStrand();
            if (rope != null && rope.getBounds() != null) return rope.getBounds().inflate(3.0);
        }
        return new AABB(anchor.getBlockPos()).inflate(1.0);
    }
}
