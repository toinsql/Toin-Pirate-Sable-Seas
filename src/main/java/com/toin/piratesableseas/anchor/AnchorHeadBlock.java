package com.toin.piratesableseas.anchor;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import com.toin.piratesableseas.registry.ModBlockEntities;
import dev.simulated_team.simulated.content.blocks.rope.RopeHolderBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class AnchorHeadBlock extends BaseEntityBlock implements RopeHolderBlock<AnchorHeadBlockEntity> {
    public static final MapCodec<AnchorHeadBlock> CODEC = simpleCodec(AnchorHeadBlock::new);
    private static final VoxelShape SHAPE = Block.box(4, 2, 6, 12, 16, 10);

    public AnchorHeadBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AnchorHeadBlockEntity(pos, state); }
    @Override public Class<AnchorHeadBlockEntity> getBlockEntityClass() { return AnchorHeadBlockEntity.class; }
    @Override public BlockEntityType<? extends AnchorHeadBlockEntity> getBlockEntityType() { return ModBlockEntities.ANCHOR_HEAD.get(); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.ANCHOR_HEAD.get(), (world, pos, blockState, head) -> head.tick());
    }
}
