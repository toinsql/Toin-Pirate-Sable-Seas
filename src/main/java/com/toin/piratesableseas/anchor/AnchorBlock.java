package com.toin.piratesableseas.anchor;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import com.toin.piratesableseas.registry.ModBlockEntities;
import com.toin.piratesableseas.registry.ModItems;
import dev.simulated_team.simulated.content.blocks.rope.RopeHolderBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

public class AnchorBlock extends BaseEntityBlock implements RopeHolderBlock<AnchorBlockEntity> {
    public static final MapCodec<AnchorBlock> CODEC = simpleCodec(AnchorBlock::new);
    // Fixed base and column from the exported model. The rotating handles stay
    // non-colliding so operators can walk around the capstan.
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 3, 14, 1, 13),
            Block.box(3, 0, 2, 13, 1, 3),
            Block.box(3, 0, 13, 13, 1, 14),
            Block.box(4, 1, 4, 12, 10, 12),
            Block.box(3.5, 1.75, 3.5, 12.5, 2.25, 12.5),
            Block.box(3.5, 2.5, 3.5, 12.5, 3, 12.5),
            Block.box(3, 6.5, 4, 13, 15, 12),
            Block.box(4, 6.5, 3, 12, 15, 13),
            Block.box(2.75, 11, 3.75, 13.25, 12, 12.25),
            Block.box(3.75, 11, 2.75, 12.25, 12, 13.25),
            Block.box(7, 5, 2.8, 9, 15, 4.1),
            Block.box(7, 5, 11.9, 9, 15, 13.2),
            Block.box(2.8, 5, 7, 4.1, 15, 9),
            Block.box(11.9, 5, 7, 13.2, 15, 9),
            Block.box(3.5, 3.25, 3.5, 12.5, 3.75, 12.5),
            Block.box(3.5, 4, 3.5, 12.5, 4.5, 12.5)).optimize();

    public AnchorBlock(Properties properties) { super(properties); }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AnchorBlockEntity(pos, state); }
    @Override public Class<AnchorBlockEntity> getBlockEntityClass() { return AnchorBlockEntity.class; }
    @Override public BlockEntityType<? extends AnchorBlockEntity> getBlockEntityType() { return ModBlockEntities.ANCHOR.get(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof AnchorBlockEntity anchor) {
            player.displayClientMessage(Component.literal(anchor.interact(serverPlayer)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem blockItem
                && blockItem.getBlock() instanceof AnchorHeadBlock) {
            if (level instanceof net.minecraft.server.level.ServerLevel server
                    && level.getBlockEntity(pos) instanceof AnchorBlockEntity anchor) {
                player.displayClientMessage(Component.literal(AnchorAutoConnection.connect(server, anchor, player, stack)), true);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.is(ModItems.STEEL_ROPE.get())) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && stack.is(ItemTags.AXES)) {
            return RopeHolderBlock.shearRope(this, level, pos, serverPlayer);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AnchorBlockEntity anchor) anchor.updatePower(level.hasNeighborSignal(pos));
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.ANCHOR.get(), AnchorBlockEntity::tick);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        IBE.onRemove(state, level, pos, next);
    }
}
