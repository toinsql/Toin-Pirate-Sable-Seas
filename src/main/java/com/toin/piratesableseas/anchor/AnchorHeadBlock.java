package com.toin.piratesableseas.anchor;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import com.toin.piratesableseas.registry.ModBlockEntities;
import dev.simulated_team.simulated.content.blocks.rope.RopeHolderBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class AnchorHeadBlock extends BaseEntityBlock implements RopeHolderBlock<AnchorHeadBlockEntity> {
    public static final MapCodec<AnchorHeadBlock> CODEC = simpleCodec(AnchorHeadBlock::new);
    private static final VoxelShape OUTLINE_SHAPE = Block.box(-4, 2.5, 6.2, 20, 29.65, 9.8);
    private static final VoxelShape COLLISION_SHAPE = Block.box(4, 2, 6, 12, 16, 10);
    // The large head has a broad crown and flukes, with a taller, narrower shank.
    private static final VoxelShape LARGE_COLLISION_SHAPE = Shapes.or(
            Block.box(-18.4, 4.4, -3.2, 34.4, 35.2, 19.2),
            Block.box(3.6, 13.2, 2.4, 12.4, 62.5, 13.6)).optimize();
    private final AnchorSize size;

    public AnchorHeadBlock(Properties properties) { this(properties, AnchorSize.MEDIUM); }
    public AnchorHeadBlock(Properties properties, AnchorSize size) { super(properties); this.size = size; }
    public AnchorSize getAnchorSize() { return size; }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return size == AnchorSize.LARGE ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AnchorHeadBlockEntity(pos, state); }
    @Override public Class<AnchorHeadBlockEntity> getBlockEntityClass() { return AnchorHeadBlockEntity.class; }
    @Override public BlockEntityType<? extends AnchorHeadBlockEntity> getBlockEntityType() { return ModBlockEntities.ANCHOR_HEAD.get(); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (size) {
            case SMALL -> Block.box(1, 1, 1, 15, 14, 15);
            case MEDIUM -> OUTLINE_SHAPE;
            case LARGE -> Block.box(-18.4, 4.4, -3.2, 34.4, 66, 19.2);
        };
    }
    /** Every shape ends a cable's radius short of the eye, so that the cable tied there never presses on the head. */
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (size) {
            case SMALL -> Block.box(6, 0.5, 6, 10, 10.5, 10);
            case MEDIUM -> COLLISION_SHAPE;
            case LARGE -> LARGE_COLLISION_SHAPE;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && stack.is(ItemTags.AXES)) {
            return RopeHolderBlock.shearRope(this, level, pos, serverPlayer);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.ANCHOR_HEAD.get(), (world, pos, blockState, head) -> head.tick());
    }
}
