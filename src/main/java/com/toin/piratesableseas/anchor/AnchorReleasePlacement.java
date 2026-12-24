package com.toin.piratesableseas.anchor;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Vector3d;

/** Places a newly assembled anchor head under its mount when the area is clear. */
public final class AnchorReleasePlacement {
    private AnchorReleasePlacement() {}

    public static boolean align(ServerLevel level, AnchorBlockEntity mount, ServerSubLevel headBody,
            ServerRopeStrand strand) {
        return align(level, mount, headBody, strand, 1.0);
    }

    static boolean align(ServerLevel level, AnchorBlockEntity mount, ServerSubLevel headBody,
            ServerRopeStrand strand, double freeLength) {
        if (strand == null || strand.isActive()) return false;
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null || !headBody.getUniqueId().equals(end.subLevelID())) return false;
        BlockPos headPos = end.blockAttachment();
        if (!(level.getBlockEntity(headPos) instanceof AnchorHeadBlockEntity head)) return false;

        Vec3 startLocal = mount.getAttachmentPoint(mount.getBlockPos(), mount.getBlockState());
        Vec3 start = Sable.HELPER.projectOutOfSubLevel(level, startLocal);
        Vec3 eye = head.getAttachmentPoint(headPos, head.getBlockState());
        Vector3d oldEye = headBody.logicalPose().transformPosition(new Vector3d(eye.x, eye.y, eye.z));
        Vector3d newEye = new Vector3d(start.x, start.y - freeLength, start.z);
        Vector3d delta = new Vector3d(newEye).sub(oldEye);

        // Includes the complete exported head model, which extends outside its block.
        AABB model = head.getAnchorSize().modelBounds().move(headPos);
        BoundingBox3d bounds = new BoundingBox3d(model).transform(headBody.logicalPose()).move(delta.x, delta.y, delta.z);
        AABB target = box(bounds).deflate(0.001);
        var route = mount.getGuideRoute();
        var ignoredGuides = new java.util.ArrayList<>(route.guides().stream()
                .map(cell -> new BlockPos(cell.x(), cell.y(), cell.z())).toList());
        ignoredGuides.add(mount.getBlockPos());
        SubLevel mountBody = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, mount.getBlockPos());
        if (!hasClearSpace(level, target, headBody, mountBody, ignoredGuides)) return false;

        RigidBodyHandle handle = RigidBodyHandle.of(headBody);
        if (!handle.isValid() || strand.getPoints().size() < 2) return false;
        Vector3d position = new Vector3d(headBody.logicalPose().position()).add(delta);
        handle.teleport(position, headBody.logicalPose().orientation());
        headBody.logicalPose().position().set(position);
        headBody.updateLastPose();
        while (strand.getPoints().size() > 2) strand.removeFirstPoint();
        strand.getPoints().get(0).set(start.x, start.y, start.z);
        strand.getPoints().get(1).set(newEye);
        // Keep native rope links at their usual one-block spacing.
        int segments = (int) Math.ceil(freeLength);
        for (int i = 1; i < segments; i++) {
            strand.addPoint(new Vector3d(start.x, start.y, start.z));
        }
        double extension = freeLength - (segments - 1);
        for (int i = 1; i < strand.getPoints().size(); i++) {
            strand.getPoints().get(i).set(start.x, start.y - extension - (i - 1), start.z);
        }
        strand.updateFirstSegmentExtension(extension);
        return true;
    }

    static boolean hasClearSpace(ServerLevel level, AABB target, SubLevel ignoredBody) {
        return hasClearSpace(level, target, ignoredBody, null, java.util.List.of());
    }

    static boolean hasClearSpace(ServerLevel level, AABB target, SubLevel ignoredBody, SubLevel routeBody,
            Collection<BlockPos> ignoredLocalBlocks) {
        if (target.minY < level.getMinBuildHeight() || target.maxY > level.getMaxBuildHeight()
                || !level.hasChunkAt(BlockPos.containing(target.minX, target.minY, target.minZ))
                || !level.hasChunkAt(BlockPos.containing(target.maxX, target.maxY, target.maxZ))
                || hasBlockCollision(level, target, null, true, java.util.List.of())) return false;

        var container = SubLevelContainer.getContainer(level);
        if (container == null) return true;
        for (SubLevel other : container.queryIntersecting(new BoundingBox3d(target))) {
            if (other == ignoredBody || other.isRemoved()) continue;
            AABB local = box(new BoundingBox3d(target).transformInverse(other.logicalPose()));
            if (!level.hasChunkAt(BlockPos.containing(local.minX, local.minY, local.minZ))
                    || !level.hasChunkAt(BlockPos.containing(local.maxX, local.maxY, local.maxZ))
                    || hasBlockCollision(level, local, null, false,
                            other == routeBody ? ignoredLocalBlocks : java.util.List.of())) return false;
        }

        return true;
    }

    private static boolean hasBlockCollision(ServerLevel level, AABB bounds, SubLevel skippedSubLevel,
            boolean skipAllSubLevelCells, Collection<BlockPos> ignoredLocalBlocks) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
                BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ))) {
            if (ignoredLocalBlocks.contains(pos)) continue;
            SubLevel containing = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, pos);
            if (skipAllSubLevelCells && containing != null
                    || skippedSubLevel != null && containing == skippedSubLevel) continue;
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, CollisionContext.empty());
            for (AABB collision : shape.toAabbs()) {
                if (collision.move(pos).intersects(bounds)) return true;
            }
        }
        return false;
    }

    private static AABB box(BoundingBox3d bounds) {
        return new AABB(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
    }
}
