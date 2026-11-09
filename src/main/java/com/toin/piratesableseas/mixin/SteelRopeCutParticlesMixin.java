package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.anchor.AnchorHeadBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Uses gray iron particles when a Sable Seas steel rope is cut. */
@Mixin(value = RopeStrandHolderBehavior.class, remap = false)
public abstract class SteelRopeCutParticlesMixin {
    @ModifyArg(method = "destroyRope", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/particles/BlockParticleOption;<init>(Lnet/minecraft/core/particles/ParticleType;Lnet/minecraft/world/level/block/state/BlockState;)V"), index = 1)
    private BlockState sableseas$useGrayCutParticles(BlockState ropeState) {
        var blockEntity = ((BlockEntityBehaviour) (Object) this).blockEntity;
        return blockEntity instanceof AnchorBlockEntity || blockEntity instanceof AnchorHeadBlockEntity
                ? Blocks.IRON_BLOCK.defaultBlockState() : ropeState;
    }
}
