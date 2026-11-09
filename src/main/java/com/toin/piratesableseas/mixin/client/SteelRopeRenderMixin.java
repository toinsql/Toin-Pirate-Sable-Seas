package com.toin.piratesableseas.mixin.client;

import com.toin.piratesableseas.client.AnchorRenderer;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.RopeStrandRenderer;
import dev.simulated_team.simulated.index.SimPartialModels;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopePoint;
import java.util.List;

/** Changes only anchor-owned rope models while keeping Simulated's renderer. */
@Mixin(value = RopeStrandRenderer.class, remap = false)
public abstract class SteelRopeRenderMixin {
    @ModifyArg(method = "render", at = @At(value = "INVOKE",
            target = "Ldev/simulated_team/simulated/content/blocks/rope/strand/client/RopeStrandRenderer;buildRenderPoints(FLjava/util/List;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"), index = 1)
    private static List<ClientRopePoint> sableseas$stabilize(List<ClientRopePoint> points) {
        return AnchorRenderer.stabilizeRopePoints(points);
    }

    @Redirect(method = "render", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Ldev/simulated_team/simulated/index/SimPartialModels;ROPE:Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"), require = 0)
    private static PartialModel sableseas$segment() {
        return AnchorRenderer.renderingSteelRope() ? AnchorRenderer.STEEL_SEGMENT : SimPartialModels.ROPE;
    }

    @Redirect(method = "render", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Ldev/simulated_team/simulated/index/SimPartialModels;ROPE_KNOT:Ldev/engine_room/flywheel/lib/model/baked/PartialModel;"), require = 0)
    private static PartialModel sableseas$knot() {
        return AnchorRenderer.renderingSteelRope() ? AnchorRenderer.STEEL_KNOT : SimPartialModels.ROPE_KNOT;
    }
}
