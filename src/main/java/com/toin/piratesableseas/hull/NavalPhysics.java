package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.flood.*;
import com.toin.piratesableseas.ocean.*;
import com.toin.piratesableseas.water.WaterConfig;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import static com.toin.piratesableseas.hull.Hydrostatics.*;

/** One aggregate world-space impulse per body, after M8 has advanced. Gravity belongs to Sable. */
public final class NavalPhysics {
    private static final double DT=.05,HEAVE=.27,SLOPE=.5;
    /** Seconds over which one hull's answer to passing waves is averaged. */
    private static final double SWELL=5;
    /** Pull of a breaking wave on the hull in it, per second. */
    private static final double BORE=1.4;
    /** Share of the pull and push of a beach that a hull takes on at once. The water around it speeds up and slows down as a whole. */
    private static final double SURGE=.6;
    /** How soon a hull goes along with water that runs past it, per second. A slap of the sea moves the whole ship. */
    private static final double RUSH=3.6;
    private static final Map<ServerSubLevel,State> states=new WeakHashMap<>();
    private static final class State {
        double protection,surfX,surfZ,runX,runZ;
        long surfTick,runTick;
        boolean mounted;
        BlockPos exposed;
        double drag;
        long lastWarn,seen=Long.MIN_VALUE;
        /** Running means: the push of the wave slopes per unit of mass, and the hull's own speed. */
        double pushX,pushZ,wayX,wayZ;
        /** Help for heavy and for top-heavy hulls, and what it was worked out from. */
        double ease=1,ballast,dry=1,mass,height;
        HullShape shape;
        long checked=Long.MIN_VALUE;
        /** Flood water takes the help away long before the hold is full. */
        double hold(){return 1+(ease-1)*dry;}
        double lever(){return ballast*dry;}
        void assist(ServerLevel l,ServerSubLevel ship,HullShape s,double m,org.joml.Vector3dc g){
            long now=l.getGameTime();
            if(shape==s && now-checked<20 && now>=checked)return;
            checked=now;
            dry=Math.clamp(1-2*ShipFloodManager.share(l,ship.getUniqueId().toString()),0,1);
            if(shape==s && Math.abs(m-mass)<.005*mass && Math.abs(g.y()-height)<.02)return;
            shape=s;mass=m;height=g.y();
            ease=s.body.volume()<=0?1:ease(m,s.body.volume(),SableSeasConfig.hullAssist.get());
            double b=SableSeasConfig.balanceAssist.get();
            var trim=b<=0?null:project(s.cells,m,g.x(),g.y(),g.z(),WATER*ease,s.rim,s.longZ);
            ballast=trim==null || trim.draft()<=0?0:ballast(trim.gm(),s.beam,b);
        }
        void follow(long now,double ax,double az,Vector3d v){
            if(now-seen>20 || now<seen){pushX=pushZ=0;wayX=v.x;wayZ=v.z;}
            seen=now;
            double k=DT/SWELL;
            pushX+=k*(ax-pushX);pushZ+=k*(az-pushZ);
            wayX+=k*(v.x-wayX);wayZ+=k*(v.z-wayZ);
        }
    }
    public record Surface(double y,boolean lava,double vx,double vy,double vz){}
    private static final Surface DRY=new Surface(Double.NEGATIVE_INFINITY,false,0,0,0);
    public static Surface surface(ServerLevel l,double x,double y,double z){
        var sea=SeaField.single(l);
        return sea.at(x,y,z)?new Surface(sea.y,sea.lava,sea.vx,sea.vy,sea.vz):DRY;
    }
    private static Vector3d transform(double[] t,double x,double y,double z,Vector3d out,Quaterniond q){
        return q.transform(out.set(t[7]*x,t[8]*y,t[9]*z)).add(t[0],t[1],t[2]);
    }
    private static double[] load(ServerLevel level,ServerSubLevel ship,HullShape shape) {
        double[] load=shape.load(level,ship).clone();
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
        var state=states.get(ship);
        double help=lava || state==null || state.shape!=shape?1:state.hold(),lever=lava || state==null?0:state.lever();
        var trim=project(shape.cells,m,center.x,center.y,center.z,lava?LAVA:WATER*help,shape.rim,shape.longZ);
        double gm=trim.gm()+lever;
        String tip=!trim.floats()?"Alivie a carga ou aumente o volume":gm<=0?"Baixe o centro de massa":
                Math.abs(trim.list())>4?"Redistribua a carga entre os bordos":trim.freeboard()<1?"Eleve a borda ou alivie a carga":"Boa margem inicial";
        String summary=String.format(Locale.ROOT,"%s • massa %.2f%s • carga extra %.2f • calado %.2f • borda %.2f • reserva %.2f\nGM %.2f • banda %.1f° • trim %.1f° • arrasto %.1f • %s",
                lava?"Lava":"Água",m,shape.incomplete?" (parcial)":"",load[0],trim.draft(),trim.freeboard(),trim.reserve(),
                gm,trim.list(),trim.pitch(),state==null?0:state.drag,tip);
        if(help>1.005 || lever>.05)summary+=String.format(Locale.ROOT,"\nAjuda do mar %.0f%% • lastro oculto %.1f",100*(help-1),lever);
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
    /** Tumbling water runs into the hull and drags along what it hits, never faster than it runs itself. */
    private static void breaker(com.toin.piratesableseas.surf.SurfGrid surf,double water,double mass,Vector3d r,Vector3d v,Vector3d w,Forces out){
        double bore=Math.hypot(surf.boreX,surf.boreZ);
        if(bore<.05)return;
        double x=surf.boreX/bore,z=surf.boreZ/bore;
        double closing=bore-(v.x+w.y*r.z-w.z*r.y)*x-(v.z+w.x*r.y-w.y*r.x)*z;
        if(closing<=0)return;
        // A hull that sits deep holds more water than it weighs when a crest climbs it. Its share stays under half a g.
        double f=Math.min(BORE*closing,5)*Math.min(water,mass);
        out.add(r.x,r.y,r.z,f*x,0,f*z);
    }
    /** Share of its upward speed that a hull loses per tick to the sheet of water it drags along over the crest of a giant wave. */
    private static final double SPRAY=.14;
    /** Small hulls leave it whole. Clear of the water they lose more, or they sail over the crest as if thrown. */
    private static double spray(double dry){return SPRAY+.09*Math.clamp(dry*2-1,0,1);}
    /** The front of a giant wave climbs faster than anything can follow back down. Without this whole ships fly off its crest. */
    private static boolean leaving(ServerLevel l,ServerSubLevel ship,Vector3d v,double dry){
        return dry>.05 && v.y>1.5 && SeaSwell.wall(l)>5 && l.dimension()==Level.OVERWORLD && ship.boundingBox().minY()<l.getSeaLevel()+32;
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
        // The engine can lose a body for a tick. The running means below must never learn from that.
        if(!v.isFinite() || !w.isFinite())return false;
        var up=q.transformInverse(new Vector3d(0,1,0));
        var r=new Vector3d();
        var state=states.computeIfAbsent(ship,k->new State());
        state.exposed=null;
        state.assist(l,ship,shape,data.getMass()+shape.cargo[0],g);
        double held=WATER*state.hold();
        var water=new Forces(); var lava=new Forces();
        double wet=0,front=0,side=0,wetLava=0,total=0,mass=data.getMass();
        // Stiffness and damping of the waterline, used to keep light rafts stable at 20 ticks per second.
        double stiff=0,damp=0,stiffTurn=0,dampTurn=0,rise=0,flowX=0,flowZ=0,solid=0,awash=0,slideX=0,slideZ=0,surfX=0,surfZ=0,runX=0,runZ=0,twist=0;
        boolean beach=false;
        var sea=SeaField.of(l,ship);
        double scale=Math.abs(t[7]*t[8]*t[9]);
        double ux=Math.abs(up.x*t[7]),uy=Math.abs(up.y*t[8]),uz=Math.abs(up.z*t[9]);
        for(var c:SeaField.far(l,ship)?shape.few():shape.bricks) {
            transform(t,c.x,c.y,c.z,r,q);
            if(sea.clear(r.x,r.y-(ux*c.dx+uy*c.dy+uz*c.dz)*.5,r.z))continue;
            if(!sea.at(r.x,r.y,r.z))continue;
            if(c.solid>0)solid+=c.solid*scale*fraction(sea.still-r.y,ux*c.dx,uy*c.dy,uz*c.dz);
            double fraction=fraction(sea.y-r.y,ux*c.dx,uy*c.dy,uz*c.dz);
            if(fraction<=0)continue;
            awash+=c.solid*scale*fraction;
            double dv=c.volume*scale*fraction,density=sea.lava?LAVA:held;
            double surface=sea.y;
            r.sub(com);
            double rel=v.y+w.z*r.x-w.x*r.z-sea.vy;
            double buoyancy=density*dv*gravity;
            double lift=Math.clamp(1-HEAVE*rel,0,2.5);
            // The sloping surface pushes the hull downhill with the same water that holds it up.
            double sx=-SLOPE*sea.slopeX*buoyancy,sz=-SLOPE*sea.slopeZ*buoyancy;
            slideX+=sx;slideZ+=sz;
            (sea.lava?lava:water).add(r.x,r.y,r.z,sx,buoyancy*lift,sz);
            double arm=r.x*r.x+r.z*r.z;
            if(lift>0 && lift<2.5){damp+=HEAVE*buoyancy;dampTurn+=HEAVE*buoyancy*arm;}
            if(fraction<1){
                double k=density*gravity*c.volume*scale/Math.max(.05,ux*c.dx+uy*c.dy+uz*c.dz);
                stiff+=k;stiffTurn+=k*arm;
            }
            total+=dv;rise+=dv*sea.vy;
            if(sea.runs){
                runX+=dv*sea.runX;runZ+=dv*sea.runZ;
                twist+=density*dv*(r.z*sea.runX-r.x*sea.runZ);
            }
            if(sea.surf){
                beach=true;
                surfX+=dv*sea.breakers.flowX;surfZ+=dv*sea.breakers.flowZ;
                breaker(sea.breakers,density*dv,mass,r,v,w,water);
            }
            if(sea.lava) {
                wetLava+=dv;
                for(var cell:c.cold){
                    transform(t,cell.x(),cell.y(),cell.z(),r,q);
                    if(fraction(surface-r.y,ux*cell.dx(),uy*cell.dy(),uz*cell.dz())>0){
                        state.exposed=BlockPos.containing(cell.x(),cell.y(),cell.z());break;
                    }
                }
            }
            wet+=(c.ax+c.ay+c.az)*fraction;
            front+=(shape.longZ?c.az:c.ax)*fraction*.5;
            side+=(shape.longZ?c.ax:c.az)*fraction*.5;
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
            if(!sea.at(r.x,r.y,r.z) || sea.lava && state.exposed!=null)continue;
            var axis=q.transform(new Vector3d(dir.getStepX(),0,dir.getStepZ()));
            double thrust=thrust(axle.getSpeed()*dir.getAxisDirection().getStep(),-axis.dot(v),sea.y-r.y+.5,sea.lava?LAVA:WATER);
            r.sub(com);
            (sea.lava?lava:water).add(r.x,r.y,r.z,-axis.x*thrust,-axis.y*thrust,-axis.z*thrust);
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
        if(total<=0 && load[0]==0){
            if(leaving(l,ship,v,1))h.addLinearAndAngularVelocity(new Vector3d(0,-spray(1)*v.y,0),new Vector3d());
            return true;
        }
        var relative=new Vector3d(v);
        if(total>wetLava && l.dimension()==Level.OVERWORLD && OceanCurrents.isEnabled()){
            var current=OceanCurrents.sampleWithShore(GerstnerOcean.getConfig().seed(),com.x,com.z,l.getGameTime(),
                    GerstnerOcean.getWaveFactor(l,com.x,com.z));
            relative.sub(current.vx()*20,0,current.vz()*20);
            flowX=current.vx()*20;flowZ=current.vz()*20;
        }
        if(beach){
            surfX/=total;surfZ/=total;
            relative.sub(surfX,0,surfZ);
            flowX+=surfX;flowZ+=surfZ;
            // What comes in with one wave goes out before the next, so this never adds up to way.
            boolean steady=state.surfTick==l.getGameTime()-1;
            double share=SURGE*Math.min(1,total/mass)/DT*mass;
            if(steady)water.f.add(share*Math.clamp(surfX-state.surfX,-.5,.5),0,share*Math.clamp(surfZ-state.surfZ,-.5,.5));
            state.surfX=surfX;state.surfZ=surfZ;state.surfTick=l.getGameTime();
        }
        if(sea.runs && total>0){
            double push=WaterConfig.ships();
            runX*=push/total;runZ*=push/total;
            relative.sub(runX,0,runZ);
            // The water around the hull speeds up as a whole and takes it along, then drags it on for as long as it runs.
            boolean steady=state.runTick==l.getGameTime()-1;
            double share=SURGE*Math.min(1,total/mass)/DT*mass,rush=RUSH*Math.min(1,total/mass)*mass,run=Math.hypot(runX,runZ);
            if(steady)water.f.add(share*Math.clamp(runX-state.runX,-.6,.6),0,share*Math.clamp(runZ-state.runZ,-.6,.6));
            if(run>.02){
                double along=(v.x*runX+v.z*runZ)/run,gap=Math.clamp(run-along,0,run);
                water.f.add(rush*gap*runX/run,0,rush*gap*runZ/run);
                // One end feels it more than the other and the ship swings.
                water.moment.y+=RUSH*push*twist*.5;
            }
            state.runX=runX;state.runZ=runZ;state.runTick=l.getGameTime();
        }
        var bow=q.transform(shape.longZ?new Vector3d(0,0,1):new Vector3d(1,0,0));
        bow.y=0;
        if(bow.lengthSquared()>.0001){
            bow.normalize();var across=new Vector3d(-bow.z,0,bow.x);
            double viscosity=1+2*wetLava/Math.max(total,.01);
            double resistance=resistance(relative.dot(bow),wet,front,shape.length,shape.entry,viscosity)*parted(shape.sharp);
            double drift=resistance(relative.dot(across),wet,side,shape.beam,1,viscosity);
            state.drag=Math.abs(resistance);
            water.f.fma(resistance,bow).fma(drift,across);
            water.moment.y-=w.y*total*shape.length*shape.length*.035;
            // Skin resistance to roll and pitch acts on angular speed only, even when capsized.
            var spin=q.transformInverse(new Vector3d(w.x,0,w.z));
            var drag=q.transform(data.getInertiaTensor().transform(spin));
            water.moment.fma(-1.2*Math.min(1,total/data.getMass()),drag);
        }
        double lever=state.lever();
        if(total>0 && lever>0){
            // Ballast that nobody has to load: it turns the masthead back up, and gives in once she lies on her side.
            var top=q.transform(new Vector3d(0,1,0));
            double turn=mass*gravity*lever*Math.min(1,total/mass)*Math.clamp((top.y+.2)/.5,0,1);
            water.moment.add(-turn*top.z,0,turn*top.x);
            stiffTurn+=2*mass*gravity*lever;
        }
        if(total>0){
            rise/=total;
            // A hull rides each wave but takes no lasting way from them. Light boats would outrun the current otherwise.
            state.follow(l.getGameTime(),slideX/mass,slideZ/mass,v);
            water.f.x-=mass*state.pushX;water.f.z-=mass*state.pushZ;
            // The engine's sea is flat, so it lets go of a hull on a crest. The real water there holds it all the same.
            double hold=ENGINE_DRAG*Math.max(0,awash-solid)/mass;
            hold/=1+DT*hold;
            water.f.add(mass*hold*(flowX-v.x),0,mass*hold*(flowZ-v.z));
            double flow=Math.hypot(flowX,flowZ);
            if(flow>1e-6){
                double push=carry((state.wayX*flowX+state.wayZ*flowZ)/flow,flow)*Math.min(1,2*total/mass)/flow;
                // The engine brakes against still water. Give back the share that the moving water would not take.
                push+=ENGINE_DRAG*solid/mass+dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData.getUniversalDrag(l);
                water.f.add(mass*push*flowX,0,mass*push*flowZ);
            }
        }
        // Solve heave with the waterline's own stiffness. Gravity is applied by Sable, so only its share is returned.
        double heave=(DT*(water.f.y-mass*gravity)-DT*DT*stiff*(v.y-rise))/(mass+DT*damp+DT*DT*stiff);
        if(total>0)water.f.y=mass*(heave/DT+gravity);
        double dry=1-Math.min(1,held*total/mass);
        if(leaving(l,ship,v,dry))water.f.y-=mass*spray(dry)*dry*v.y/DT;
        var impulse=water.f.mul(DT);
        var angular=water.moment.mul(DT);
        if(!impulse.isFinite() || !angular.isFinite())return false;
        if(impulse.length()>data.getMass()*2)impulse.normalize(data.getMass()*2);
        var dw=q.transform(data.getInverseInertiaTensor().transform(q.transformInverse(new Vector3d(angular))));
        var inertia=data.getInertiaTensor();
        double settle=1+(DT*dampTurn+DT*DT*stiffTurn)/Math.max(1e-3,2*(inertia.m00()+inertia.m11()+inertia.m22())/3);
        dw.x/=settle;dw.z/=settle;
        if(dw.length()>.35)dw.normalize(.35);
        // Same world-space velocity path as sail and rudder. Rapier impulse axes turn with the body.
        if(dw.isFinite())h.addLinearAndAngularVelocity(impulse.div(data.getMass()),dw);
        return true;
    }
}
