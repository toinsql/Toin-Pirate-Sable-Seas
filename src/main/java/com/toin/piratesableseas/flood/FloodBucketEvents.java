package com.toin.piratesableseas.flood;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Vector3d;

/** Server-side bucket interaction with the simulated flood grid. */
public final class FloodBucketEvents {
    private FloodBucketEvents() {}

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (tryScoop(event, null)) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (tryScoop(event, event.getHitVec())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean tryScoop(PlayerInteractEvent event, BlockHitResult clicked) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || !player.getItemInHand(event.getHand()).is(Items.BUCKET)) return false;
        ServerLevel level = player.serverLevel();
        double x = player.getX(), y = player.getY() + 0.1, z = player.getZ();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1.0f).scale(4.5));
        BlockHitResult hit = clicked != null ? clicked : level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Object targetShip = null;
        String id = null;
        BlockPos cell = null;
        if (hit.getType() == HitResult.Type.BLOCK) {
            try {
                var containing = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, hit.getBlockPos());
                if (containing != null) {
                    targetShip = containing;
                    id = containing.getUniqueId().toString();
                    // Sable's block hit position and direction are already plot-local.
                    cell = hit.getBlockPos().relative(hit.getDirection());
                }
            } catch (Throwable ignored) {}
        }
        if (targetShip == null) {
            HullInteriorQuery.FloodShip ship = HullInteriorQuery.findFloodShip(level, x, y, z);
            if (ship != null) {
                Vector3d local = SableSubLevelHandler.worldToLocal(ship.sublevel(), x, y, z);
                if (local == null || !local.isFinite()) return false;
                id = ship.shipId(); cell = BlockPos.containing(local.x, local.y, local.z);
            } else cell = hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().relative(hit.getDirection()) : player.blockPosition();
        }
        boolean scooped = id != null && ShipFloodManager.scoop(level, id, cell.getX(), cell.getY(), cell.getZ());
        if (!scooped) scooped = SurfaceFloodData.scoop(level, cell);
        if (!scooped) {
            if (id == null) return false;
            player.displayClientMessage(Component.literal("No water here"), true);
            return true;
        }

        InteractionHand hand = event.getHand();
        ItemStack filled = ItemUtils.createFilledResult(player.getItemInHand(hand), player, new ItemStack(Items.WATER_BUCKET));
        player.setItemInHand(hand, filled);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0f, 1.0f);
        player.swing(hand, true);
        return true;
    }
}
