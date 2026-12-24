package com.toin.piratesableseas.anchor;

import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachmentPoint;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import net.minecraft.world.level.Level;

/** Tells the anchor cable from the other ropes, so that a mod changing all of them leaves it alone. */
public final class AnchorRope {
    /** Simulated's rope radius, as its constructor passes it. */
    public static double radius;
    public static double thin;

    private AnchorRope() {}

    public static boolean holds(RopePhysicsObject rope, Level level) {
        if (!(rope instanceof ServerRopeStrand strand)) return false;
        RopeAttachment start = strand.getAttachment(RopeAttachmentPoint.START);
        return start != null && level.getBlockEntity(start.blockAttachment()) instanceof AnchorBlockEntity;
    }
}
