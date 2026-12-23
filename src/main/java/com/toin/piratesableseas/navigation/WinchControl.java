package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import java.util.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

public record WinchControl(BlockPos pos,int operator,int command,Vec3 station,Vec3 focus,double phase)
        implements CustomPacketPayload {
    public static final Type<WinchControl> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","winch"));
    public static final StreamCodec<FriendlyByteBuf,WinchControl> CODEC=CustomPacketPayload.codec(WinchControl::write,WinchControl::new);
    private WinchControl(FriendlyByteBuf b) {
        this(b.readBlockPos(),b.readVarInt(),b.readByte(),b.readVec3(),b.readVec3(),b.readDouble());
    }
    private void write(FriendlyByteBuf b) {
        b.writeBlockPos(pos).writeVarInt(operator).writeByte(command); b.writeVec3(station); b.writeVec3(focus); b.writeDouble(phase);
    }
    public Type<WinchControl> type(){return TYPE;}
    public static final Map<Integer,WinchControl> views=new HashMap<>();
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final class Session {
        final RigEntity winch, sail;
        final Vec3 destination;
        int age, input;
        boolean ready;
        long last;
        Session(RigEntity w,RigEntity s,Vec3 target) {
            winch=w; sail=s; destination=target; last=w.getLevel().getGameTime();
        }
    }
    public static Vec3 project(Player p,Vec3 local) {
        var v=localToWorld(p.level(),local);
        return v==null?local:new Vec3(v.x,v.y,v.z);
    }
    public static void handle(WinchControl msg,IPayloadContext ctx) {
        ctx.enqueueWork(()->{
            if(ctx.player() instanceof ServerPlayer p) {
                input(p,msg.pos,msg.command);
            } else if(msg.command==2) views.remove(msg.operator);
            else views.put(msg.operator,msg);
        });
    }
    static void input(ServerPlayer p,BlockPos pos,int command){
        Session s=sessions.get(p);
        if(s!=null && s.winch.getBlockPos().equals(pos) && command>=-1 && command<=2 && s.input!=2) {
            s.input=command;
            s.last=p.level().getGameTime();
        }
    }
    static void board(ServerPlayer p,RigEntity w,RigEntity s) {
        if(!p.mayBuild() || !p.level().mayInteract(p,s.getBlockPos()) || !p.level().mayInteract(p,w.getBlockPos()) || p.isPassenger()) return;
        if(sessions.containsKey(p)){sessions.get(p).input=2;return;}
        for(var entry:sessions.values()) if(entry.winch==w || entry.sail==s) {
            RigEntity.tell(p,"Guincho ocupado"); return;
        }
        var base=Vec3.atBottomCenterOf(w.getBlockPos());
        Vec3 best=null;
        double distance=36;
        for(var face:net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var target=base.relative(face,1.12);
            var delta=project(p,target).subtract(p.position());
            if(delta.lengthSqr()<distance && p.level().noCollision(p,p.getBoundingBox().move(delta))) {
                best=target;distance=delta.lengthSqr();
            }
        }
        if(best==null){RigEntity.tell(p,"Libere espaço junto ao guincho");return;}
        sessions.put(p,new Session(w,s,best));
        RigEntity.tell(p,"W • recolher   S • abrir   Shift • soltar");
    }
    static boolean occupied(RigEntity w) {
        for(var s:sessions.values()) if(s.winch==w) return true;
        return false;
    }
    static void tick(ServerLevel level) {
        for(var it=sessions.entrySet().iterator();it.hasNext();) {
            var entry=it.next();
            var p=entry.getKey();var s=entry.getValue();
            if(s.winch.getLevel()==null || p.isRemoved()){it.remove();continue;}
            if(s.winch.getLevel()!=level)continue;
            var pos=s.winch.getBlockPos();
            var sail=s.sail;
            var delta=project(p,s.destination).subtract(p.position());
            long elapsed=level.getGameTime()-s.last;
            boolean stop=p.serverLevel()!=level || !p.isAlive() || p.isRemoved() || p.isShiftKeyDown()
                    || p.isPassenger() || p.isSpectator() || !p.mayBuild() || s.input==2 || elapsed>30
                    || s.winch.isRemoved() || sail.isRemoved() || !sail.hasSail || sail.damage>=4
                    || s.winch.damage>=4 || SheetTool.endpoint(s.winch)!=sail || delta.lengthSqr()>(s.ready?2.25:36)
                    || !s.ready && ++s.age>44;
            if(!s.ready && delta.length()>.19) delta=delta.normalize().scale(.19);
            else s.ready=true;
            if(stop || !level.noCollision(p,p.getBoundingBox().move(delta))) {
                if(!sail.isRemoved() && sail.damage<4 && !sail.blocked){sail.target=sail.opening;sail.setChanged();}
                it.remove();
                if(!p.isRemoved() && !p.isFakePlayer()) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                        new WinchControl(pos,p.getId(),2,Vec3.ZERO,Vec3.ZERO,0));
                continue;
            }
            p.setPos(p.position().add(delta));
            var q=worldToLocal(level,p.position(),pos);
            Vec3 at=s.ready?s.destination:q==null?p.position():new Vec3(q.x,q.y,q.z);
            Vec3 focus=sail.getBlockPos().getCenter().add(0,-sail.height*.38,0);
            var aim=project(p,focus).subtract(p.getEyePosition());
            p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
            p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
            int drive=elapsed>6?0:s.input;
            if(sail.opening==60 && drive>0 || sail.opening==0 && drive<0)drive=0;
            if(s.ready) {
                int target=Math.clamp(sail.opening+2*drive,0,60);
                if(sail.target!=target){sail.target=target;sail.setChanged();}
            }
            if(!p.isFakePlayer() && (!s.ready || drive!=0 || level.getGameTime()%3==0))
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                        new WinchControl(pos,p.getId(),s.ready?drive:3,at,focus,sail.opening*Math.PI/10));
        }
    }
}
