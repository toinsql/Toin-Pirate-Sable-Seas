package com.toin.piratesableseas.hull;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.physics.config.block_properties.PhysicsBlockPropertyHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.joml.Vector3d;
import static com.toin.piratesableseas.hull.Hydrostatics.*;

final class HullShape {
    static final TagKey<Block> THERMAL=TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath("sableseas","obsidian_hull"));
    private static final Map<HullInteriorMap,HullShape> cache=new WeakHashMap<>();
    final List<Cell> cells=new ArrayList<>();
    static final int ELEMENTS=384;
    /** Same volume and first moment as cells, in a bounded number of force elements. */
    final List<Brick> bricks;
    /** The same hull again in a handful of large elements, for ships that nobody sees from close by. */
    private List<Brick> few;
    List<Brick> few(){return few!=null?few:(few=bricks.size()<=FEW?bricks:Hydrostatics.bricks(cells,filled,FEW));}
    private static final int FEW=48;
    private final List<Double> filled=new ArrayList<>();
    final List<BlockPos> containers=new ArrayList<>(),screws=new ArrayList<>();
    final double length,beam,rim,entry;
    /** How much of the water a cutwater parts before the hull meets it, from 0 to 1. */
    final double sharp;
    final Hydrostatics.Body body;
    final boolean longZ;
    final double[] cargo=new double[4];
    private final double[] crew=new double[4],load=new double[4];
    private final long built;
    private boolean stale;
    long cargoTick=Long.MIN_VALUE,crewTick=Long.MIN_VALUE;
    boolean incomplete;
    // These mods already add stored items to the body's own mass.
    private static final boolean EXTERNAL_CARGO=net.neoforged.fml.ModList.get()!=null
            && net.neoforged.fml.ModList.get().isLoaded("sable_beyond");
    static void invalidate(HullInteriorMap map){cache.remove(map);}
    static HullShape of(ServerLevel level,HullInteriorMap map){
        var shape=cache.get(map);
        if(shape==null || shape.stale && level.getGameTime()-shape.built>=20)cache.put(map,shape=new HullShape(level,map));
        return shape;
    }
    /** Same geometry with other blocks. The rebuild waits so that flickering machines cost nothing. */
    static void touch(HullInteriorMap map){
        var shape=cache.get(map);
        if(shape!=null)shape.stale=true;
    }
    private HullShape(ServerLevel level,HullInteriorMap map) {
        built=level.getGameTime();
        int sx=map.maxX()-map.minX()+1,sy=map.maxY()-map.minY()+1,sz=map.maxZ()-map.minZ()+1;
        length=Math.max(sx,sz);beam=Math.min(sx,sz);longZ=sz>=sx;
        double edge=map.maxY()+1;
        double[] sections=new double[(int)length];
        var p=new BlockPos.MutableBlockPos();
        var states=new BlockState[sx*sy*sz];
        var closed=new BitSet(states.length);
        for(int cz=map.minZ()>>4;cz<=map.maxZ()>>4;cz++)for(int cx=map.minX()>>4;cx<=map.maxX()>>4;cx++){
            if(!level.hasChunk(cx,cz))continue;
            var chunk=level.getChunk(cx,cz);
            for(int y=map.minY();y<=map.maxY();y++){
                int section=chunk.getSectionIndex(y);
                boolean empty=section<0 || section>=chunk.getSections().length || chunk.getSection(section).hasOnlyAir();
                for(int z=Math.max(map.minZ(),cz<<4);z<=Math.min(map.maxZ(),(cz<<4)+15);z++)
                    for(int x=Math.max(map.minX(),cx<<4);x<=Math.min(map.maxX(),(cx<<4)+15);x++){
                        boolean air=map.isInterior(x,y,z);
                        if(empty && !air)continue;
                        int i=((y-map.minY())*sz+z-map.minZ())*sx+x-map.minX();
                        var state=empty?net.minecraft.world.level.block.Blocks.AIR.defaultBlockState():chunk.getBlockState(p.set(x,y,z));
                        if(state.isAir() && !air)continue;
                        states[i]=state;
                        if(air || state.blocksMotion())closed.set(i);
                    }
            }
        }
        int layer=sx*sz,blades=0;
        for(int i=0;i<states.length;i++){
            var state=states[i];
            if(state==null)continue;
            int x=map.minX()+i%sx,z=map.minZ()+i/sx%sz,y=map.minY()+i/layer;
            p.set(x,y,z);
            if(state.hasBlockEntity())containers.add(p.immutable());
            if(state.is(NavalParts.SCREW.get()))screws.add(p.immutable());
            if(com.toin.piratesableseas.navigation.Fittings.cutwater(state)){
                int along=longZ?z-map.minZ():x-map.minX();
                if(Math.min(along,length-1-along)<length/4)blades++;
            }
            boolean air=map.isInterior(x,y,z),solid=state.blocksMotion();
            int from=cells.size();
            // Rails, ropes and other light trim still carry their own weight outside the hull.
            double least=air || state.isAir() || PhysicsBlockPropertyHelper.getMass(level,p,state)<=0?0:
                    Math.min(1,PhysicsBlockPropertyHelper.getVolume(state));
            if(!air && !solid){
                if(least>0){
                    filled.add(0.);
                    cells.add(atLeast(new Cell(x+.5,y+.5,z+.5,.5,.5,.5,false,true,0),least));
                    sections[longZ?z-map.minZ():x-map.minX()]+=least;
                }
                continue;
            }
            int faces=0;
            if(y==map.minY() || !closed.get(i-layer))faces|=1<<Direction.DOWN.get3DDataValue();
            if(y==map.maxY() || !closed.get(i+layer))faces|=1<<Direction.UP.get3DDataValue();
            if(z==map.minZ() || !closed.get(i-sx))faces|=1<<Direction.NORTH.get3DDataValue();
            if(z==map.maxZ() || !closed.get(i+sx))faces|=1<<Direction.SOUTH.get3DDataValue();
            if(x==map.minX() || !closed.get(i-1))faces|=1<<Direction.WEST.get3DDataValue();
            if(x==map.maxX() || !closed.get(i+1))faces|=1<<Direction.EAST.get3DDataValue();
            if(air && (faces&2)!=0)edge=Math.min(edge,y+1);
            // Dry air beside a slab or stair displaces water just like the room it opens to.
            var dry=air?null:map.dryBoxes(x,y,z);
            int first=cells.size();
            double volume=0;
            if(dry==null)cells.add(new Cell(x+.5,y+.5,z+.5,1,1,1,!air && faces!=0,state.is(THERMAL),air?0:faces));
            else if(!dry.isEmpty())for(var b:dry)
                cells.add(new Cell((b.minX()+b.maxX())/2,(b.minY()+b.maxY())/2,(b.minZ()+b.maxZ())/2,
                        b.maxX()-b.minX(),b.maxY()-b.minY(),b.maxZ()-b.minZ(),faces!=0,state.is(THERMAL),faces));
            else for(var piece:HullInteriorManager.blockShape(state,level,p).toAabbs()){
                var b=piece.intersect(new AABB(0,0,0,1,1,1));
                var v=b.getCenter();
                var c=new Cell(x+v.x,y+v.y,z+v.z,b.getXsize(),b.getYsize(),b.getZsize(),faces!=0,state.is(THERMAL),faces);
                if(c.volume()>1e-6)cells.add(c);
            }
            for(int k=first;k<cells.size();k++)volume+=cells.get(k).volume();
            if(volume>0 && volume<least){
                double scale=least/volume;
                for(int k=first;k<cells.size();k++)cells.set(k,atLeast(cells.get(k),Math.min(1,cells.get(k).volume()*scale)));
                volume=least;
            }
            sections[longZ?z-map.minZ():x-map.minX()]+=volume;
            double body=solid?1:0;
            for(int k=from;k<cells.size();k++)filled.add(body*cells.get(k).volume()/volume);
        }
        body=Hydrostatics.body(cells);
        // Without an open hatch the search above ends at the masthead. The deck is what the sea has to climb.
        rim=edge>map.maxY() ? body.deck() : edge;
        bricks=Hydrostatics.bricks(cells,filled,ELEMENTS);
        double max=Arrays.stream(sections).max().orElse(1);
        sharp=Hydrostatics.sharpness(blades);
        entry=Math.clamp((sections[0]+sections[sections.length-1])/(2*Math.max(1,max)),.1,1);
        // Shafts, cogs and most machines have no storage at all.
        containers.removeIf(c->level.getCapability(Capabilities.ItemHandler.BLOCK,c,null)==null
                && level.getCapability(Capabilities.FluidHandler.BLOCK,c,null)==null);
        cargoTick=built-40;
    }

    private static void add(double[] load,double m,double x,double y,double z){
        load[0]+=m;load[1]+=x*m;load[2]+=y*m;load[3]+=z*m;
    }
    // Read exposed contents only. Never simulate extraction or recurse into nested stacks.
    double[] load(ServerLevel level,ServerSubLevel ship){
        long now=level.getGameTime();
        if(EXTERNAL_CARGO)return load;
        if(now-cargoTick>=40 || now<cargoTick){
            cargoTick=now;
            Arrays.fill(cargo,0);
            int budget=8192;
            incomplete=false;
            for(var p:containers){
                if(!level.hasChunkAt(p)){incomplete=true;continue;}
                double m=0;
                var items=level.getCapability(Capabilities.ItemHandler.BLOCK,p,null);
                if(items!=null)for(int i=0;i<items.getSlots() && --budget>=0;i++){
                    var s=items.getStackInSlot(i);
                    if(s.isEmpty())continue;
                    double unit=s.getItem() instanceof net.minecraft.world.item.BlockItem b?
                            b.getBlock().defaultBlockState().is(THERMAL)?2:.5:.125;
                    m+=unit*s.getCount()/64;
                }
                var fluids=level.getCapability(Capabilities.FluidHandler.BLOCK,p,null);
                if(fluids!=null)for(int i=0;i<fluids.getTanks() && --budget>=0;i++){
                    var f=fluids.getFluidInTank(i);
                    m+=f.getAmount()*.001*(f.is(net.minecraft.tags.FluidTags.LAVA)?LAVA:WATER);
                }
                add(cargo,m,p.getX()+.5,p.getY()+.5,p.getZ()+.5);
                if(budget<=0){incomplete=true;break;}
            }
        }
        if(now-crewTick>=4 || now<crewTick){
            crewTick=now;
            Arrays.fill(crew,0);
            var b=ship.boundingBox();
            var range=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY()+3,b.maxZ());
            for(var e:level.getEntitiesOfClass(LivingEntity.class,range)){
                if(e.isSpectator() || !e.onGround() || Sable.HELPER.getTrackingOrVehicleSubLevel(e)!=ship)continue;
                var p=ship.logicalPose().transformPositionInverse(e.position());
                add(crew,Math.clamp(.15*e.getBbHeight()*e.getBbWidth(),.04,1),p.x,p.y+.6,p.z);
            }
        }
        for(int i=0;i<4;i++)load[i]=cargo[i]+crew[i];
        return load;
    }
}
