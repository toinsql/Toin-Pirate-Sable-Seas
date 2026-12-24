package com.toin.piratesableseas.navigation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/**
 * One pair of hands on one piece of rigging. The player walks up to it, the camera turns to what it moves, and the
 * movement keys work it. Every station of the deck runs on this session; what the keys do depends on the duty.
 */
public record WinchControl(BlockPos pos,int operator,int command,Vec3 station,Vec3 focus,double phase,int duty,int turn,BlockPos sail)
        implements CustomPacketPayload {
    public static final Type<WinchControl> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("sableseas","deck_station"));
    public static final StreamCodec<FriendlyByteBuf,WinchControl> CODEC=CustomPacketPayload.codec(WinchControl::write,WinchControl::new);
    /** Set or take in canvas with the winch. */
    public static final int REEF=0;
    /** Swing the yards of a mast, or the sheet of a fore-and-aft sail, and lay the canvas aback. */
    public static final int BRACE=1;
    /** Haul the lower corner of a square sail. */
    public static final int CLEW=2;
    /** A small sail worked by hand from its own mast or stay. */
    public static final int HAND=3;
    public static final int HELM=4,LOFT=5,SHROUD=6,WEATHER=7,OAR=8;
    /** The bilge pump, the lookout in the top, all the sails ahead of the masts together, and the rope that holds the ship to the quay. */
    public static final int PUMP=9,LOOKOUT=10,HEADS=11,MOOR=12;
    /** At these the player looks around freely. */
    public static boolean gazes(int duty) { return duty==HELM || duty==LOOKOUT; }
    /** Commands besides -1, 0 and 1. The server answers with APPROACH while the player is still walking up. */
    public static final int LEAVE=2,APPROACH=3,TURN_ABACK=4,AUTO=5,OPEN=6;

    private WinchControl(FriendlyByteBuf b) {
        this(b.readBlockPos(),b.readVarInt(),b.readByte(),b.readVec3(),b.readVec3(),b.readDouble(),b.readByte(),b.readByte(),b.readBlockPos());
    }
    /** What a client sends: keys and nothing else. */
    public WinchControl(BlockPos pos,int command,int turn) { this(pos,0,command,Vec3.ZERO,Vec3.ZERO,0,0,turn,BlockPos.ZERO); }
    private void write(FriendlyByteBuf b) {
        b.writeBlockPos(pos).writeVarInt(operator).writeByte(command); b.writeVec3(station); b.writeVec3(focus); b.writeDouble(phase);
        b.writeByte(duty).writeByte(turn); b.writeBlockPos(sail);
    }
    public Type<WinchControl> type(){return TYPE;}
    /** Way the hands move right now, for the arms of the player. */
    public int effort() { return command==1 || command==-1 ? command : command==0 ? turn : 0; }
    public static final Map<Integer,WinchControl> views=new HashMap<>();
    private static final Map<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final class Session {
        final int duty;
        final BlockPos post;
        final RigEntity winch, sail;
        final Vec3 destination;
        final List<RigEntity> group;
        final int[] detour=new int[1];
        int age, input, turn, beat, stuck;
        boolean ready;
        long last;
        Session(int duty,BlockPos post,RigEntity w,RigEntity s,Vec3 target) {
            this.duty=duty; this.post=post.immutable(); winch=w; sail=s; destination=target; last=w.getLevel().getGameTime();
            group=s!=null && duty==BRACE?Navigation.sameMast(s):duty==HEADS?Fittings.headsails(w):s==null?List.of():List.of(s);
        }
    }
    public static Vec3 project(Player p,Vec3 local) {
        var v=localToWorld(p.level(),local);
        return v==null?local:new Vec3(v.x,v.y,v.z);
    }
    public static void handle(WinchControl msg,IPayloadContext ctx) {
        ctx.enqueueWork(()->{
            if(ctx.player() instanceof ServerPlayer p) {
                input(p,msg.pos,msg.command,msg.turn);
            } else if(msg.command==LEAVE) views.remove(msg.operator);
            else if(msg.command==OPEN) {
                views.remove(msg.operator);
                if(ctx.player().level().getBlockEntity(msg.pos) instanceof RigEntity rig && rig.kind==Rig.SAIL_LOFT) LoftScreen.open(rig);
            } else views.put(msg.operator,msg);
        });
    }
    static void input(ServerPlayer p,BlockPos pos,int command){ input(p,pos,command,0); }
    static void input(ServerPlayer p,BlockPos pos,int command,int turn){
        Session s=sessions.get(p);
        if(s==null || !s.post.equals(pos) || s.input==LEAVE || turn<-1 || turn>1) return;
        if(command>=-1 && command<=LEAVE) {
            s.input=command;
            s.turn=turn;
            s.last=p.level().getGameTime();
        } else if(s.ready && command==TURN_ABACK && s.sail!=null && s.sail.hasSail && (s.duty<=HAND && s.duty!=CLEW || s.duty==HEADS)) lay(p,s,!s.sail.backing);
        else if(s.ready && command==AUTO && s.sail!=null && s.sail.foreAft()) {
            boolean auto=!s.sail.auto;
            for(var r:s.group) if(r.foreAft() && !r.isRemoved()) {
                r.auto=auto;
                if(!auto) r.trimTarget=Math.max(ForeAft.CLOSE,Math.abs(r.angle));
                r.sync();
            }
            RigEntity.tell(p,s.sail.auto?"Escota automática":"Escota na mão");
        }
    }
    private static void lay(ServerPlayer p,Session s,boolean aback) {
        boolean changed=false;
        for(var r:s.group) if(r.backing!=aback && !r.isRemoved() && r.hasSail) { r.backing=aback; r.sync(); changed=true; }
        if(changed) RigEntity.tell(p,aback?"Pano por davante • o navio freia e dá ré":"Pano cheio • avante");
    }

    static void board(ServerPlayer p,RigEntity w,RigEntity s) { board(p,w,s,REEF); }
    static boolean board(ServerPlayer p,RigEntity w,RigEntity s,int duty) { return board(p,w.getBlockPos(),w,s,duty); }
    static boolean board(ServerPlayer p,BlockPos post,RigEntity w,RigEntity s,int duty) {
        if(!p.mayBuild() || s!=null && !p.level().mayInteract(p,s.getBlockPos()) || !p.level().mayInteract(p,post) || p.isPassenger()) return false;
        if(sessions.containsKey(p)){sessions.get(p).input=LEAVE;return true;}
        if(duty!=WEATHER) for(var entry:sessions.values()) if(entry.post.equals(post) || s!=null && entry.sail==s && entry.duty==duty) {
            RigEntity.tell(p,"Posto ocupado"); return true;
        }
        var here=worldToLocal(p.level(),p.position(),post);
        Vec3 stand=here==null?p.position():new Vec3(here.x,here.y,here.z),best=null;
        // Nobody has to climb the mast to look at a vane or at a shroud.
        if(duty==WEATHER || duty==SHROUD) best=stand;
        else if(duty==HEADS && project(p,Vec3.atBottomCenterOf(post).add(0,1,0)).distanceToSqr(p.position())<36) best=Vec3.atBottomCenterOf(post).add(0,1,0);
        else if(duty==LOOKOUT) best=project(p,Vec3.atBottomCenterOf(post).add(0,.14,0)).distanceToSqr(p.position())<36?Vec3.atBottomCenterOf(post).add(0,.14,0):null;
        else {
            var base=Vec3.atBottomCenterOf(post);
            double distance=60;
            for(var face:Direction.Plane.HORIZONTAL) {
                if((duty==HELM || duty==OAR) && face!=w.supportFacing().getOpposite()) continue;
                for(int down=0;down<=(duty==HAND?1:0);down++) {
                    var target=base.relative(face,1.12).add(0,-down,0);
                    var delta=project(p,target).subtract(p.position());
                    double far=delta.lengthSqr();
                    if(far>=36 || far+shade(s,face,duty)>=distance || !free(p,post,delta)) continue;
                    if(duty!=REEF && !floor(p.level(),target)) continue;
                    best=target;distance=far+shade(s,face,duty);
                }
            }
        }
        if(best==null){
            if(duty==HAND) return false;
            if(duty==LOFT) {
                if(!p.isFakePlayer()) PacketDistributor.sendToPlayer(p,new WinchControl(post,p.getId(),OPEN,Vec3.ZERO,Vec3.ZERO,0,duty,0,post));
                return true;
            }
            RigEntity.tell(p,"Libere espaço junto ao posto");
            return true;
        }
        var session=new Session(duty,post,w,s,best);
        sessions.put(p,session);
        return true;
    }
    /** At the mast, the side away from the boom sees the whole sail. Under the boom there is only wood to look at. */
    private static double shade(RigEntity s,Direction face,int duty) {
        if(duty!=HAND || s==null || !s.foreAft() || s.kindOfSail().stay) return 0;
        var bow=s.facing();
        if(face==bow.getOpposite()) return 16;
        return face.getAxis()!=bow.getAxis() && face==(s.angle<0?bow.getClockWise():bow.getCounterClockWise())?9:0;
    }
    private static boolean floor(net.minecraft.world.level.Level l,Vec3 feet) {
        var q=BlockPos.containing(feet.x,feet.y-.4,feet.z);
        return l.hasChunkAt(q) && !l.getBlockState(q).getCollisionShape(l,q).isEmpty();
    }
    static boolean occupied(RigEntity w) {
        for(var s:sessions.values()) if(s.winch==w) return true;
        return false;
    }
    private static boolean broken(Session s) {
        if(s.winch.isRemoved() || s.winch.damage>=4) return true;
        if(s.sail==null) return false;
        if(s.sail.isRemoved() || s.sail.damage>=4 || !s.sail.hasSail && s.duty!=SHROUD) return true;
        return s.duty!=HAND && s.duty!=OAR && s.duty!=HEADS && SheetTool.endpoint(s.winch)!=s.sail;
    }
    static void tick(ServerLevel level) {
        for(var it=sessions.entrySet().iterator();it.hasNext();) {
            var entry=it.next();
            var p=entry.getKey();var s=entry.getValue();
            if(s.winch.getLevel()==null || p.isRemoved()){it.remove();continue;}
            if(s.winch.getLevel()!=level)continue;
            var delta=project(p,s.destination).subtract(p.position());
            long elapsed=level.getGameTime()-s.last;
            // A stall of a second or two on either side must not throw anybody off the ropes.
            boolean stop=p.serverLevel()!=level || !p.isAlive() || p.isRemoved() || p.isShiftKeyDown()
                    || p.isPassenger() || p.isSpectator() || !p.mayBuild() || s.input==LEAVE || elapsed>60
                    || broken(s) || delta.lengthSqr()>(s.ready?2.25:36) || !s.ready && ++s.age>44;
            if(!s.ready && delta.length()>.19) delta=around(p,s.post,s.detour,delta.normalize().scale(.19));
            else s.ready=true;
            boolean loft=s.ready && s.duty==LOFT;
            // A wave that tips the deck under somebody is no reason to let go of the ropes.
            if(!free(p,s.post,delta) && !(s.ready && delta.lengthSqr()<.25)) {
                if(++s.stuck>12) stop=true;
                else delta=Vec3.ZERO;
            } else s.stuck=0;
            if(stop || loft) {
                if(s.duty==REEF || s.duty==HAND || s.duty==HEADS) for(var r:s.group) if(!r.isRemoved() && r.hasSail && r.damage<4 && !r.blocked) {
                    r.target=r.opening;r.setChanged();
                }
                it.remove();
                if(!p.isRemoved() && !p.isFakePlayer()) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                        new WinchControl(s.post,p.getId(),loft && !stop?OPEN:LEAVE,Vec3.ZERO,Vec3.ZERO,0,s.duty,0,s.post));
                continue;
            }
            p.setPos(p.position().add(delta));
            var q=worldToLocal(level,p.position(),s.post);
            Vec3 at=s.ready?s.destination:q==null?p.position():new Vec3(q.x,q.y,q.z);
            Vec3 focus=focus(s);
            if(!s.ready || !gazes(s.duty)) {
                var aim=project(p,focus).subtract(p.getEyePosition());
                p.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
                p.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,aim.horizontalDistance())));
            }
            int drive=elapsed>6?0:s.input,turn=elapsed>6?0:s.turn;
            if(s.ready) {
                int done=work(level,p,s,drive,turn);
                if((done&1)==0) drive=0;
                if((done&2)==0) turn=0;
            }
            if(!p.isFakePlayer() && (!s.ready || drive!=0 || turn!=0 || level.getGameTime()%3==0))
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,
                        new WinchControl(s.post,p.getId(),s.ready?drive:APPROACH,at,focus,phase(s),s.duty,turn,s.sail==null?s.post:s.sail.getBlockPos()));
        }
    }
    /**
     * Room for the body over there. A player stands upright while the deck leans, so near a mast or a wheel the head would always
     * touch the wood. Aboard, the room is measured the way the ship sees it, with the body square to the deck.
     */
    static boolean free(Player p,BlockPos post,Vec3 step) {
        var to=worldToLocal(p.level(),p.position().add(step),post);
        if(to!=null) return p.level().noCollision(null,new net.minecraft.world.phys.AABB(to.x-.24,to.y+.3,to.z-.24,to.x+.24,to.y+1.75,to.z+.24));
        var b=p.getBoundingBox().move(step);
        return p.level().noCollision(p,new net.minecraft.world.phys.AABB(b.minX+.04,b.minY+.36,b.minZ+.04,b.maxX-.04,b.maxY,b.maxZ-.04));
    }
    /** Step toward the post, or past a mast or a cleat that stands in the way. Keeps to one side until the way is free. */
    static Vec3 around(ServerPlayer p,BlockPos post,int[] detour,Vec3 step) {
        if(free(p,post,step)) return step;
        for(int side:detour[0]!=0?detour:new int[]{1,-1}) for(int turn=35;turn<=105;turn+=35) {
            var way=new Vec3(step.x,0,step.z).yRot((float)Math.toRadians(side*turn));
            if(way.lengthSqr()<1e-4 || !free(p,post,way)) continue;
            detour[0]=side;
            return way;
        }
        detour[0]=0;
        return step;
    }
    /** Bit 1 when forward and back did something this tick, bit 2 when left and right did. */
    private static int work(ServerLevel level,ServerPlayer p,Session s,int drive,int turn) {
        var sail=s.sail;
        int done=0;
        s.beat++;
        switch(s.duty) {
            case REEF,HAND -> {
                int target=Math.clamp(sail.opening+2*drive,0,60);
                if(sail.target!=target && !sail.blocked){sail.target=target;sail.setChanged();}
                if(drive>0 && sail.opening<60 || drive<0 && sail.opening>0) done|=1;
                if(s.duty==HAND && turn!=0 && swing(p,s,turn)) done|=2;
            }
            case HEADS -> {
                for(var r:s.group) {
                    if(r.isRemoved() || !r.hasSail || r.damage>=4 || r.blocked) continue;
                    int target=Math.clamp(r.opening+2*drive,0,60);
                    if(r.target!=target) { r.target=target; r.setChanged(); }
                    if(drive>0 && r.opening<60 || drive<0 && r.opening>0) done|=1;
                }
                if(turn!=0 && swing(p,s,turn)) done|=2;
            }
            case PUMP -> {
                if(drive!=0) {
                    if(Fittings.pump(level,s.winch,Fittings.HAND,true)>0 && s.beat%20==0) p.causeFoodExhaustion(.1f);
                    done|=1;
                } else if(s.beat%10==0) Fittings.sound(level,s.winch);
            }
            case MOOR -> {
                if(s.winch.moor==null) s.input=LEAVE;
                else if(drive!=0 && Moorings.haul(s.winch,-.06*drive)) done|=1;
            }
            case BRACE -> {
                if(drive!=0) {
                    // Forward fills the canvas, back lays it aback.
                    lay(p,s,drive>0);
                    if(sail.aback>0 && sail.aback<RigEntity.ABACK) done|=1;
                }
                if(turn!=0 && swing(p,s,turn)) done|=2;
            }
            case CLEW -> {
                if(drive!=0 && s.beat%7==0) SheetTool.haul(s.winch,p,Math.clamp(s.winch.rigging.trim-drive,0,4));
                if(drive<0 && s.winch.rigging.trim<4 || drive>0 && s.winch.rigging.trim>0) done|=1;
            }
            case HELM -> {
                int angle=Math.clamp(s.winch.angle+turn,-45,45);
                if(angle!=s.winch.angle) {
                    s.winch.angle=angle;
                    if(angle==0) RigSounds.play(s.winch,net.minecraft.sounds.SoundEvents.BELL_BLOCK,.35f,1.65f);
                    s.winch.sync();
                    done|=2;
                }
            }
            case SHROUD -> {
                if(drive<0 && s.beat%8==0) {
                    s.winch.rigging.line.overload=Math.max(0,s.winch.rigging.line.overload-6);
                    RigSounds.play(s.winch,com.toin.piratesableseas.registry.ModSounds.HAUL.get(),.3f,.9f);
                }
                if(drive<0) done|=1;
            }
            case OAR -> {
                int pulling=Oars.row(level,s.winch,-drive,turn);
                if(pulling>0) {
                    // Rowing a ship is work. A meal carries a player for a few minutes of it.
                    if(s.beat%20==0) p.causeFoodExhaustion(.12f);
                    if(drive!=0) done|=1;
                    if(turn!=0) done|=2;
                }
            }
            default -> {}
        }
        return done;
    }
    /** Turns a yard, or hauls the boom toward the side that the player pressed. */
    private static boolean swing(ServerPlayer p,Session s,int turn) {
        var sail=s.sail;
        if(sail.foreAft()) {
            int sheet=sail.auto?Math.abs(sail.angle):Math.abs(sail.trimTarget);
            var tip=sail.kindOfSail().point(sail.width,sail.height,sail.rake,sail.angle,1,1,1,new org.joml.Vector3d());
            int side=sail.angle<0?-1:1;
            double t=Math.toRadians(sail.angle);
            // Which way the boom end moves when the sheet runs out, seen by the player.
            var out=new org.joml.Vector3d(side*Math.cos(t),0,side*Math.sin(t));
            var a=project(p,RigFit.toLocal(sail.getBlockPos(),sail.facing(),tip));
            var b=project(p,RigFit.toLocal(sail.getBlockPos(),sail.facing(),new org.joml.Vector3d(tip).add(out)));
            double yaw=Math.toRadians(p.getYRot());
            double right=-(b.x-a.x)*Math.cos(yaw)-(b.z-a.z)*Math.sin(yaw);
            int step=(right*turn>=0?1:-1)*2;
            int next=Math.clamp(sheet+step,ForeAft.CLOSE,ForeAft.LOOSE);
            boolean moved=false;
            for(var r:s.group) {
                if(r.isRemoved() || !r.foreAft() || r.damage>=4 || !r.auto && next==Math.abs(r.trimTarget)) continue;
                r.auto=false;
                r.trimTarget=next;
                r.setChanged();
                moved=true;
            }
            return moved;
        }
        boolean moved=false;
        for(var r:s.group) {
            if(r.isRemoved() || !r.hasSail || r.damage>=4) continue;
            int next=Math.clamp(r.trimTarget+2*turn,-75,75);
            moved|=next!=r.trimTarget;
            r.trimTarget=next;
            r.setChanged();
        }
        return moved;
    }
    private static Vec3 focus(Session s) {
        var sail=s.sail;
        if(s.duty==OAR) return s.post.getCenter().relative(s.winch.supportFacing(),3.4).add(0,-1.8,0);
        if(gazes(s.duty)) return s.post.getCenter().relative(s.winch.supportFacing(),24).add(0,1.5,0);
        if(s.duty==PUMP) return s.post.getCenter().relative(s.winch.supportFacing(),.35).add(0,.1,0);
        if(s.duty==MOOR) { var lead=Moorings.lead(s.winch); return s.post.getCenter().add(lead==null?new Vec3(0,.4,0):lead.scale(.5)); }
        if(s.duty==HEADS) {
            var sum=Vec3.ZERO;
            int n=0;
            for(var r:s.group) if(!r.isRemoved() && r.foreAft()) { sum=sum.add(middle(r)); n++; }
            return n==0?s.post.getCenter():sum.scale(1./n);
        }
        if(s.duty==CLEW) return s.post.getCenter().add(RunningRigging.attachment(s.winch,sail,sail.angle));
        if(sail==null) return s.post.getCenter().add(0,s.duty==LOFT?.35:0,0);
        if(sail.foreAft()) return middle(sail);
        return sail.getBlockPos().getCenter().add(0,s.duty==SHROUD?0:-sail.height*(s.duty==BRACE?.22:.38),0);
    }
    private static Vec3 middle(RigEntity sail) {
        return RigFit.toLocal(sail.getBlockPos(),sail.facing(),
                sail.kindOfSail().point(sail.width,sail.height,sail.rake,sail.angle*.6,.35+.65*sail.opening/60.,.45,.5,new org.joml.Vector3d()));
    }
    private static double phase(Session s) {
        return Math.PI*switch(s.duty) {
            case REEF -> s.sail.opening/10.;
            case BRACE,HAND,HEADS -> s.sail.opening/10.+s.sail.angle/12.+s.sail.aback/8.;
            case PUMP -> s.beat/5.;
            case CLEW -> s.beat/10.;
            case HELM -> s.winch.angle/9.;
            default -> s.beat/14.;
        };
    }
}
