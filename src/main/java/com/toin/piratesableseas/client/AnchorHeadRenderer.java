package com.toin.piratesableseas.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import com.toin.piratesableseas.anchor.AnchorSize;
import com.toin.piratesableseas.SableSeasMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

/** Renders the dedicated large model at its physical dimensions. */
public final class AnchorHeadRenderer implements BlockEntityRenderer<AnchorHeadBlockEntity> {
    public static final ModelResourceLocation LARGE_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SableSeasMod.MOD_ID, "block/anchor_head_large"));
    public AnchorHeadRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(AnchorHeadBlockEntity head, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        if (head.getAnchorSize() != AnchorSize.LARGE) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.scale(2.2F, 2.2F, 2.8F);
        pose.translate(-0.5, 0, -0.5);
        var client = Minecraft.getInstance();
        var model = client.getModelManager().getModel(LARGE_MODEL);
        client.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()),
                head.getBlockState(), model, 1.0F, 1.0F, 1.0F, light, overlay);
        pose.popPose();
    }

    @Override public boolean shouldRenderOffScreen(AnchorHeadBlockEntity head) { return head.getAnchorSize() == AnchorSize.LARGE; }
}
