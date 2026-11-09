package com.toin.piratesableseas.anchor;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.toin.piratesableseas.registry.ModBlockEntities;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class AnchorHeadBlockEntity extends SmartBlockEntity implements RopeStrandHolderBlockEntity {
    private RopeStrandHolderBehavior ropeHolder;

    public AnchorHeadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ANCHOR_HEAD.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(ropeHolder = new SteelRopeHolderBehavior(this));
    }

    @Override public RopeStrandHolderBehavior getBehavior() { return ropeHolder; }

    public AnchorSize getAnchorSize() {
        return getBlockState().getBlock() instanceof AnchorHeadBlock head ? head.getAnchorSize() : AnchorSize.MEDIUM;
    }

    @Override
    public Vec3 getAttachmentPoint(BlockPos pos, BlockState state) {
        AnchorSize size = state.getBlock() instanceof AnchorHeadBlock head ? head.getAnchorSize() : AnchorSize.MEDIUM;
        return Vec3.atLowerCornerOf(pos).add(0.5, size.eyeHeight(), 0.5);
    }
}
