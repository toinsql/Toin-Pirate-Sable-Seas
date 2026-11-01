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
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Places a newly assembled anchor head under its mount when the area is clear. */
public final class AnchorReleasePlacement {
    private AnchorReleasePlacement() {}

    public static boolean align(ServerLevel level, AnchorBlockEntity mount, ServerSubLevel headBody,
            ServerRopeStrand strand) {
        if (strand == null || strand.isActive()) return false;
        RopeAttachment end = strand.getAttachment(RopeAttachmentPoint.END);
        if (end == null || !headBody.getUniqueId().equals(end.subLevelID())) return false;
        BlockPos headPos = end.blockAttachment();
        if (!(level.getBlockEntity(headPos) instanceof AnchorHeadBlockEntity head)) return false;

        Vec3 startLocal = mount.getAttachmentPoint(mount.getBlockPos(), mount.getBlockState());
        Vec3 start = Sable.HELPER.projectOutOfSubLevel(level, startLocal);
        Vec3 eye = head.getAttachmentPoint(headPos, head.getBlockState());
        Vector3d oldEye = headBody.logicalPose().transformPosition(new Vector3d(eye.x, eye.y, eye.z));
        Vector3d newEye = new Vector3d(start.x, start.y - 1.0, start.z);
        Vector3d delta = new Vector3d(newEye).sub(oldEye);

        // Includes the complete exported head model, which extends outside its block.
        BoundingBox3d bounds = new BoundingBox3d(headPos.getX() - 0.25, headPos.getY() + 0.125,
                headPos.getZ() + 0.375, headPos.getX() + 1.25, headPos.getY() + 1.875,
                headPos.getZ() + 0.625).transform(headBody.logicalPose()).move(delta.x, delta.y, delta.z);
        AABB target = box(bounds).deflate(0.001);
        if (target.minY < level.getMinBuildHeight() || target.maxY > level.getMaxBuildHeight()
                || !level.hasChunkAt(BlockPos.containing(target.minX, target.minY, target.minZ))
                || !level.hasChunkAt(BlockPos.containing(target.maxX, target.maxY, target.maxZ))
                || level.getBlockCollisions(null, target).iterator().hasNext()) return false;

        var container = SubLevelContainer.getContainer(level);
        if (container == null) return false;
        for (SubLevel other : container.queryIntersecting(new BoundingBox3d(target))) {
            if (other == headBody || other.isRemoved()) continue;
            AABB local = box(new BoundingBox3d(target).transformInverse(other.logicalPose()));
            if (level.getBlockCollisions(null, local).iterator().hasNext()) return false;
        }

        RigidBodyHandle handle = RigidBodyHandle.of(headBody);
        if (!handle.isValid() || strand.getPoints().size() < 2) return false;
        Vector3d position = new Vector3d(headBody.logicalPose().position()).add(delta);
        handle.teleport(position, headBody.logicalPose().orientation());
        headBody.logicalPose().position().set(position);
        headBody.updateLastPose();
        while (strand.getPoints().size() > 2) strand.removeFirstPoint();
        strand.getPoints().get(0).set(start.x, start.y, start.z);
        strand.getPoints().get(1).set(newEye);
        strand.updateFirstSegmentExtension(1.0);
        return true;
    }

    private static AABB box(BoundingBox3d bounds) {
        return new AABB(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
    }
}
