package com.toin.piratesableseas.item;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import com.toin.piratesableseas.anchor.AnchorReleasePlacement;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

public class SteelRopeItem extends Item {
    public SteelRopeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = context.getItemInHand();
        if (player.isShiftKeyDown()) {
            if (!context.getLevel().isClientSide) clearSelection(stack);
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        BlockEntity clicked = context.getLevel().getBlockEntity(context.getClickedPos());
        if (!(clicked instanceof AnchorBlockEntity) && !(clicked instanceof AnchorHeadBlockEntity)) return InteractionResult.PASS;
        if (context.getLevel().isClientSide) return InteractionResult.SUCCESS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.FAIL;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String dimension = level.dimension().location().toString();
        if (!tag.contains("SableSeasRopePos") || !dimension.equals(tag.getString("SableSeasRopeDimension"))) {
            BlockPos pos = context.getClickedPos();
            CustomData.update(DataComponents.CUSTOM_DATA, stack, data -> {
                data.putLong("SableSeasRopePos", pos.asLong());
                data.putString("SableSeasRopeDimension", dimension);
            });
            player.displayClientMessage(Component.literal("Select the other anchor component"), true);
            return InteractionResult.CONSUME;
        }
        BlockPos firstPos = BlockPos.of(tag.getLong("SableSeasRopePos"));
        clearSelection(stack);
        BlockEntity first = level.getBlockEntity(firstPos);
        AnchorBlockEntity mount = first instanceof AnchorBlockEntity a ? a : clicked instanceof AnchorBlockEntity a ? a : null;
        AnchorHeadBlockEntity head = first instanceof AnchorHeadBlockEntity a ? a : clicked instanceof AnchorHeadBlockEntity a ? a : null;
        if (mount == null || head == null || mount.hasRope() || head.getBehavior().isAttached()) {
            player.displayClientMessage(Component.literal("Select an unconnected anchor and anchor head"), true);
            return InteractionResult.CONSUME;
        }
        RopeStrandHolderBehavior holder = mount.getBehavior();
        if (!mount.getGuideRoute().valid()) {
            player.displayClientMessage(Component.literal("Align the cable guide openings; the route must fit within 48 blocks"), true);
            return InteractionResult.CONSUME;
        }
        var outlet = Sable.HELPER.projectOutOfSubLevel(level, mount.getAttachmentPoint(mount.getBlockPos(), mount.getBlockState()));
        var headEye = Sable.HELPER.projectOutOfSubLevel(level, head.getAttachmentPoint(head.getBlockPos(), head.getBlockState()));
        if (outlet.distanceTo(headEye) + mount.getGuideRoute().length() > SteelRopeStats.MAX_ROPE_LENGTH) {
            player.displayClientMessage(Component.literal("The cable route exceeds the Steel Rope's 48-block limit"), true);
            return InteractionResult.CONSUME;
        }
        if (!holder.createRope(head.getBehavior(), !player.hasInfiniteMaterials())) {
            player.displayClientMessage(Component.literal("Anchor components are too far apart or cannot be connected"), true);
            return InteractionResult.CONSUME;
        }
        try {
            BlockPos headPos = head.getBlockPos();
            SubLevel containing = Sable.HELPER.getContaining(level, headPos);
            var bounds = containing == null ? null : containing.getPlot().getBoundingBox();
            boolean standalone = containing instanceof ServerSubLevel && bounds != null
                    && bounds.minX() == headPos.getX() && bounds.maxX() == headPos.getX()
                    && bounds.minY() == headPos.getY() && bounds.maxY() == headPos.getY()
                    && bounds.minZ() == headPos.getZ() && bounds.maxZ() == headPos.getZ();
            ServerSubLevel body = standalone ? (ServerSubLevel) containing
                    : SubLevelAssemblyHelper.assembleBlocks(level, headPos, List.of(headPos), new BoundingBox3i(headPos, headPos));
            if (body == null) throw new IllegalStateException("Anchor head assembly failed");
            boolean aligned = AnchorReleasePlacement.align(level, mount, body, holder.getOwnedStrand());
            mount.onRopeConnected();
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
            player.displayClientMessage(Component.literal(aligned ? "Anchor head connected below the mount"
                    : "Anchor connected; clear space below the mount and reconnect to align"), true);
        } catch (Throwable ignored) {
            holder.destroyRope(null, null, false);
            player.displayClientMessage(Component.literal("Could not create the physical anchor head"), true);
        }
        return InteractionResult.CONSUME;
    }

    private static void clearSelection(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove("SableSeasRopePos");
            tag.remove("SableSeasRopeDimension");
        });
    }
}
