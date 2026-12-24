package com.toin.piratesableseas.navigation;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** Puts fore-and-aft sails up and lets their booms swing with the wind. */
final class RigFit {
    private RigFit() {}
    /** The stay leads to the top of a mast this many blocks away. */
    record Stay(Direction aft,int run,int rise) {
        float rake() { return run/(float)rise; }
    }
    static Stay stay(Level l,BlockPos foot,Direction aft) {
        for(int i=1;i<=20;i++) {
            var base=foot.relative(aft,i);
            if(!l.hasChunkAt(base)) return null;
            int top=0;
            // The mast may stand on a deck above or below the foot of the stay.
            for(int y=28;y>0;y--) if(RigLayout.column(l,base.above(y))) { top=y; break; }
            if(top>=3) return new Stay(aft,i,top);
        }
        return null;
    }
    /** Blocks of mast below a hoop. */
    static int drop(Level l,BlockPos hoop) {
        int n=0;
        while(n<24 && l.hasChunkAt(hoop.below(n+1)) && (RigLayout.column(l,hoop.below(n+1))
                || l.getBlockState(hoop.below(n+1)).is(Rig.YARD.block.get()))) n++;
        return n;
    }
    /** The fore-and-aft sail whose luff runs along this part of the mast. */
    static RigEntity above(Level l,BlockPos mast) {
        for(int i=0;i<=13;i++) {
            var q=mast.above(i);
            if(!l.hasChunkAt(q) || !RigLayout.column(l,q) && !l.getBlockState(q).is(Rig.YARD.block.get())) return null;
            if(l.getBlockEntity(q) instanceof RigEntity r && r.foreAft()) return r.height>=i-2?r:null;
        }
        return null;
    }
    static Vec3 toLocal(BlockPos carrier,Direction bow,Vector3d v) {
        double a=Math.toRadians(bow.toYRot()),c=Math.cos(a),s=Math.sin(a);
        return carrier.getCenter().add(v.x*c-v.z*s,v.y,v.x*s+v.z*c);
    }

