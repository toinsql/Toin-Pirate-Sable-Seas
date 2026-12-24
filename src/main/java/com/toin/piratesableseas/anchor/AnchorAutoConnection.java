package com.toin.piratesableseas.anchor;

import com.toin.piratesableseas.registry.ModBlocks;
import com.toin.piratesableseas.registry.ModItems;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Builds the same physical connection as the two-click Steel Rope interaction. */
final class AnchorAutoConnection {
    private AnchorAutoConnection() {}

    /** The same for a crew that brings its own rope. */
    static boolean rig(ServerLevel level, AnchorBlockEntity mount, AnchorHeadBlock head) {
        var hand = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        hand.getAbilities().instabuild = true;
        hand.getInventory().setItem(9, new ItemStack(ModItems.STEEL_ROPE.get()));
        connect(level, mount, hand, new ItemStack(head));
        hand.getInventory().clearContent();
        return mount.hasRope();
    }

    static String connect(ServerLevel level, AnchorBlockEntity mount, Player player, ItemStack anchorStack) {
        if (mount.hasRope()) return "This capstan already has an anchor connected";
        if (!(anchorStack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof AnchorHeadBlock anchorBlock)) {
            return "Hold an anchor head";
        }
        AnchorSize size = anchorBlock.getAnchorSize();
        ItemStack rope = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.is(ModItems.STEEL_ROPE.get())) {
                rope = candidate;
                break;
            }
        }
        if (rope.isEmpty()) return "You need a Steel Rope in your inventory";
        var route = mount.getGuideRoute();
        if (!route.valid()) return "Align the cable guide openings first";
        Vec3 start = Sable.HELPER.projectOutOfSubLevel(level,
                mount.getAttachmentPoint(mount.getBlockPos(), mount.getBlockState()));
        SubLevel mountBody = Sable.HELPER.getContaining(level, mount.getBlockPos());
        // On a heeling ship the space below the outlet overlaps the capstan's own base.
        var guideBlocks = new java.util.ArrayList<>(route.guides().stream()
                .map(cell -> new BlockPos(cell.x(), cell.y(), cell.z())).toList());
        guideBlocks.add(mount.getBlockPos());
        double freeLength = 1.0;
        Vec3 eye = null;
        BlockPos placement = null;
        double availableLength = com.toin.piratesableseas.item.SteelRopeStats.MAX_ROPE_LENGTH - route.length();
        for (; freeLength <= availableLength; freeLength += 0.25) {
            Vec3 candidate = start.add(0, -freeLength, 0);
            // Only the newest stretch: a long box would grow sideways when turned into a heeling ship's space.
            AABB ropeSpace = new AABB(start.x - 0.04, candidate.y, start.z - 0.04,
                    start.x + 0.04, candidate.y + (freeLength == 1.0 ? 0.999 : 0.25), start.z + 0.04);
            // A blocked passage cannot be bypassed by spawning farther below it.
            if (!AnchorReleasePlacement.hasClearSpace(level, ropeSpace, null, mountBody, guideBlocks)) break;
            AABB target = size.modelBounds().move(candidate.x - 0.5, candidate.y - size.eyeHeight(), candidate.z - 0.5).deflate(0.001);
            BlockPos candidateBlock = BlockPos.containing(candidate.x - 0.5,
                    candidate.y - size.eyeHeight(), candidate.z - 0.5);
            BlockState candidateState = level.getBlockState(candidateBlock);
            if (AnchorReleasePlacement.hasClearSpace(level, target, null, mountBody, guideBlocks)
                    && (candidateState.isAir() || candidateState.getBlock() instanceof LiquidBlock
                    && candidateState.getFluidState().is(FluidTags.WATER))) {
                eye = candidate;
                placement = candidateBlock;
                break;
            }
        }
        if (eye == null || !level.mayInteract(player, placement) || !player.mayBuild()) {
            return "Clear space below the capstan or cable guide outlet first";
        }
        return place(level, mount, player, anchorStack, rope, anchorBlock, placement, freeLength);
    }

    private static String place(ServerLevel level, AnchorBlockEntity mount, Player player,
            ItemStack anchorStack, ItemStack rope, AnchorHeadBlock anchorBlock, BlockPos placement, double freeLength) {
        BlockPos cleanupPos = placement;
        boolean placed = false;
        boolean ropeCreated = false;
        boolean connected = false;
        BlockState originalState = level.getBlockState(placement);
        try {
            if (!level.setBlock(placement, anchorBlock.defaultBlockState(), 3)) {
                return "Could not place the anchor head";
            }
            placed = true;
            if (!(level.getBlockEntity(placement) instanceof AnchorHeadBlockEntity head)) {
                return "Could not create the anchor head";
            }
            if (!mount.getBehavior().createRope(head.getBehavior(), !player.hasInfiniteMaterials())) {
                return "Could not connect the Steel Rope";
            }
            ropeCreated = true;
            var body = SubLevelAssemblyHelper.assembleBlocks(level, placement, List.of(placement),
                    new BoundingBox3i(placement, placement));
            var strand = mount.getBehavior().getOwnedStrand();
            if (strand != null && strand.getAttachment(RopeAttachmentPoint.END) != null) {
                cleanupPos = strand.getAttachment(RopeAttachmentPoint.END).blockAttachment();
            }
            if (body == null || !AnchorReleasePlacement.align(level, mount, body, strand, freeLength)) {
                return "Could not position the anchor; clear space below the outlet first";
            }
            mount.onRopeConnected();
            if (!player.hasInfiniteMaterials()) {
                anchorStack.shrink(1);
                rope.shrink(1);
            }
            level.playSound(null, placement, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            connected = true;
            return "Anchor connected below the capstan";
        } catch (Throwable ignored) {
            return "Could not create the physical anchor head";
        } finally {
            if (!connected) {
                if (ropeCreated) mount.getBehavior().destroyRope(null, null, false);
                if (placed) level.removeBlock(cleanupPos, false);
            }
            if (placed && !originalState.isAir() && level.isEmptyBlock(placement)) {
                level.setBlock(placement, originalState, 3);
            }
        }
    }
}
