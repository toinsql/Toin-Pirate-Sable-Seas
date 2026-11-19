package com.toin.piratesableseas.client;

import com.mojang.math.Axis;
import com.toin.piratesableseas.network.HullDamagePayload;
import com.toin.piratesableseas.registry.ModItems;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

/** Overlay damage on the two horizontal hull faces; repairs only appear on the chosen side. */
public final class HullDamageRenderer {
    private static final ResourceLocation HOLE = ResourceLocation.fromNamespaceAndPath("sableseas", "textures/environment/hull_puncture_v1.png");
    private HullDamageRenderer() {}
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || HullDamagePayload.CLIENT.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance(); if (mc.level == null) return;
        var camera = event.getCamera().getPosition(); var stack = event.getPoseStack(); var buffers = mc.renderBuffers().bufferSource();
        var poses = new HashMap<String, double[]>(); double[] world = new double[3];
        for (var d : HullDamagePayload.CLIENT.values()) {
            BlockPos pos = BlockPos.of(d.pos());
            if (!mc.level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            if (!poses.containsKey(d.shipId())) { var ship = WaterSprayRenderer.ship(mc.level, d.shipId()); if (ship == null) continue; poses.put(d.shipId(), WaterSprayRenderer.pose(ship)); }
            double[] p = poses.get(d.shipId());
            WaterSprayRenderer.world(p, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, world);
            if (camera.distanceToSqr(world[0], world[1], world[2]) > 96 * 96) continue;
            BlockPos lightPos = BlockPos.containing(world[0], world[1], world[2]);
            int light = mc.level.hasChunk(lightPos.getX() >> 4, lightPos.getZ() >> 4) ? LevelRenderer.getLightColor(mc.level, lightPos) : 0xf000f0;
            boolean wood = mc.level.getBlockState(pos).is(BlockTags.PLANKS) || mc.level.getBlockState(pos).is(BlockTags.LOGS);
            for (int side = 0; side < 2; side++) {
                Direction face = side == 0 ? d.outside() : d.outside().getOpposite();
                stack.pushPose();
                try {
                    stack.translate(world[0] - camera.x, world[1] - camera.y, world[2] - camera.z);
                    stack.mulPose(new Quaternionf((float) p[3], (float) p[4], (float) p[5], (float) p[6]));
                    stack.scale((float) p[7], (float) p[8], (float) p[9]);
                    stack.mulPose(Axis.YP.rotationDegrees(180 - face.toYRot()));
                    if (d.patched(face)) {
                        mc.getItemRenderer().renderStatic(new ItemStack(ModItems.REPAIR_PLANK.get()), ItemDisplayContext.NONE, light,
                                OverlayTexture.NO_OVERLAY, stack, buffers, mc.level, 0);
                    } else {
                        var out = buffers.getBuffer(RenderType.entityTranslucent(HOLE)); var matrix = stack.last().pose();
                        for (int i = 0; i < 4; i++) {
                            float x = i == 0 || i == 3 ? -0.48f : 0.48f, y = i < 2 ? -0.48f : 0.48f;
                            out.addVertex(matrix, x, y, -0.502f).setColor(wood ? 0.74f : 0.8f, wood ? 0.5f : 0.8f, wood ? 0.29f : 0.8f, 1)
                                    .setUv((x / 0.96f) + 0.5f, 0.5f - y / 0.96f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
                        }
                    }
                } finally { stack.popPose(); }
            }
        }
        buffers.endBatch(RenderType.entityTranslucent(HOLE));
    }
}
