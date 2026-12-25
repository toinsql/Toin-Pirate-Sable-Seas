package com.toin.piratesableseas.navigation;

import java.util.Comparator;
import net.minecraft.core.Direction;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.*;

/** Keeps a boat hanging outside the rail, puts it in the water and takes it back aboard. */
final class Davits {
    /** Highest rail from which the falls still reach the sea. */
    private static final int REACH=18;
    private Davits() {}

    static Boat boat(Level level,ItemStack stack) {
        for(var type:Boat.Type.values()) for(int chest=0;chest<2;chest++) {
            Boat boat=chest==0?new Boat(EntityType.BOAT,level):new ChestBoat(EntityType.CHEST_BOAT,level);
            boat.setVariant(type);
            if(stack.is(boat.getDropItem())) return boat;
        }
        return null;
    }
    static void interact(ServerLevel level,RigEntity r,ServerPlayer p,ItemStack s) {
        if(r.stowed.isEmpty()) {
            if(!s.isEmpty() && boat(level,s)!=null) {
                r.stowed=s.copyWithCount(1);
                s.consume(1,p);
                RigSounds.tie(r);
                RigEntity.tell(p,"Bote no turco • clique para descer com ele até a água");
                r.sync();
            } else hoist(level,r,p);
            return;
        }
        lower(level,r,p);
    }
    /** The boat goes into the water on the outer side with the player in it. */
    static boolean lower(ServerLevel level,RigEntity r,Player p) {
        var boat=launch(level,r,why->RigEntity.tell(p,why));
        if(boat==null) return false;
        if(!p.isPassenger()) p.startRiding(boat);
        return true;
    }
    /** The empty boat, afloat beside the ship, or null after saying why not. */
    static Boat launch(ServerLevel level,RigEntity r,java.util.function.Consumer<String> why) {
        var out=r.supportFacing();
        var over=localToWorld(level,r.getBlockPos().getCenter().add(out.getStepX()*2.1,0,out.getStepZ()*2.1));
        if(over==null) { why.accept("Monte o navio para usar o turco"); return null; }
        double sea=floodWaterSurface(level,over.x,over.y,over.z,level.getGameTime());
        if(!Double.isFinite(sea) || over.y-sea>REACH || over.y<sea-1) { why.accept("Sem água embaixo do turco"); return null; }
        var boat=boat(level,r.stowed);
        if(boat==null) return null;
        var q=getOrientationFor(level,r.getBlockPos());
        var along=out.getClockWise();
        var way=new org.joml.Vector3d(along.getStepX(),0,along.getStepZ());
        if(q!=null) q.transform(way);
        boat.setPos(over.x,sea+.1,over.z);
        boat.setYRot((float)Math.toDegrees(Math.atan2(-way.x,way.z)));
        if(!level.noCollision(boat)) { why.accept("Libere espaço na água, embaixo do turco"); return null; }
        level.addFreshEntity(boat);
        r.stowed=ItemStack.EMPTY;
        r.sync();
        RigSounds.play(r,com.toin.piratesableseas.registry.ModSounds.HAUL.get(),.7f,1.1f);
        level.playSound(null,over.x,sea,over.z,SoundEvents.GENERIC_SPLASH,net.minecraft.sounds.SoundSource.BLOCKS,.6f,.9f);
        return boat;
    }
    /** Takes the nearest boat alongside. Whoever sits in it comes up to the deck. */
    static boolean hoist(ServerLevel level,RigEntity r,Player p) {
        var out=r.supportFacing();
        var at=localToWorld(level,r.getBlockPos().getCenter());
        if(at==null) { RigEntity.tell(p,"Monte o navio para usar o turco"); return false; }
        var near=level.getEntitiesOfClass(Boat.class,new AABB(at.x-6,at.y-REACH,at.z-6,at.x+6,at.y+2,at.z+6),
                b->b.isAlive() && (b.getPassengers().isEmpty() || b.getPassengers().stream().allMatch(e->e==p)) && !(b instanceof ChestBoat c && !c.isEmpty()));
        var boat=near.stream().min(Comparator.comparingDouble(b->b.distanceToSqr(at.x,b.getY(),at.z))).orElse(null);
        if(boat==null) { RigEntity.tell(p,"Turco vazio • ponha um bote aqui, ou encoste um bote vazio ao lado do navio"); return false; }
        var stack=new ItemStack(boat.getDropItem());
        boolean aboard=p.getVehicle()==boat;
        boat.discard();
        r.stowed=stack;
        r.sync();
        RigSounds.play(r,com.toin.piratesableseas.registry.ModSounds.HAUL.get(),.7f,.85f);
        if(aboard) {
            var deck=deck(level,r,out.getOpposite());
            p.stopRiding();
            p.teleportTo(deck.x,deck.y,deck.z);
        }
        RigEntity.tell(p,"Bote içado");
        return true;
    }
    private static Vec3 deck(ServerLevel level,RigEntity r,Direction in) {
        for(int back=1;back<=2;back++) for(int up=1;up>=-1;up--) {
            var q=r.getBlockPos().relative(in,back).above(up);
            if(level.getBlockState(q).getCollisionShape(level,q).isEmpty() && level.getBlockState(q.above()).getCollisionShape(level,q.above()).isEmpty()
                    && !level.getBlockState(q.below()).getCollisionShape(level,q.below()).isEmpty()) {
                var v=localToWorld(level,Vec3.atBottomCenterOf(q).add(0,.1,0));
                if(v!=null) return new Vec3(v.x,v.y,v.z);
            }
        }
        var v=localToWorld(level,r.getBlockPos().getCenter().add(0,.6,0));
        return new Vec3(v.x,v.y,v.z);
    }
}
