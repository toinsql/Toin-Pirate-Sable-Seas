package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.giants.anim.*;
import com.toin.piratesableseas.giants.creature.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;

/** Who is inside which whale, and how they get back out. Every whale with somebody in it has a stomach of its own in {@link #PLACE}. */
public final class Belly {
    public static final ResourceKey<Level> PLACE=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("sableseas","belly"));
    private static final TicketType<ChunkPos> HOLD=TicketType.create("sableseas_whale",Comparator.comparingLong(ChunkPos::toLong),100);
    private static final String HOME="sableseas_swallowed";
    private static final double HIGH=96;
    private static final class Cell {
        UUID whale;
        ResourceKey<Level> sea;
        Vec3 last;
        float yaw;
        Barriga body;
        int spot,empty,lost;
        boolean sneezing,off;
    }
    private static final List<Cell> CELLS=new ArrayList<>();
    private Belly() {}
    static void forget() { CELLS.clear(); }

    public static void swallow(Baleia whale,ServerPlayer p) {
        var server=whale.getServer();
        var level=server==null?null:server.getLevel(PLACE);
        if(level==null || p.isRemoved() || p.level()==level) return;
        var cell=CELLS.stream().filter(c->c.whale.equals(whale.getUUID())).findFirst().orElse(null);
        if(cell==null) {
            cell=new Cell();
            cell.whale=whale.getUUID();
            int spot=0;
            while(taken(spot)) spot++;
            cell.spot=spot;
            var at=new Vec3(spot*640+8,HIGH,8);
            var chunk=new ChunkPos((int)at.x>>4,(int)at.z>>4);
            level.getChunkSource().addRegionTicket(HOLD,chunk,4,chunk);
            for(int x=-1;x<=1;x++) for(int z=-2;z<=2;z++) level.getChunk(chunk.x+x,chunk.z+z);
            cell.body=(Barriga)Creatures.BARRIGA.type().get().create(level);
            cell.body.setPos(at);
            cell.body.face(0);
            level.addFreshEntity(cell.body);
            CELLS.add(cell);
        }
        cell.sea=whale.level().dimension();
        cell.last=whale.position();
        // The water around her would go to sleep the moment the last one out there is swallowed.
        keep((ServerLevel)whale.level(),cell.last);
        cell.empty=0;
        var home=new CompoundTag();
        home.putString("dim",whale.level().dimension().location().toString());
        home.putDouble("x",p.getX()); home.putDouble("y",p.getY()); home.putDouble("z",p.getZ());
        p.getPersistentData().put(HOME,home);
        whale.inside.add(p.getUUID());
        p.stopRiding();
        GiantSounds.play((ServerLevel)whale.level(),whale.mouth(),GiantSounds.GULP,7,.7f);
        var t=cell.body.throat();
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,50,0,false,false));
        p.teleportTo(level,t.x+(p.getRandom().nextDouble()-.5)*2,t.y,t.z,180,12);
        // Down the slide.
        p.setDeltaMovement(0,-.2,-1.15);
        p.hurtMarked=true;
        p.fallDistance=0;
        GiantSounds.play(level,t,GiantSounds.GULP,3,.9f);
    }
    /** The whale has to go on living out there, even when the only player of the world is inside of her: an empty dimension stops after
     *  fifteen seconds, tickets or not. */
    private static void keep(ServerLevel sea,Vec3 at) {
        var c=new ChunkPos((int)Math.floor(at.x)>>4,(int)Math.floor(at.z)>>4);
        sea.getChunkSource().addRegionTicket(HOLD,c,5,c);
        sea.resetEmptyTime();
    }
    private static boolean taken(int spot) { for(var c:CELLS) if(c.spot==spot) return true; return false; }

    /** The nerves won. The whale has to be able to sneeze before it does. */
    public static void sneeze(Barriga body) { for(var c:CELLS) if(c.body==body) c.sneezing=true; }

    /** Out they all go, with whatever was lying around in there. */
    public static void spit(Baleia whale,Vec3 at,Vec3 way) {
        for(var c:CELLS) if(c.whale.equals(whale.getUUID())) { out(c,(ServerLevel)whale.level(),at,way); whale.inside.clear(); return; }
    }
    private static void out(Cell c,ServerLevel sea,Vec3 at,Vec3 way) {
        var level=(ServerLevel)c.body.level();
        int n=0;
        // Into the open air, wherever her mouth happens to be: over the waves, and over whatever stands there.
        int bx=(int)Math.floor(at.x),bz=(int)Math.floor(at.z);
        sea.getChunk(bx>>4,bz>>4);
        at=new Vec3(at.x,Math.max(at.y,Math.max(Waters.surface(sea,at.x,at.z),sea.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,bx,bz))+1.5),at.z);
        for(var p:c.body.guests()) {
            free(p,sea,at.add((n%3-1)*1.2,(n/3)*1.2,0),way);
            Feats.give(p,"jonas");
            n++;
        }
        for(var i:level.getEntitiesOfClass(ItemEntity.class,new AABB(c.body.position(),c.body.position()).inflate(70))) {
            var d=new ItemEntity(sea,at.x,at.y,at.z,i.getItem().copy());
            d.setDeltaMovement(way.scale(.6).add(sea.random.nextGaussian()*.15,sea.random.nextGaussian()*.1,sea.random.nextGaussian()*.15));
            sea.addFreshEntity(d);
            i.discard();
        }
        if(n>0) c.body.loot(sea,"prize",at,null);
        c.off=true;
    }
    private static void free(ServerPlayer p,ServerLevel sea,Vec3 at,Vec3 way) {
        p.getPersistentData().remove(HOME);
        float yaw=(float)Math.toDegrees(Math.atan2(-way.x,way.z));
        p.teleportTo(sea,at.x,at.y,at.z,yaw,-8);
        p.setDeltaMovement(way);
        p.hurtMarked=true;
        p.fallDistance=0;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,90,0,false,false));
        p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,160,0,false,false));
    }

    static void tick(MinecraftServer server) {
        var level=server.getLevel(PLACE);
        if(level==null) return;
        for(int i=CELLS.size()-1;i>=0;i--) {
            var c=CELLS.get(i);
            if(c.off || c.body.isRemoved()) { c.body.discard(); CELLS.remove(i); continue; }
            var sea=server.getLevel(c.sea);
            var chunk=c.body.chunkPosition();
            if(server.getTickCount()%40==0) level.getChunkSource().addRegionTicket(HOLD,chunk,4,chunk);
            var guests=c.body.guests();
            c.empty=guests.isEmpty()?c.empty+1:0;
            if(sea!=null && server.getTickCount()%20==0) keep(sea,c.last);
            var whale=sea==null?null:sea.getEntity(c.whale) instanceof Baleia w && !w.carcass()?w:null;
            if(whale!=null) {
                c.lost=0;
                c.last=whale.position();
                c.yaw=whale.m.yaw;
                if(c.sneezing && c.body.act()!=BellyAnim.SNEEZE && !whale.thrown) { whale.act(WhaleAnim.SNEEZE); c.body.act(BellyAnim.SNEEZE); }
            } else if(sea!=null && ++c.lost>100) {
                // She is gone or dead: the way out is wherever she was.
                var at=new Vec3(c.last.x,Waters.surface(sea,c.last.x,c.last.z)+1.5,c.last.z);
                out(c,sea,at,new Vec3(0,.7,0));
                continue;
            }
            if(c.empty>200) {
                if(sea!=null) out(c,sea,c.last.add(0,2,0),new Vec3(0,.3,0));
                c.off=true;
            }
        }
        // Someone who logged out in there and whose whale is no more.
        if(server.getTickCount()%40==0) for(var p:List.copyOf(level.players())) {
            if(p.isSpectator() || p.isCreative() || CELLS.stream().anyMatch(c->!c.off && c.body.distanceToSqr(p)<130*130)) continue;
            var home=p.getPersistentData().getCompound(HOME);
            var dim=ResourceLocation.tryParse(home.getString("dim"));
            var sea=dim==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));
            if(sea==null || !home.contains("x")) { sea=server.overworld(); var s=sea.getSharedSpawnPos(); free(p,sea,new Vec3(s.getX()+.5,s.getY()+1,s.getZ()+.5),Vec3.ZERO); }
            else free(p,sea,new Vec3(home.getDouble("x"),Waters.surface(sea,home.getDouble("x"),home.getDouble("z"))+1,home.getDouble("z")),Vec3.ZERO);
        }
    }
}
