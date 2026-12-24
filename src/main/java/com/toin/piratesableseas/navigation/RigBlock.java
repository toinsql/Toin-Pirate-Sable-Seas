package com.toin.piratesableseas.navigation;

import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class RigBlock extends Block implements EntityBlock {
    final Rig kind;
    private final RigPlacement placement;

    /** The block states are asked for before any field of the block is set. */
    private static Rig making;
    static RigBlock make(Rig kind, Properties properties) {
        making=kind;
        try { return new RigBlock(kind,properties); } finally { making=null; }
    }

    private RigBlock(Rig kind, Properties properties) {
        super(properties);
        this.kind = kind;
        placement=new RigPlacement(this);
        if (placement.axis(Direction.NORTH)!=null)
            net.createmod.catnip.placement.PlacementHelpers.register(placement);
        var state=defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        registerDefaultState(kind.switched() ? state.setValue(Fittings.ON,false) : state);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
        if (making.styled()) builder.add(Fittings.STYLE);
        if (making.switched()) builder.add(Fittings.ON);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (kind==Rig.YARD) {
            var face=context.getClickedFace();
            var from=context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (face.getAxis().isHorizontal() && RigLayout.column(context.getLevel(),context.getClickedPos().relative(face.getOpposite())))
                return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,face);
            if (from.is(this) && face.getAxis().isHorizontal()
                    && face.getAxis()!=from.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()) return from;
        }
        if (kind.fitting()) return Fittings.placed(this,context);
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection());
    }
    @Override protected BlockState updateShape(BlockState state,Direction side,BlockState next,LevelAccessor level,BlockPos pos,BlockPos from) {
        // Only the last length of the spar carries the cap.
        return kind==Rig.BOWSPRIT && side==state.getValue(BlockStateProperties.HORIZONTAL_FACING) ? state.setValue(Fittings.ON,!next.is(this)) : state;
    }
    @Override protected boolean isSignalSource(BlockState state) { return kind==Rig.SHIP_BELL; }
    @Override protected int getSignal(BlockState state,BlockGetter level,BlockPos pos,Direction side) {
        return kind==Rig.SHIP_BELL && state.getValue(Fittings.ON) ? 15 : 0;
    }
    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return kind.passive() ? null : new RigEntity(pos, state);
    }
    @Override protected net.minecraft.world.level.block.RenderShape getRenderShape(BlockState state) {
        return kind==Rig.YARD || kind==Rig.RUDDER || kind==Rig.PULLEY ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        boolean north = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() == Direction.Axis.Z;
        return switch (kind) {
            case MAST, MAST_HOOP, MAST_BAND -> box(4,0,4,12,16,12);
            case RATLINES -> north ? box(0,0,7,16,16,9) : box(7,0,0,9,16,16);
            case YARD -> {
                var beam=north ? box(0,6,6,16,10,10) : box(6,6,0,10,10,16);
                for(var d:Direction.values()) {
                    if(d.getAxis().isHorizontal() && d.getAxis()!=state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis()) continue;
                    if(!(world.getBlockState(pos.relative(d)).getBlock() instanceof RigBlock b) || !b.kind.mast()) continue;
                    beam=Shapes.or(beam,box(6+Math.min(0,d.getStepX()*6),6+Math.min(0,d.getStepY()*6),
                            6+Math.min(0,d.getStepZ()*6),10+Math.max(0,d.getStepX()*6),
                            10+Math.max(0,d.getStepY()*6),10+Math.max(0,d.getStepZ()*6)));
                }
                yield beam;
            }
            case STAY, BOOM -> north ? box(0,5,5,16,11,11) : box(5,5,0,11,11,16);
            case RUDDER, KEEL -> north ? box(6,0,0,10,16,16) : box(0,0,6,16,16,10);
            case CLEAT -> box(1,0,4,15,6,12);
            case SWEEP -> box(4,0,4,12,10,12);
            case PULLEY -> box(3,2,3,13,15,13);
            default -> kind.fitting() ? Fittings.shape(kind,state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : box(1,0,1,15,16,15);
        };
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (kind.mast()) {
            // A sail set along the ship is worked from any part of its own mast.
            var sail=RigFit.above(level,pos);
            if (sail!=null) {
                if (player instanceof net.minecraft.server.level.ServerPlayer server && !WinchControl.board(server,pos,sail,sail,WinchControl.HAND))
                    sail.interact(player,ItemStack.EMPTY,hit);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        if (!(level.getBlockEntity(pos) instanceof RigEntity rig)) return InteractionResult.PASS;
        if (rig.kind == Rig.SAIL_LOFT) {
            // Walk up to the bench first. The screen opens when the player stands before the pattern.
            if (player instanceof net.minecraft.server.level.ServerPlayer server) WinchControl.board(server,rig,null,WinchControl.LOFT);
        } else if (!level.isClientSide) rig.interact(player, ItemStack.EMPTY, hit);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.isShiftKeyDown() && player.mayBuild() && stack.getItem() instanceof BlockItem item
                && item.getBlock() instanceof RigBlock held && held.placement.getStatePredicate().test(state)) {
            var next=held.placement.getOffset(player,level,state,pos,hit);
            if (next.isSuccessful()) return next.placeInWorld(level,item,player,hand,hit);
        }
        if (!stack.isEmpty() && level.getBlockEntity(pos) instanceof RigEntity rig && rig.accepts(stack)) {
            if (!level.isClientSide) rig.interact(player, stack, hit);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof RigEntity rig
                && !rig.stowed.isEmpty()) popResource(level,pos,rig.stowed);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof RigEntity rig
                && rig.hasSail) {
            popResource(level, pos, rig.pack());
            if (rig.stud > 0) popResource(level, pos, rig.packStud());
        }
        return super.playerWillDestroy(level,pos,state,player);
    }
}
