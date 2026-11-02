package com.toin.piratesableseas.client;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import com.toin.piratesableseas.registry.ModItems;
import dev.ryanhcode.sable.Sable;
import dev.simulated_team.simulated.service.SimConfigService;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Client-only preview of the two endpoints selected with a steel coupling. */
final class SteelRopeSelection {
    private static final Color GOLD = new Color(0xffc45e);
    private static final Color VALID = new Color(0xa4e66d);
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(1.0F, 0.65F, 0.18F), 1.0F);

    private SteelRopeSelection() {}

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        Level level = mc.level;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = mc.player.getItemInHand(hand);
            if (!stack.is(ModItems.STEEL_ROPE.get())) continue;
            CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (!data.contains("SableSeasRopePos")
                    || !level.dimension().location().toString().equals(data.getString("SableSeasRopeDimension"))) continue;
            BlockPos selected = BlockPos.of(data.getLong("SableSeasRopePos"));
            Vec3 first = selected.getCenter();
            Outliner.getInstance().chaseAABB("sableseas_steel_rope_start", new AABB(first, first))
                    .colored(GOLD).lineWidth(1.0F / 3.0F).disableLineNormals();

            double range = (Double) SimConfigService.INSTANCE.server().blocks.maxRopeRange.get();
            Vec3 target = mc.player.getEyePosition().add(mc.player.getViewVector(1.0F).scale(5.0));
            if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                target = hit.getLocation();
                BlockEntity a = level.getBlockEntity(selected);
                BlockEntity b = level.getBlockEntity(hit.getBlockPos());
                boolean compatible = a instanceof AnchorBlockEntity mount && b instanceof AnchorHeadBlockEntity head
                        && !mount.hasRope() && head.getBehavior() != null && !head.getBehavior().isAttached()
                        || b instanceof AnchorBlockEntity otherMount && a instanceof AnchorHeadBlockEntity otherHead
                        && !otherMount.hasRope() && otherHead.getBehavior() != null && !otherHead.getBehavior().isAttached();
                if (compatible && Sable.HELPER.distanceSquaredWithSubLevels(level, first, target) < range * range) {
                    Vec3 center = hit.getBlockPos().getCenter();
                    Outliner.getInstance().chaseAABB("sableseas_steel_rope_target", new AABB(center, center))
                            .colored(VALID).lineWidth(1.0F / 3.0F).disableLineNormals();
                }
            }
            Vec3 worldFirst = Sable.HELPER.projectOutOfSubLevel(level, first);
            Vec3 worldTarget = Sable.HELPER.projectOutOfSubLevel(level, target);
            Vec3 difference = worldTarget.subtract(worldFirst);
            if (difference.lengthSqr() > range * range) worldTarget = worldFirst.add(difference.normalize().scale(range));
            for (int i = 0; i < 4; i++) {
                Vec3 point = worldFirst.lerp(worldTarget, level.random.nextFloat());
                level.addParticle(DUST, point.x, point.y, point.z, 0.0, 0.0, 0.0);
            }
            return;
        }
    }
}
