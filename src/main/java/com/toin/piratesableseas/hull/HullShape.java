package com.toin.piratesableseas.hull;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.joml.Vector3d;
import static com.toin.piratesableseas.hull.Hydrostatics.*;

final class HullShape {
    static final TagKey<Block> THERMAL=TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath("sableseas","obsidian_hull"));
    private static final Map<HullInteriorMap,HullShape> cache=new WeakHashMap<>();
    final List<Cell> cells=new ArrayList<>();
    /** Same volume and first moment as cells, with the enclosed bulk grouped for the per-tick integral. */
    final List<Cell> bulk;
    final List<BlockPos> containers=new ArrayList<>(),screws=new ArrayList<>();
    final double length,beam,rim,entry;
    final boolean longZ;
    final double[] cargo=new double[4];
    long cargoTick=Long.MIN_VALUE;
    boolean incomplete;
    static void invalidate(HullInteriorMap map){cache.remove(map);}
    static HullShape of(ServerLevel level,HullInteriorMap map){
        return cache.computeIfAbsent(map,m->new HullShape(level,m));
    }
    private HullShape(ServerLevel level,HullInteriorMap map) {
        int sx=map.maxX()-map.minX()+1,sz=map.maxZ()-map.minZ()+1;
        length=Math.max(sx,sz);beam=Math.min(sx,sz);longZ=sz>=sx;
        double edge=map.maxY()+1;
        double[] sections=new double[(int)length];
        var p=new BlockPos.MutableBlockPos();
        for(int y=map.minY();y<=map.maxY();y++) for(int z=map.minZ();z<=map.maxZ();z++)
            for(int x=map.minX();x<=map.maxX();x++) {
                p.set(x,y,z);
                if(!level.hasChunkAt(p))continue;
                var state=level.getBlockState(p);
                if(state.hasBlockEntity())containers.add(p.immutable());
                if(state.is(NavalParts.SCREW.get()))screws.add(p.immutable());
                boolean air=map.isInterior(x,y,z);
                if(!air && !state.blocksMotion())continue;
                int faces=0;
                for(var side:Direction.values()){
                    var near=p.relative(side);
                    if(!map.isInterior(near.getX(),near.getY(),near.getZ()) &&
                            (!level.hasChunkAt(near) || !level.getBlockState(near).blocksMotion()))
                        faces|=1<<side.get3DDataValue();
                }
                if(air && (faces&2)!=0)edge=Math.min(edge,y+1);
                var parts=air?List.of(new AABB(0,0,0,1,1,1)):HullInteriorManager.blockShape(state,level,p).toAabbs();
                for(var piece:parts){
                    var b=piece.intersect(new AABB(0,0,0,1,1,1));
                    var v=b.getCenter();
                    var c=new Cell(x+v.x,y+v.y,z+v.z,b.getXsize(),b.getYsize(),b.getZsize(),
                            !air && faces!=0,state.is(THERMAL),air?0:faces);
                    if(c.volume()<=0)continue;
                    cells.add(c);
                    sections[longZ?z-map.minZ():x-map.minX()]+=c.volume();
                }
            }
        rim=edge;
        bulk=Hydrostatics.group(cells);
        double max=Arrays.stream(sections).max().orElse(1);
        entry=Math.clamp((sections[0]+sections[sections.length-1])/(2*Math.max(1,max)),.1,1);
    }

    private static void add(double[] load,double m,double x,double y,double z){
        load[0]+=m;load[1]+=x*m;load[2]+=y*m;load[3]+=z*m;
    }
    // Read exposed contents only. Never simulate extraction or recurse into nested stacks.
    double[] load(ServerLevel level,ServerSubLevel ship){
        if(level.getGameTime()-cargoTick>=10 || cargoTick==Long.MIN_VALUE){
            cargoTick=level.getGameTime();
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
        var load=cargo.clone();
        var b=ship.boundingBox();
        var range=new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY()+3,b.maxZ());
        for(var e:level.getEntitiesOfClass(LivingEntity.class,range)){
            if(e.isSpectator() || !e.onGround() || Sable.HELPER.getTrackingOrVehicleSubLevel(e)!=ship)continue;
            var p=ship.logicalPose().transformPositionInverse(e.position());
            add(load,Math.clamp(.15*e.getBbHeight()*e.getBbWidth(),.04,1),p.x,p.y+.6,p.z);
        }
        return load;
    }
}
