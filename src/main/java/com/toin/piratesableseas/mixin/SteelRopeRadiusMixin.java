package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorRope;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Reads Simulated's own rope radius before a mod that thickens every rope changes it. */
@Mixin(value = ServerRopeStrand.class, remap = false, priority = 500)
public abstract class SteelRopeRadiusMixin {
    @ModifyArg(method = "<init>(Ljava/util/UUID;Ljava/util/Collection;)V", at = @At(value = "INVOKE",
            target = "Ldev/ryanhcode/sable/api/physics/object/rope/RopePhysicsObject;<init>(Ljava/util/Collection;D)V"),
            index = 1, require = 0)
    private static double sableseas$ropeRadius(double radius) {
        return AnchorRope.radius = radius;
    }
}
