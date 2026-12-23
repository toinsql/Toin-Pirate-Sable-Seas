package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.*;
import com.toin.piratesableseas.ocean.*;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import static com.toin.piratesableseas.hull.Hydrostatics.*;

/** One aggregate world-space impulse per body, after M8 has advanced. Gravity belongs to Sable. */
public final class NavalPhysics {
    private static final double DT=.05;
    private static final Map<ServerSubLevel,State> states=new WeakHashMap<>();
    private static final class State {
        double protection;
        boolean mounted;
        BlockPos exposed;
        double drag;
        long lastWarn;
    }
    public record Surface(double y,boolean lava,double vx,double vy,double vz){}
    private static final Surface DRY=new Surface(Double.NEGATIVE_INFINITY,false,0,0,0);
    public static Surface surface(ServerLevel l,double x,double y,double z){return surface(l,x,y,z,null);}
    // The wave depends on the column only. One hull shares its samples across every layer of the same tick.
    private static Surface surface(ServerLevel l,double x,double y,double z,Long2ObjectOpenHashMap<Surface> waves){
        var p=BlockPos.containing(x,y,z).mutable();
        var chunk=l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        if(chunk==null)return DRY;
        int sea=l.getSeaLevel();
        // Only project the ocean where a physical water column backs the wave.
        if(l.dimension()==Level.OVERWORLD && Math.abs(y-sea)<15 &&
                (chunk.getFluidState(p).is(FluidTags.WATER) || y>=sea-1 && chunk.getBlockState(p).isAir()) &&
                chunk.getFluidState(p.setY(sea-1)).is(FluidTags.WATER)){
            long column=BlockPos.asLong(p.getX(),0,p.getZ());
            var wave=waves==null?null:waves.get(column);
            if(wave==null){
                wave=DRY;
                if(GerstnerOcean.getWaveFactor(l,x,z)>GerstnerOcean.MIN_ACTIVE_FACTOR){
                    var sample=GerstnerOcean.dampedSample(l,x,z,l.getGameTime(),0);
                    var v=sample.velocity();
                    wave=new Surface(sample.displacedY(),false,v.x(),v.y(),v.z());
                }
                if(waves!=null)waves.put(column,wave);
            }
            if(wave!=DRY)return wave;
        }
        p.setY((int)Math.floor(y));
        var state=chunk.getFluidState(p);
        for(int i=0;i<2 && state.isEmpty();i++)state=chunk.getFluidState(p.move(Direction.DOWN));
        boolean lava=state.is(FluidTags.LAVA);
        if(!lava && !state.is(FluidTags.WATER))return DRY;
        var tag=lava?FluidTags.LAVA:FluidTags.WATER;
        if(lava && !state.isSource() && !chunk.getFluidState(p.below()).is(tag))return DRY;
        for(int i=0;i<12 && chunk.getFluidState(p.above()).is(tag);i++)p.move(Direction.UP);
        return new Surface(p.getY()+chunk.getFluidState(p).getOwnHeight(),lava,0,0,0);
    }
    private static Vector3d transform(double[] t,double x,double y,double z,Vector3d out,Quaterniond q){
        return q.transform(out.set(t[7]*x,t[8]*y,t[9]*z)).add(t[0],t[1],t[2]);
    }
    private static double[] load(ServerLevel level,ServerSubLevel ship,HullShape shape) {
        double[] load=shape.load(level,ship);
        var wet=ShipFloodManager.load(level,ship.getUniqueId().toString());
        for(int i=0;i<4;i++)load[i]+=wet[i];
        return load;
    }
    public static String report(ServerLevel level,ServerSubLevel ship,boolean lava){
        var view=reading(level,ship,lava);
        return view==null?"Casco em análise • tente novamente":view.summary();
    }
    public static HullReading reading(ServerLevel level,ServerSubLevel ship,boolean lava){
        var map=HullInteriorManager.getOrCompute(level,ship,level.getGameTime());
        var data=ship.getMassTracker();
        if(map==null || data==null || data.getMass()<=0 || data.getCenterOfMass()==null)return null;
        var shape=HullShape.of(level,map);
        double[] load=load(level,ship,shape);
        double m=data.getMass()+load[0];
        var center=new Vector3d(data.getCenterOfMass()).mul(data.getMass()).add(load[1],load[2],load[3]).div(m);
        var trim=project(shape.cells,m,center.x,center.y,center.z,lava?LAVA:WATER,shape.rim,shape.longZ);
        String tip=!trim.floats()?"Alivie a carga ou aumente o volume":trim.gm()<=0?"Baixe o centro de massa":
                Math.abs(trim.list())>4?"Redistribua a carga entre os bordos":trim.freeboard()<1?"Eleve a borda ou alivie a carga":"Boa margem inicial";
        var state=states.get(ship);
        String summary=String.format(Locale.ROOT,"%s • massa %.2f%s • carga extra %.2f • calado %.2f • borda %.2f • reserva %.2f\nGM %.2f • banda %.1f° • trim %.1f° • arrasto %.1f • %s",
                lava?"Lava":"Água",m,shape.incomplete?" (parcial)":"",load[0],trim.draft(),trim.freeboard(),trim.reserve(),
                trim.gm(),trim.list(),trim.pitch(),state==null?0:state.drag,tip);
        double low=shape.cells.stream().mapToDouble(c->c.y()-c.dy()/2).min().orElse(map.minY());
        double waterline=low+trim.draft();
        double offset=shape.longZ?map.minX():map.minZ();
        int cut=shape.longZ?(map.minZ()+map.maxZ())>>1:(map.minX()+map.maxX())>>1;
        double factor=Math.min(49./shape.beam,24./(1+map.maxY()-map.minY()));
        double margin=(49-factor*shape.beam)/2;
        double volume=0,bx=0,by=0;
        byte[] section=new byte[HullReading.WIDTH*HullReading.HEIGHT];
        BlockPos cold=null;
        String id=ship.getUniqueId().toString();
        for(var c:shape.cells){
            double along=shape.longZ?c.z():c.x();
            double across=(shape.longZ?c.x():c.z())-offset;
            double h=Math.clamp(waterline-c.y()+c.dy()/2,0,c.dy());
            double dv=h*c.dx()*c.dz();
            volume+=dv;bx+=dv*across;by+=dv*(c.y()+(h-c.dy())/2-map.minY());
            boolean exposed=lava && c.exterior() && !c.refractory() && c.y()-c.dy()/2<waterline+.5;
            if(exposed && cold==null)cold=BlockPos.containing(c.x(),c.y(),c.z()).offset(-map.minX(),-map.minY(),-map.minZ());
            if(Math.floor(along)!=cut)continue;
            var pos=BlockPos.containing(c.x(),c.y(),c.z());
            boolean air=map.isInterior(pos.getX(),pos.getY(),pos.getZ());
            int color=exposed?4:air?(ShipFloodManager.levelAt(level,id,pos.getX(),pos.getY(),pos.getZ())>0?5:3):c.refractory()?2:1;
            double width=shape.longZ?c.dx():c.dz();
            int x0=(int)Math.floor(margin+(across-width/2)*factor);
            int y0=(int)Math.floor((c.y()-map.minY()-c.dy()/2)*factor);
            int x1=(int)Math.ceil(margin+(across+width/2)*factor);
            int y1=(int)Math.ceil((c.y()-map.minY()+c.dy()/2)*factor);
            for(int y=Math.max(0,y0);y<Math.min(24,y1);y++)for(int x=Math.max(0,x0);x<Math.min(49,x1);x++)
                section[y*49+x]=(byte)color;
        }
        var wet=ShipFloodManager.status(level,id);
        if(wet!=null)summary+=String.format(Locale.ROOT,"\nPorão %.2f • aberturas %d",wet.volume(),wet.openings());
        if(lava)summary+="\n"+(shape.screws.isEmpty()?"Falta hélice":cold!=null?"Revestir bloco a partir do canto mínimo "+cold.toShortString():
                "Verifique eixo e imersão das pás");
        if(!trim.floats())summary+="\nSem equilíbrio seguro";
        return new HullReading(summary,lava,section,(float)((waterline-map.minY())*factor),
                (float)(margin+((shape.longZ?center.x:center.z)-offset)*factor),(float)((center.y-map.minY())*factor),
                (float)(margin+factor*bx/Math.max(.001,volume)),(float)(factor*by/Math.max(.001,volume)));
    }
    private static final class Forces {
        final Vector3d f=new Vector3d(),moment=new Vector3d();
        void add(double x,double y,double z,double fx,double fy,double fz){
            f.add(fx,fy,fz);
            moment.add(y*fz-z*fy,z*fx-x*fz,x*fy-y*fx);
        }
    }
    /** Large hulls are mapped off-thread. Carry their weight in the fluid until the first map arrives. */
    private static boolean hold(ServerLevel l,ServerSubLevel ship){
        var h=RigidBodyHandle.of(ship);
        if(h==null || !h.isValid())return false;
        var b=ship.boundingBox();
        double x=(b.minX()+b.maxX())*.5,z=(b.minZ()+b.maxZ())*.5;
        if(surface(l,x,b.minY()+.5,z).y<=b.minY())return false;
        double gravity=Math.abs(dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getGravity(l).y);
        var v=h.getLinearVelocity(new Vector3d());
        h.addLinearAndAngularVelocity(new Vector3d(-.1*v.x,gravity*DT-.3*v.y,-.1*v.z),
                h.getAngularVelocity(new Vector3d()).mul(-.3));
        return true;
    }
    public static boolean tick(ServerLevel l,ServerSubLevel ship){
        var map=HullInteriorManager.getOrCompute(l,ship,l.getGameTime());
        var data=ship.getMassTracker();
        if(map==null)return hold(l,ship);
        if(data==null || !(data.getMass()>0) || data.getCenterOfMass()==null)return false;
        var h=RigidBodyHandle.of(ship);
        double[] t=new double[10];
        if(h==null || !h.isValid() || !SableSubLevelHandler.getInteriorTransform(ship,t))return false;
        var shape=HullShape.of(l,map);
        var q=new Quaterniond(t[3],t[4],t[5],t[6]);
        var g=data.getCenterOfMass();
        double gravity=Math.abs(dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getGravity(l).y);
        var com=transform(t,g.x(),g.y(),g.z(),new Vector3d(),q);
        var v=h.getLinearVelocity(new Vector3d());
        var w=h.getAngularVelocity(new Vector3d());
        var up=q.transformInverse(new Vector3d(0,1,0));
        var r=new Vector3d();
        var state=states.computeIfAbsent(ship,k->new State());
        state.exposed=null;
        var water=new Forces(); var lava=new Forces();
        double wet=0,front=0,side=0,wetLava=0,total=0;
        var samples=new Long2ObjectOpenHashMap<Surface>();
        var waves=new Long2ObjectOpenHashMap<Surface>();
        double scale=Math.abs(t[7]*t[8]*t[9]);
        for(var c:shape.bulk) {
            transform(t,c.x(),c.y(),c.z(),r,q);
            long key=BlockPos.asLong((int)Math.floor(r.x),(int)Math.floor(r.y),(int)Math.floor(r.z));
            var s=samples.get(key);
            if(s==null){s=surface(l,r.x,r.y,r.z,waves);samples.put(key,s);}
            if(s==DRY)continue;
            double fraction=fraction(s.y-r.y,Math.abs(up.x*t[7])*c.dx(),Math.abs(up.y*t[8])*c.dy(),Math.abs(up.z*t[9])*c.dz());
            if(fraction<=0)continue;
            double dv=c.volume()*scale*fraction;
            r.sub(com);
            double rel=v.y+w.z*r.x-w.x*r.z-s.vy;
            double buoyancy=(s.lava?LAVA:WATER)*dv*gravity;
            double force=buoyancy*Math.clamp(1-.27*rel,0,2.5);
            (s.lava?lava:water).add(r.x,r.y,r.z,0,force,0);
            total+=dv;
            if(s.lava) {
                wetLava+=dv;
                if(c.exterior() && !c.refractory())state.exposed=BlockPos.containing(c.x(),c.y(),c.z());
            }
            if(!c.exterior())continue;
            double xArea=Integer.bitCount(c.faces()&48)*c.dy()*c.dz()*fraction;
            double zArea=Integer.bitCount(c.faces()&12)*c.dy()*c.dx()*fraction;
            wet+=xArea+zArea+Integer.bitCount(c.faces()&3)*c.dx()*c.dz()*fraction;
            front+=(shape.longZ?zArea:xArea)*.5;
            side+=(shape.longZ?xArea:zArea)*.5;
            double impact=.06*dv;
            (s.lava?lava:water).add(r.x,r.y,r.z,impact*s.vx,0,impact*s.vz);
        }
        String id=ship.getUniqueId().toString();
        boolean motor=false;
        for(var p:shape.screws){
            if(!(l.getBlockEntity(p) instanceof NavalParts.Axle axle))continue;
            var dir=axle.getBlockState().getValue(NavalParts.Drive.FACING);
            var behind=p.relative(dir.getOpposite());
            if(!dir.getAxis().isHorizontal() || !l.getBlockState(behind).is(NavalParts.SEAL.get()) ||
                    l.getBlockState(behind).getValue(NavalParts.Drive.FACING).getAxis()!=dir.getAxis())continue;
            if(!l.getBlockState(p.relative(dir)).getCollisionShape(l,p.relative(dir)).isEmpty())continue;
            motor=true;
            transform(t,p.getX()+.5,p.getY()+.5,p.getZ()+.5,r,q);
            var s=surface(l,r.x,r.y,r.z);
            if(s==DRY || s.lava && state.exposed!=null)continue;
            var axis=q.transform(new Vector3d(dir.getStepX(),0,dir.getStepZ()));
            double thrust=thrust(axle.getSpeed()*dir.getAxisDirection().getStep(),-axis.dot(v),s.y-r.y+.5,s.lava?LAVA:WATER);
            r.sub(com);
            (s.lava?lava:water).add(r.x,r.y,r.z,-axis.x*thrust,-axis.y*thrust,-axis.z*thrust);
        }
        if(wetLava>0){
            boolean valid=motor && state.exposed==null;
            var saves=FloodSavedData.get(l);
            int ticks=saves.heatShield(id);
            ticks=valid ? (!state.mounted && ticks==0 ? 160 : Math.min(160,ticks+2)) : Math.max(0,ticks-1);
            state.mounted=true;
            saves.heatShield(id,ticks);
            state.protection=ticks/160.;
            if(!valid){
                if(l.getGameTime()>=state.lastWarn){
                    state.lastWarn=l.getGameTime()+20;
                    for(var p:l.players())if(p.distanceToSqr(com.x,com.y,com.z)<1024)
                        p.displayClientMessage(net.minecraft.network.chat.Component.literal("Lava • "+(!motor?"verifique a hélice e o eixo":"revestimento exposto")+
                            " • proteção "+Math.round(100*state.protection)+"%"),true);
                }
            }
            water.f.fma(state.protection,lava.f);
            water.moment.fma(state.protection,lava.moment);
        }
        double[] load=load(l,ship,shape);
        if(load[0]>0){
            transform(t,load[1]/load[0],load[2]/load[0],load[3]/load[0],r,q).sub(com);
            water.add(r.x,r.y,r.z,0,-gravity*load[0],0);
        }
        if(total<=0 && load[0]==0)return true;
        var relative=new Vector3d(v);
        if(total>wetLava && l.dimension()==Level.OVERWORLD && OceanCurrents.isEnabled()){
            var current=OceanCurrents.sampleWithShore(GerstnerOcean.getConfig().seed(),com.x,com.z,l.getGameTime(),
                    GerstnerOcean.getWaveFactor(l,com.x,com.z));
            relative.sub(current.vx()*20,0,current.vz()*20);
        }
        var bow=q.transform(shape.longZ?new Vector3d(0,0,1):new Vector3d(1,0,0));
        bow.y=0;
        if(bow.lengthSquared()>.0001){
            bow.normalize();var across=new Vector3d(-bow.z,0,bow.x);
            double viscosity=1+2*wetLava/Math.max(total,.01);
            double resistance=resistance(relative.dot(bow),wet,front,shape.length,shape.entry,viscosity);
            double drift=resistance(relative.dot(across),wet,side,shape.beam,1,viscosity);
            state.drag=Math.abs(resistance);
            water.f.fma(resistance,bow).fma(drift,across);
            water.moment.y-=w.y*total*shape.length*shape.length*.035;
            // Skin resistance to roll and pitch acts on angular speed only, even when capsized.
            var spin=q.transformInverse(new Vector3d(w.x,0,w.z));
            var drag=q.transform(data.getInertiaTensor().transform(spin));
            water.moment.fma(-1.2*Math.min(1,total/data.getMass()),drag);
        }
        var impulse=water.f.mul(DT);
        var angular=water.moment.mul(DT);
        if(!impulse.isFinite() || !angular.isFinite())return false;
        if(impulse.length()>data.getMass()*2)impulse.normalize(data.getMass()*2);
        var dw=q.transform(data.getInverseInertiaTensor().transform(q.transformInverse(new Vector3d(angular))));
        if(dw.length()>.35)dw.normalize(.35);
        // Same world-space velocity path as sail and rudder. Rapier impulse axes turn with the body.
        if(dw.isFinite())h.addLinearAndAngularVelocity(impulse.div(data.getMass()),dw);
        return true;
    }
}
