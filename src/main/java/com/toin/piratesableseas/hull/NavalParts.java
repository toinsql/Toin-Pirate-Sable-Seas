package com.toin.piratesableseas.hull;

import com.simibubi.create.content.kinetics.base.*;
import com.simibubi.create.foundation.block.IBE;
import com.toin.piratesableseas.registry.*;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.registries.*;

public final class NavalParts {
    private static BlockBehaviour.Properties wood(){return BlockBehaviour.Properties.of().strength(3).sound(SoundType.WOOD).noOcclusion();}
    private static BlockBehaviour.Properties stone(){return BlockBehaviour.Properties.of().strength(12,90).sound(SoundType.DEEPSLATE).noOcclusion();}
    public static final DeferredBlock<Panel> PLANK=ModBlocks.BLOCKS.register("hull_panel",()->new Panel(wood(),0));
    public static final DeferredBlock<Panel> WALL=ModBlocks.BLOCKS.register("bulkhead",()->new Panel(wood(),1));
    public static final DeferredBlock<Panel> BILGE=ModBlocks.BLOCKS.register("bilge",()->new Panel(wood(),2));
    public static final DeferredBlock<Panel> DARK_BILGE=ModBlocks.BLOCKS.register("obsidian_bilge",()->new Panel(stone(),2));
    public static final DeferredBlock<Block> PLATE=ModBlocks.BLOCKS.register("obsidian_plate",()->new Block(stone()));
    public static final DeferredBlock<Drive> SEAL=ModBlocks.BLOCKS.register("obsidian_seal",()->new Drive(false));
    public static final DeferredBlock<Drive> SCREW=ModBlocks.BLOCKS.register("obsidian_propeller",()->new Drive(true));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<Axle>> AXLE=
            ModBlockEntities.BLOCK_ENTITIES.register("naval_axle",()->BlockEntityType.Builder.of(Axle::new,SEAL.get(),SCREW.get()).build(null));
    public static final DeferredItem<Item> PATCH=ModItems.ITEMS.register("obsidian_patch",()->new Item(new Item.Properties().fireResistant()));
    public static void init(){
        for(var entry:java.util.List.of(PLANK,WALL,BILGE,DARK_BILGE,PLATE,SEAL,SCREW)){
            String id=entry.getId().getPath();
            ModItems.TAB_ITEMS.add(ModItems.ITEMS.register(id,()->new BlockItem(entry.get(),
                    id.startsWith("obsidian")?new Item.Properties().fireResistant():new Item.Properties())));
        }
        ModItems.TAB_ITEMS.add(PATCH);
        for(String id:new String[]{"naval_manual","hull_gauge"})
            ModItems.TAB_ITEMS.add(ModItems.ITEMS.register(id,()->new NavalGuide(id.equals("naval_manual"))));
    }
    public static final class Panel extends Block {
        private final VoxelShape[] shapes=new VoxelShape[4];
        Panel(Properties props,int mode){
            super(props);
            for(var f:Direction.Plane.HORIZONTAL){
                int start=mode==1?6:0, end=mode==1?10:mode==0?4:8;
                int lo=f.getAxisDirection()==Direction.AxisDirection.POSITIVE?16-end:start;
                int hi=lo+end-start;
                var side=f.getAxis()==Direction.Axis.Z?box(0,0,lo,16,16,hi):box(lo,0,0,hi,16,16);
                shapes[f.get2DDataValue()]=mode==2?Shapes.or(side,box(0,8,0,16,16,16)):side;
            }
        }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(BlockStateProperties.HORIZONTAL_FACING);}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,c.getHorizontalDirection());}
        @Override protected VoxelShape getShape(BlockState s,BlockGetter g,BlockPos p,CollisionContext c){
            return shapes[s.getValue(BlockStateProperties.HORIZONTAL_FACING).get2DDataValue()];
        }
        @Override protected BlockState rotate(BlockState s,Rotation r){
            return s.setValue(BlockStateProperties.HORIZONTAL_FACING,r.rotate(s.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }
    }
    public static final class Drive extends DirectionalKineticBlock implements IBE<Axle> {
        final boolean screw;
        Drive(boolean screw){super(stone());this.screw=screw;}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){return defaultBlockState().setValue(FACING,c.getClickedFace());}
        @Override public Direction.Axis getRotationAxis(BlockState s){return s.getValue(FACING).getAxis();}
        @Override public boolean hasShaftTowards(LevelReader l,BlockPos p,BlockState s,Direction d){
            return d.getAxis()==getRotationAxis(s) && (!screw || d!=s.getValue(FACING));
        }
        @Override public Class<Axle> getBlockEntityClass(){return Axle.class;}
        @Override public BlockEntityType<? extends Axle> getBlockEntityType(){return AXLE.get();}
        @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    }
    public static final class Axle extends KineticBlockEntity {
        public float angle;
        @Override public void tick(){
            super.tick();
            if(level!=null && level.isClientSide)angle=(angle+getSpeed()*.3f)%360;
        }
        public Axle(BlockPos pos,BlockState state){super(AXLE.get(),pos,state);}
        @Override public float calculateStressApplied(){return lastStressApplied=getBlockState().is(SCREW.get())?8:1;}
    }
}
