package com.toin.calmaria.water;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.physics.chunk.VoxelNeighborhoodState;
import dev.ryanhcode.sable.physics.impl.rapier.collider.RapierVoxelColliderBakery;
import dev.ryanhcode.sable.util.LevelAccelerator;
import it.unimi.dsi.fastutil.objects.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Reads a piece of the world for the physics engine. Open sea and sky are told apart by the palette alone; the rest is
 * read once into an array instead of seven times per block through the chunk source.
 */
public final class SectionScan {
    private static final int LIQUID=1,FULL=2,CORNER=4,KNOWN=8;
    private static final int EMPTY_STATE=VoxelNeighborhoodState.EMPTY.byteRepresentation(),FACE=VoxelNeighborhoodState.FACE.byteRepresentation(),
            EDGE=VoxelNeighborhoodState.EDGE.byteRepresentation(),CORNER_STATE=VoxelNeighborhoodState.CORNER.byteRepresentation(),
            INTERIOR=VoxelNeighborhoodState.INTERIOR.byteRepresentation();
    private final LevelAccelerator world;
    private final RapierVoxelColliderBakery bakery;
    private final Reference2IntOpenHashMap<BlockState> kinds=new Reference2IntOpenHashMap<>();
    private final Reference2IntOpenHashMap<BlockState> handles=new Reference2IntOpenHashMap<>();
    private final int[] kind=new int[4096],handle=new int[4096];
    private final BlockPos.MutableBlockPos at=new BlockPos.MutableBlockPos();

    public SectionScan(LevelAccelerator world,RapierVoxelColliderBakery bakery) {
        this.world=world;
        this.bakery=bakery;
        handles.defaultReturnValue(-1);
    }
    private int kind(BlockState state) {
        int k=kinds.getInt(state);
        if(k!=0) return k;
        k=KNOWN;
        if(VoxelNeighborhoodState.isLiquid(state)) k|=LIQUID|CORNER;
        else if(BlockWithSubLevelCollisionCallback.hasCallback(state)) k|=CORNER;
        boolean solid=VoxelNeighborhoodState.isSolid(world,BlockPos.ZERO,state);
        if(solid && VoxelNeighborhoodState.isFullBlock(world,BlockPos.ZERO,state)) k|=FULL;
        else if(solid) k|=CORNER;
        kinds.put(state,k);
        return k;
    }
    /** Handle plus one, or zero for blocks without a body. */
    private int handle(BlockState state) {
        int h=handles.getInt(state);
        if(h>=0) return h;
        var data=bakery.getPhysicsDataForBlock(state);
        h=data==null?0:data.handle()+1;
        handles.put(state,h);
        return h;
    }
    private boolean nothing(BlockState state) { return handle(state)==0; }

    /** Sends one piece of the open world to the mirror, and what is solid in it to the engine. */
    public void send(LevelChunkSection section,int x,int y,int z,WaterMirror mirror,WaterMirror.Engine engine) {
        if(section.hasOnlyAir()) { mirror.addWorld(engine,x,y,z,null,null); return; }
        var states=section.getStates();
        boolean solid=states.maybeHas(s->!nothing(s) && (kind(s)&LIQUID)==0);
        boolean liquid=states.maybeHas(s->(kind(s)&LIQUID)!=0);
        if(!solid && !liquid) { mirror.addWorld(engine,x,y,z,null,null); return; }
        if(!solid && !states.maybeHas(s->(kind(s)&LIQUID)==0)) { mirror.addWorld(engine,x,y,z,WaterMirror.full(),null); return; }
        long[] water=null;
        BlockState last=null;
        int k=0,h=0;
        for(int i=0;i<4096;i++) {
            var state=states.get(i&15,i>>8,i>>4&15);
            if(state!=last) { last=state; k=kind(state); h=handle(state); }
            kind[i]=k; handle[i]=h;
            if((k&LIQUID)==0) continue;
            if(water==null) water=new long[64];
            water[i>>6]|=1L<<i;
        }
        mirror.addWorld(engine,x,y,z,water,solid?solids(x<<4,y<<4,z<<4,false):null);
    }
    /** For the trials: the whole answer with the liquids still in it, as Sable itself would give it. */
    public int[] whole(LevelChunkSection section,int x,int y,int z) {
        var states=section.getStates();
        for(int i=0;i<4096;i++) { var state=states.get(i&15,i>>8,i>>4&15); kind[i]=kind(state); handle[i]=handle(state); }
        return solids(x<<4,y<<4,z<<4,true);
    }
    /** The same answer the slow way, one block at a time through Sable's own rule. */
    public int[] slowly(int x,int y,int z) {
        int[] out=new int[4096];
        for(int i=0;i<4096;i++) {
            var p=new BlockPos((x<<4)+(i&15),(y<<4)+(i>>8),(z<<4)+(i>>4&15));
            var data=bakery.getPhysicsDataForBlock(world.getBlockState(p));
            out[i]=VoxelNeighborhoodState.getState(world,p,null).byteRepresentation()|(data==null?0:data.handle()+1)<<16;
        }
        return out;
    }
    private int[] solids(int bx,int by,int bz,boolean liquids) {
        int[] out=new int[4096];
        for(int i=0;i<4096;i++) {
            int k=kind[i];
            if((k&LIQUID)!=0) { if(liquids) out[i]=CORNER_STATE|handle[i]<<16; continue; }
            int state;
            if((k&CORNER)!=0) state=CORNER_STATE;
            else if((k&FULL)==0) state=EMPTY_STATE;
            else {
                int x=i&15,z=i>>4&15,y=i>>8;
                boolean x0=x>0?(kind[i-1]&FULL)!=0:beside(bx-1,by+y,bz+z),x1=x<15?(kind[i+1]&FULL)!=0:beside(bx+16,by+y,bz+z);
                boolean y0=y>0?(kind[i-256]&FULL)!=0:beside(bx+x,by-1,bz+z),y1=y<15?(kind[i+256]&FULL)!=0:beside(bx+x,by+16,bz+z);
                boolean z0=z>0?(kind[i-16]&FULL)!=0:beside(bx+x,by+y,bz-1),z1=z<15?(kind[i+16]&FULL)!=0:beside(bx+x,by+y,bz+16);
                int through=(x0&&x1?1:0)+(y0&&y1?1:0)+(z0&&z1?1:0);
                state=through==3?INTERIOR:through==1?EDGE:through==0?CORNER_STATE:FACE;
            }
            out[i]=state|handle[i]<<16;
        }
        return out;
    }
    private boolean beside(int x,int y,int z) { return (kind(world.getBlockState(at.set(x,y,z)))&FULL)!=0; }
}
