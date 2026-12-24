package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.Sable;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** A rope between two bollards, from ship to quay or from ship to ship. It only ever pulls, and the hands at it can shorten it. */
final class Moorings {
    static final float SHORTEST=1.2f,LONGEST=24;
    /** Stretch at which the rope parts. */
    static final double BREAKING=14;
    private static final Map<ServerPlayer,BlockPos> pending=new WeakHashMap<>();
    private Moorings() {}

    /** Speed that the rope gives back per second, for a stretch in blocks and the speed at which its ends run apart. */
    static double pull(double stretch,double parting) {
        if(stretch<=0) return 0;
        return Math.clamp(1.1*stretch+1.6*parting*Math.min(1,stretch),0,7);
    }
    static RigEntity end(RigEntity r) {
        return r.moor!=null && r.getLevel().hasChunkAt(r.moor) && r.getLevel().getBlockEntity(r.moor) instanceof RigEntity o
                && o.kind==Rig.BOLLARD && r.getBlockPos().equals(o.moor)?o:null;
    }
    static Vector3d world(Level level,BlockPos pos) {
        var v=localToWorld(level,pos.getCenter());
        return v==null?new Vector3d(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5):v;
    }

    static void interact(ServerLevel level,RigEntity r,ServerPlayer p,ItemStack s) {
        if(r.moor!=null && level.hasChunkAt(r.moor) && end(r)==null) { r.moor=null; r.sync(); }
        if(r.moor!=null) {
            if(s.is(Items.SHEARS) || p.isShiftKeyDown()) { cast(level,r,!p.isCreative()); RigEntity.tell(p,"Navio solto"); }
            else if(!WinchControl.board(p,r,null,WinchControl.MOOR)) RigEntity.tell(p,"Libere espaço junto ao cabeço");
            return;
        }
        var from=pending.get(p);
        var first=from!=null && level.hasChunkAt(from) && level.getBlockEntity(from) instanceof RigEntity o && o!=r && o.kind==Rig.BOLLARD && o.moor==null?o:null;
        if(first==null) {
            if(!s.is(Items.LEAD) && !p.isCreative()) { RigEntity.tell(p,"Cabeço • use uma guia para passar o cabo"); return; }
            pending.put(p,r.getBlockPos().immutable());
            RigSounds.tie(r);
            RigEntity.tell(p,"Cabo na mão • agora clique no cabeço do cais ou do outro navio");
            return;
        }
        double far=world(level,from).distance(world(level,r.getBlockPos()));
        if(Sable.HELPER.getContaining(level,from)==Sable.HELPER.getContaining(level,r.getBlockPos())) { pending.remove(p); RigEntity.tell(p,"Os dois cabeços estão no mesmo lugar • amarre no cais ou em outro navio"); return; }
        if(far>LONGEST) { RigEntity.tell(p,"Longe demais • "+Math.round(far)+" de "+(int)LONGEST+" blocos"); return; }
        if(!p.isCreative()) {
            int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Items.LEAD));
            if(slot<0) { RigEntity.tell(p,"Falta uma guia"); return; }
            p.getInventory().removeItem(slot,1);
        }
        pending.remove(p);
        tie(first,r,(float)far);
        RigEntity.tell(p,"Navio amarrado • clique no cabeço para puxar ou soltar cabo");
    }
    static void tie(RigEntity a,RigEntity b,float length) {
        a.moor=b.getBlockPos().immutable(); b.moor=a.getBlockPos().immutable();
        a.slack=b.slack=Math.clamp(length,SHORTEST,LONGEST);
        a.sync(); b.sync();
        RigSounds.tie(a); RigSounds.tie(b);
    }
    static void cast(ServerLevel level,RigEntity r,boolean give) {
        var other=end(r);
        r.moor=null;
        r.sync();
        if(other!=null) { other.moor=null; other.sync(); }
        RigSounds.play(r,SoundEvents.LEASH_KNOT_BREAK,.8f,.9f);
        if(give) net.minecraft.world.level.block.Block.popResource(level,r.getBlockPos(),new ItemStack(Items.LEAD));
    }
    /** Hauls in with a positive step and pays out with a negative one. */
    static boolean haul(RigEntity r,double step) {
        float next=(float)Math.clamp(r.slack-step,SHORTEST,LONGEST);
        if(next==r.slack) return false;
        r.slack=next;
        var other=end(r);
        if(other!=null) other.slack=next;
        if(r.getLevel().getGameTime()%5==0) { r.sync(); if(other!=null) other.sync(); }
        else r.setChanged();
        return true;
    }

    static void tick(ServerLevel level,RigEntity r) {
        if(r.moor==null) return;
        var here=Sable.HELPER.getContaining(level,r.getBlockPos());
        var there=Sable.HELPER.getContaining(level,r.moor);
        // One end does the sum for both. A bollard ashore leaves it to the ship.
        if(here==null || there!=null && r.getBlockPos().compareTo(r.moor)>0) return;
        if(level.hasChunkAt(r.moor) && end(r)==null) { cast(level,r,true); return; }
        var a=world(level,r.getBlockPos());
        var b=world(level,r.moor);
        var line=new Vector3d(b.x-a.x,0,b.z-a.z);
        double high=b.y-a.y,flat=line.length();
        double room=Math.sqrt(Math.max(.25,r.slack*r.slack-high*high));
        double stretch=flat-room;
        if(stretch>BREAKING || Math.abs(high)>LONGEST) {
            RigSounds.play(r,SoundEvents.LEASH_KNOT_BREAK,1.4f,.6f);
            for(var p:Fittings.aboard(level,r,3)) RigEntity.tell(p,"O cabo de amarração arrebentou");
            cast(level,r,false);
            return;
        }
        if(stretch<=0 || flat<1e-3) return;
        line.div(flat);
        double parting=0;
        var va=getVelocityAtWorldPoint(level,r.getBlockPos(),a);
        if(va!=null) parting-=va.dot(line);
        if(there!=null) { var vb=getVelocityAtWorldPoint(level,r.moor,b); if(vb!=null) parting+=vb.dot(line); }
        double ma=getSubLevelMass(level,r.getBlockPos()),mb=there==null?0:getSubLevelMass(level,r.moor);
        if(ma<=0) return;
        double mass=mb>0?ma*mb/(ma+mb):ma;
        double force=mass*pull(stretch,parting);
        applySailForce(level,r.getBlockPos(),force*line.x,force*line.z,a.x,a.z,.05);
        if(mb>0) applySailForce(level,r.moor,-force*line.x,-force*line.z,b.x,b.z,.05);
        if(stretch>1.5 && level.getGameTime()%50==0) RigSounds.play(r,com.toin.piratesableseas.registry.ModSounds.HAUL.get(),.25f,.7f);
    }
    /** One end draws the rope, the same one that does the sum. */
    static boolean leads(RigEntity r) {
        if(r.moor==null) return false;
        // The world of a Ponder lesson has no ships, and only one end of its rope is told about the other.
        if(r.getLevel().getClass().getSimpleName().equals("PonderLevel")) return true;
        return Sable.HELPER.getContaining(r.getLevel(),r.getBlockPos())!=null
                && (Sable.HELPER.getContaining(r.getLevel(),r.moor)==null || r.getBlockPos().compareTo(r.moor)<0);
    }
    /** Where the other bollard is now, seen from this one, in the frame of this one. Null when it is out of sight. */
    static Vec3 lead(RigEntity r) {
        if(r.moor==null) return null;
        var b=world(r.getLevel(),r.moor);
        var own=worldToLocal(r.getLevel(),new Vec3(b.x,b.y,b.z),r.getBlockPos());
        var c=r.getBlockPos().getCenter();
        return own==null?new Vec3(b.x-c.x,b.y-c.y,b.z-c.z):new Vec3(own.x-c.x,own.y-c.y,own.z-c.z);
    }
}