    static boolean raise(RigEntity r,Player p,CompoundTag plan,BlockHitResult hit,RigEntity bow) {
        var sail=ForeAft.of(plan.getInt("Cut"));
        int w=plan.contains("Width")?Math.clamp(plan.getInt("Width"),2,12):5;
        int h=plan.contains("Height")?Math.clamp(plan.getInt("Height"),2,12):4;
        var level=r.getLevel();
        var pos=r.getBlockPos();
        if(sail.stay && !r.kind.headstay()) { RigEntity.tell(p,sail.title+" • vai num estai ou no gurupés, à frente de um mastro"); return false; }
        if(!sail.stay && r.kind!=Rig.MAST_HOOP) { RigEntity.tell(p,sail.title+" • vai no aro do mastro"); return false; }
        Direction front;
        Stay line=null;
        if(sail.stay) {
            for(var d:bow!=null?List.of(bow.facing().getOpposite()):Direction.Plane.HORIZONTAL) {
                var found=stay(level,pos,d);
                if(found!=null && (line==null || found.run<line.run)) line=found;
            }
            if(line==null) { RigEntity.tell(p,"Falta um mastro alinhado atrás, até 20 blocos"); return false; }
            front=line.aft.getOpposite();
            int high=Math.min(12,line.rise-1),wide=Math.min(12,sail==ForeAft.JIB?Math.max(2,line.run*4/3):Math.max(2,line.run));
            if(h>high || w>wide) { RigEntity.tell(p,sail.title+" • aqui cabe até "+wide+" × "+high); return false; }
        } else {
            var side=hit.getDirection();
            front=bow!=null?bow.facing():side.getAxis().isHorizontal()?side.getOpposite():r.supportFacing();
            int high=Math.min(12,drop(level,pos));
            if(h>high) { RigEntity.tell(p,sail.title+" • mastro abaixo do aro • "+high+", a vela pede "+h); return false; }
        }
        float rake=line==null?0:line.rake();
        var blocks=blockers(level,pos,front,sail,w,h,rake);
        if(!blocks.isEmpty()) {
            show(level,p,blocks);
            RigEntity.tell(p,"Abra espaço para a vela • "+blocks.size()+(blocks.size()==1?" bloco":" blocos")+" no caminho");
            return false;
        }
        if(r.supportFacing()!=front) level.setBlock(pos,r.getBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,front),2);
        r.reverseMount=false;
        r.hungAt=level.getGameTime();
        r.rake=rake;
        r.angle=12;
        r.trimTarget=45;
        r.auto=true;
        r.backing=false;
        r.aback=0;
        r.pressure=0;
        r.blocked=r.measured=false;
        r.hasSail=true;
        r.opening=4;
        r.target=60;
        RigSounds.tie(r);
        RigEntity.tell(p,sail.title+" • a retranca acha o vento sozinha. "+(r.kind==Rig.BOWSPRIT?"Clique no gurupés ou no beque":sail.stay?"Clique no estai":"Clique no mastro")+" para comandar");
        return true;
    }

    /** Solid blocks where the sail hangs along the middle of the ship. Rigging does not count. */
    private static Set<BlockPos> blockers(Level l,BlockPos pos,Direction front,ForeAft sail,int w,int h,float rake) {
        var found=new LinkedHashSet<BlockPos>();
        var v=new Vector3d();
        int n=2*w,m=2*h;
        for(int j=0;j<=m;j++) for(int i=1;i<=n;i++) {
            sail.point(w,h,rake,0,1,i/(double)n,j/(double)m,v);
            var q=BlockPos.containing(toLocal(pos,front,v));
            if(q.equals(pos) || !l.hasChunkAt(q)) continue;
            var state=l.getBlockState(q);
            if(!state.canBeReplaced() && !(state.getBlock() instanceof RigBlock) && !state.getCollisionShape(l,q).isEmpty()) found.add(q);
        }
        return found;
    }
    private static void show(Level l,Player p,Set<BlockPos> blocks) {
        if(!(p instanceof ServerPlayer player) || player.isFakePlayer() || !(l instanceof ServerLevel server)) return;
        int left=24;
        for(var q:blocks) {
            if(left--==0) break;
            var at=localToWorld(l,q.getCenter());
            var c=at==null?q.getCenter():new Vec3(at.x,at.y,at.z);
            server.sendParticles(player,new DustParticleOptions(new org.joml.Vector3f(1,.25f,.12f),1.6f),true,c.x,c.y,c.z,9,.32,.32,.32,0);
        }
    }

    /** Wind over the sail in the rig frame: x to port, z to the bow. */
    static Vector3d wind(Level l,RigEntity r) {
        var w=Navigation.wind(l,r.getBlockPos());
        var v=new Vector3d(w.x(),0,w.z());
        var q=getOrientationFor(l,r.getBlockPos());
        if(q!=null) q.transformInverse(v);
        return v.rotateY(Math.toRadians(r.facing().toYRot()));
    }
    /** The boom goes where the wind blows, as far as the sheet allows. Laid aback, the crew holds it to windward. */
    static void tend(RigEntity r) {
        var w=wind(r.getLevel(),r);
        double speed=Math.hypot(w.x,w.z);
        double goal;
        if(speed<.05) goal=r.angle;
        else {
            int side=Math.abs(w.x)>.1*speed?(w.x>0?1:-1):r.angle<0?-1:1;
            double b=ForeAft.bearing(w.z,w.x);
            goal=side*(r.auto?ForeAft.best(b):Math.max(ForeAft.CLOSE,Math.abs(r.trimTarget)));
            if(r.aback>RigEntity.ABACK/2) goal=-side*Math.min(55,Math.abs(goal)+15);
        }
        int step=(int)Math.round(goal)-r.angle;
        if(Math.abs(step)<=(r.swinging?0:2)) { r.swinging=false; return; }
        r.swinging=true;
        int rate=r.angle*goal<0?5:2;
        r.angle=Math.clamp(r.angle+Math.clamp(step,-rate,rate),-ForeAft.LOOSE,ForeAft.LOOSE);
        if(r.angle==(int)Math.round(goal) || r.getLevel().getGameTime()%3==0) r.sync();
        else r.setChanged();
    }
}
