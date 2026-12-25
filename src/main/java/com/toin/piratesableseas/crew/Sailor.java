package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3d;

/**
 * One member of the crew. On duty the mob has no mind of its own: it is held at a point of the deck and walks
 * along a path found once, which costs a transform per tick. In a fight it gets its vanilla mind back.
 */
final class Sailor {
    static final String TAG="SableSeasCrew";
    private static final double WALK=.13,RUN=.21;
    final CrewShip crew;
    final UUID id;
    final Role role;
    Mob mob;
    Vec3 local;
    /** Degrees in the ship's own grid. */
    float facing;
    Station post;
    boolean pinned,hired;
    private List<Vec3> path=List.of();
    private int leg,checked=-1;
    private final List<BlockPos> ajar=new ArrayList<>();
    private BlockPos goal,answer;
    private Vec3 asked;
    private DeckMap charted;
    private long heard;
    private long repath;
    /** Own mind until this tick, or 0 on duty. */
    private long loose;
    private int adrift,missing,volley=40;
    private Act act=Act.NONE;
    private BlockPos work=BlockPos.ZERO;
    private ItemStack weapon=ItemStack.EMPTY;
    private boolean borrowed;
    /** Point in the world the head turns to. */
    Vec3 look;
    /** A habit gives this one orders, so the captain leaves them alone. */
    boolean lent;
    /** What was taken from somebody else and not put away yet. */
    final List<ItemStack> bag=new ArrayList<>();
    /** The deck of another ship while on a visit. Then {@link #local} counts in that ship's plot. */
    private ServerSubLevel abroad;
    private DeckMap ground;
    /** Last place on the own deck. */
    private Vec3 berth;
    private Leap leap;
    private int air;
    private record Leap(ServerSubLevel from,Vec3 start,ServerSubLevel to,DeckMap ground,Vec3 end,int length) {}

    Sailor(CrewShip crew,Mob mob,Role role,Vec3 local) {
        this.crew=crew;
        this.mob=mob;
        this.role=role;
        this.local=local;
        id=mob.getUUID();
        weapon=mob.getMainHandItem().copy();
    }
    boolean free() { return loose>0; }
    boolean ready() { return mob!=null && mob.isAlive() && !free() && !visiting(); }
    boolean visiting() { return abroad!=null || leap!=null || dive!=null; }
    boolean flying() { return leap!=null || dive!=null; }
    /** Down on the bank, holding their breath. */
    boolean under() { return dive!=null; }
    ServerSubLevel floor() { return abroad!=null?abroad:crew.ship; }
    DeckMap deck() { return abroad!=null?ground:crew.deck; }
    Vec3 world() { return world(floor(),local); }
    static Vec3 world(ServerSubLevel ship,Vec3 at) {
        var p=ship.logicalPose().transformPosition(new Vector3d(at.x,at.y,at.z));
        return new Vec3(p.x,p.y,p.z);
    }
    /** Degrees between the grid of the deck underfoot and the world. */
    private double turn() {
        if(abroad==null) return crew.turn();
        var f=abroad.logicalPose().transformNormal(new Vector3d(0,0,1));
        return Seamanship.heading(f.x,f.z);
    }
    boolean arrived() { return path.isEmpty(); }
    boolean at(Vec3 point) { return arrived() && local.distanceToSqr(point)<.09; }

    /** Marks the mob as ours. The ship's own save brings it back, so the world must not save a second copy. */
    void muster() {
        var tag=new CompoundTag();
        tag.putUUID("Ship",crew.ship.getUniqueId());
        mob.getPersistentData().put(TAG,tag);
        mob.setPersistenceRequired();
        mob.setNoAi(true);
        mob.setTarget(null);
    }

    void go(Vec3 point) {
        var deck=deck();
        long now=crew.level.getGameTime();
        // The same order comes every tick, and the deck does not change that fast.
        if(asked!=point && !point.equals(asked) || deck!=charted || now-heard>=20 || now<heard) {
            asked=point;charted=deck;heard=now;
            answer=deck.settle(point);
        }
        var cell=answer;
        if(cell==null) return;
        if(cell.equals(goal) && (!path.isEmpty() || local.distanceToSqr(deck.point(cell))<.02 || now<repath)) return;
        var from=deck.settle(local);
        goal=cell;
        repath=now+40;
        leg=0;
        checked=-1;
        if(from==null) { local=deck.point(cell); path=List.of(); return; }
        path=deck.walk(from,cell);
        // A blown up ladder must not strand the gun crew forever.
        if(abroad==null && path.isEmpty() && !from.equals(cell) && crew.level.random.nextInt(4)==0) local=deck.point(cell);
    }
    /** Where to stand on the deck underfoot to work on that block. */
    BlockPos footing(BlockPos at) {
        var from=deck().settle(local);
        return from==null?null:deck().reach(at,deck().region(from));
    }
    /** A way to that cell of the deck underfoot. */
    boolean reaches(BlockPos cell) {
        var from=deck().settle(local);
        return from!=null && (from.equals(cell) || !deck().walk(from,cell).isEmpty());
    }

    // ------------------------------------------------------------ from deck to deck
    void leap(ServerSubLevel to,DeckMap map,Vec3 end) {
        if(leap!=null || mob==null) return;
        leave();
        if(abroad==null) berth=local;
        double far=world().distanceTo(world(to,end));
        path=List.of();
        goal=null;
        air=0;
        leap=new Leap(floor(),local,to,map,end,(int)Math.clamp(far*2.2,7,26));
        crew.level.playSound(null,mob.getX(),mob.getY(),mob.getZ(),net.minecraft.sounds.SoundEvents.GOAT_LONG_JUMP,net.minecraft.sounds.SoundSource.HOSTILE,.7f,.9f+crew.level.random.nextFloat()*.2f);
    }
    /** One breath: over the rail, down to the bottom, a while down there and up again. */
    private static final class Dive {
        static final int LEAP=15,SINK=46;
        final Vec3 out;
        final double floor;
        final int stay;
        final Runnable back;
        Vec3 spot;
        int time;
        Dive(Vec3 out,double floor,int stay,Runnable back) { this.out=out; this.floor=floor; this.stay=stay; this.back=back; }
    }
    private Dive dive;
    void dive(Vec3 out,double floor,int stay,Runnable back) {
        if(visiting() || mob==null) return;
        berth=local;
        path=List.of();
        goal=null;
        dive=new Dive(out,floor,stay,back);
    }
    private void plunge() {
        int t=++dive.time,down=Dive.LEAP+Dive.SINK,up=down+dive.stay,top=up+Dive.SINK;
        var rail=world(crew.ship,berth);
        var side=world(crew.ship,berth.add(dive.out));
        var water=new Vec3(side.x,crew.fleet.surface(side.x,side.y,side.z)-.9,side.z);
        var random=crew.level.random;
        if(dive.spot==null) dive.spot=new Vec3(side.x+random.nextGaussian()*2,Math.min(dive.floor,water.y-1.5),side.z+random.nextGaussian()*2);
        Vec3 at;
        if(t<=Dive.LEAP) at=arc(rail,water,t/(double)Dive.LEAP);
        else if(t<=down) at=water.lerp(dive.spot,ease((t-Dive.LEAP)/(double)Dive.SINK));
        else if(t<=up) at=dive.spot.add(Math.sin(t*.06)*1.1,Math.sin(t*.13)*.2,Math.cos(t*.05)*1.1);
        else if(t<=top) at=dive.spot.lerp(water,ease((t-up)/(double)Dive.SINK));
        else at=arc(water,rail,Math.min(1,(t-top)/(double)Dive.LEAP));
        boolean wet=t>Dive.LEAP && t<=top;
        var way=at.subtract(mob.position());
        mob.setPos(at.x,at.y,at.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        mob.setAirSupply(mob.getMaxAirSupply());
        ((EntityMovementExtension)mob).sable$setTrackingSubLevel(null);
        if(way.horizontalDistanceSqr()>1e-4) {
            float yaw=(float)Seamanship.heading(way.x,way.z);
            mob.setYRot(yaw); mob.setYBodyRot(yaw); mob.setYHeadRot(yaw);
        }
        show(wet?Act.SWIM:Act.NONE,BlockPos.ZERO);
        if(t==Dive.LEAP || t==top) {
            crew.level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH,at.x,water.y+1,at.z,40,.5,.1,.5,.25);
            crew.level.playSound(null,at.x,at.y,at.z,SoundEvents.PLAYER_SPLASH,SoundSource.NEUTRAL,.7f,.9f+random.nextFloat()*.2f);
        }
        if(wet && t%5==0) crew.level.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE,at.x,at.y+mob.getBbHeight(),at.z,4,.2,.2,.2,.03);
        if(t<top+Dive.LEAP) return;
        var back=dive.back;
        dive=null;
        local=berth;
        show(Act.NONE,BlockPos.ZERO);
        hold();
        back.run();
    }
    private static double ease(double t) { return t*t*(3-2*t); }
    private static Vec3 arc(Vec3 from,Vec3 to,double t) { return from.lerp(to,t).add(0,4*1.3*t*(1-t),0); }
    private void fly() {
        var from=leap.from.isRemoved()?mob.position():world(leap.from,leap.start);
        if(leap.to.isRemoved()) { leap=null; home(); return; }
        var to=world(leap.to,leap.end);
        double t=++air/(double)leap.length;
        var at=from.lerp(to,t).add(0,4*(.8+from.distanceTo(to)*.16)*t*(1-t),0);
        mob.setPos(at.x,at.y,at.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        mob.setOnGround(false);
        ((EntityMovementExtension)mob).sable$setTrackingSubLevel(null);
        float yaw=(float)Seamanship.heading(to.x-from.x,to.z-from.z);
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        if(t<1) return;
        abroad=leap.to==crew.ship?null:leap.to;
        ground=abroad==null?null:leap.ground;
        local=leap.end;
        leap=null;
        facing=(float)Seamanship.wrap(yaw-turn());
        crew.level.playSound(null,at.x,at.y,at.z,net.minecraft.sounds.SoundEvents.WOOD_FALL,net.minecraft.sounds.SoundSource.HOSTILE,.8f,.8f);
    }
    /** The other deck is gone. They swim back as best they can. */
    private void home() {
        abroad=null;
        ground=null;
        path=List.of();
        goal=null;
        if(berth!=null) local=berth;
    }
    /** Everything in the bag falls where they stand. */
    void spill() {
        if(mob!=null) for(var stack:bag) {
            var item=new net.minecraft.world.entity.item.ItemEntity(crew.level,mob.getX(),mob.getY()+.4,mob.getZ(),stack);
            item.setDefaultPickUpDelay();
            crew.level.addFreshEntity(item);
        }
        bag.clear();
        rearm();
    }
    void face(Vec3 point) { facing=(float)Seamanship.heading(point.x-local.x,point.z-local.z); }

    /** Returns false when this member is gone for good. */
    boolean tick(boolean watched) {
        if(mob==null || mob.isRemoved()) {
            var gone=mob;
            mob=crew.level.getEntity(id) instanceof Mob found?found:null;
            if(mob==null && gone!=null && gone.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                var back=recall(gone);
                mob=back!=null?back:gone;
                return true;
            }
            return mob!=null || ++missing<100;
        }
        missing=0;
        if(!mob.isAlive()) return false;
        if(abroad!=null && abroad.isRemoved()) home();
        if(leap!=null) { fly(); return true; }
        if(dive!=null) { plunge(); return true; }
        if(free()) return liberty();
        step();
        if(!watched && (crew.level.getGameTime()+mob.getId())%10!=0) return true;
        hold();
        return true;
    }
    /** The chunk under this one's feet went to sleep before the ship did. */
    private Mob recall(Mob gone) {
        var tag=new CompoundTag();
        gone.saveAsPassenger(tag);
        var at=world();
        if(!crew.level.isLoaded(BlockPos.containing(at.x,at.y,at.z))) return null;
        var entity=EntityType.loadEntityRecursive(tag,crew.level,e->{ e.moveTo(at.x,at.y,at.z); return e; });
        return entity instanceof Mob back && crew.level.addFreshEntity(back)?back:null;
    }
    private void step() {
        if(path.isEmpty()) return;
        double left=crew.alarmed() || lent?RUN:WALK;
        while(left>1e-4 && leg<path.size()) {
            var next=path.get(leg);
            if(leg!=checked) { checked=leg; door(next); }
            var way=next.subtract(local);
            double far=way.length();
            if(way.horizontalDistanceSqr()>1e-4) facing=Mth.approachDegrees(facing,(float)Seamanship.heading(way.x,way.z),18);
            if(far<=left) { local=next; left-=far; leg++; }
            else { local=local.add(way.scale(left/far)); left=0; }
        }
        if(leg>=path.size()) { path=List.of(); leg=0; checked=-1; }
        if(!ajar.isEmpty() && ajar.getFirst().getCenter().distanceToSqr(local)>5) swing(ajar.removeFirst(),false);
    }
    /** Doors, gates and hatches open for whoever comes and close behind them. */
    private void door(Vec3 at) {
        var pos=BlockPos.containing(at.x,at.y+.05,at.z);
        if(swing(pos,true)) ajar.add(pos);
    }
    private boolean swing(BlockPos pos,boolean open) {
        var state=crew.level.getBlockState(pos);
        var block=state.getBlock();
        if(block instanceof DoorBlock door) {
            if(door.isOpen(state)==open || !door.type().canOpenByHand()) return false;
            door.setOpen(mob,crew.level,state,pos,open);
            return true;
        }
        if(!(block instanceof TrapDoorBlock || block instanceof FenceGateBlock) || state.getValue(BlockStateProperties.OPEN)==open || state.is(Blocks.IRON_TRAPDOOR)) return false;
        crew.level.setBlock(pos,state.setValue(BlockStateProperties.OPEN,open),10);
        crew.level.playSound(null,mob.getX(),mob.getY(),mob.getZ(),block instanceof FenceGateBlock?open?SoundEvents.FENCE_GATE_OPEN:SoundEvents.FENCE_GATE_CLOSE
                :open?SoundEvents.WOODEN_TRAPDOOR_OPEN:SoundEvents.WOODEN_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.7f,1);
        return true;
    }
    /** Pins the mob to its point of the deck. */
    private void hold() {
        var at=world();
        // Dancing feet leave the deck for a moment.
        mob.setPos(at.x,at.y+(act==Act.CHEER?.22*Math.abs(Math.sin((crew.level.getGameTime()+mob.getId())*.32)):0),at.z);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.resetFallDistance();
        mob.setOnGround(true);
        ((EntityMovementExtension)mob).sable$setTrackingSubLevel(floor());
        float yaw=(float)Seamanship.wrap(facing+turn());
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        float head=yaw,tilt=0;
        if(look!=null) {
            var eye=mob.getEyePosition();
            head=yaw+(float)Math.clamp(Seamanship.wrap(Seamanship.heading(look.x-eye.x,look.z-eye.z)-yaw),-75,75);
            tilt=(float)Math.clamp(-Math.toDegrees(Math.atan2(look.y-eye.y,Math.hypot(look.x-eye.x,look.z-eye.z))),-40,40);
        }
        mob.setYHeadRot(head);
        mob.setXRot(tilt);
    }

    // ------------------------------------------------------------ fighting for the deck
    void unleash(LivingEntity enemy,int ticks) {
        if(mob==null) return;
        if(!free()) {
            leave();
            show(Act.NONE,BlockPos.ZERO);
            rearm();
            path=List.of();
            goal=null;
            mob.setNoAi(false);
            adrift=0;
        }
        loose=crew.level.getGameTime()+ticks;
        if(enemy!=null && mob.getTarget()!=enemy && mob.canAttack(enemy)) mob.setTarget(enemy);
    }
    private boolean liberty() {
        boolean aboard=Sable.HELPER.getTrackingOrVehicleSubLevel(mob)==floor();
        adrift=aboard?0:adrift+1;
        if(adrift>240) { discharge(); return false; }
        if(crew.level.getGameTime()<loose || !aboard) return true;
        var at=floor().logicalPose().transformPositionInverse(new Vector3d(mob.getX(),mob.getY(),mob.getZ()));
        var cell=deck().settle(new Vec3(at.x,at.y,at.z));
        if(cell==null) return true;
        local=new Vec3(at.x,at.y,at.z);
        facing=(float)(mob.getYRot()-turn());
        loose=0;
        mob.setNoAi(true);
        mob.setTarget(null);
        return true;
    }
    /** No longer ours: the world owns the mob again. */
    void discharge() {
        leave();
        if(mob==null) return;
        show(Act.NONE,BlockPos.ZERO);
        rearm();
        spill();
        leap=null;
        dive=null;
        mob.setNoAi(false);
        mob.getPersistentData().remove(TAG);
    }
    void leave() {
        if(post!=null) post.abandon(this);
        post=null;
    }

    // ------------------------------------------------------------ hands
    void show(Act next,BlockPos at) {
        if(act==next && work.equals(at)) return;
        act=next;
        work=at;
        if(mob!=null) PacketDistributor.sendToPlayersTrackingEntity(mob,packet());
    }
    CrewPose packet() { return new CrewPose(mob.getId(),act.ordinal(),work); }
    boolean busy() { return act!=Act.NONE; }
    void carry(ItemStack stack) {
        if(mob==null || borrowed && ItemStack.isSameItem(mob.getMainHandItem(),stack)) return;
        borrowed=true;
        mob.setItemSlot(EquipmentSlot.MAINHAND,stack);
        mob.setDropChance(EquipmentSlot.MAINHAND,0);
    }
    void rearm() {
        if(!borrowed || mob==null) return;
        borrowed=false;
        mob.setItemSlot(EquipmentSlot.MAINHAND,weapon.copy());
        mob.setDropChance(EquipmentSlot.MAINHAND,.085f);
    }
    void swing() { if(mob!=null) mob.swing(InteractionHand.MAIN_HAND,true); }

    /** Small arms from the rail. Works for whoever carries a bow or a crossbow. */
    void snipe(LivingEntity enemy,double skill) {
        if(--volley>0 || mob==null || !(mob.getMainHandItem().getItem() instanceof ProjectileWeaponItem weapon)) return;
        var eye=mob.getEyePosition();
        var mark=enemy.position().add(0,enemy.getBbHeight()*.6,0);
        double far=eye.distanceTo(mark);
        if(far>42 || far<2) return;
        volley=20;
        var seen=crew.level.clip(new net.minecraft.world.level.ClipContext(eye,mark,net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,mob));
        if(seen.getType()!=HitResult.Type.MISS && seen.getLocation().distanceToSqr(mark)>4) return;
        volley=45+crew.level.random.nextInt(35);
        double flight=far/2.2;
        var lead=mark.add(crew.motion(enemy).scale(flight)).subtract(eye);
        var arrow=new Arrow(crew.level,mob,new ItemStack(Items.ARROW),mob.getMainHandItem());
        arrow.setPos(eye.add(lead.normalize().scale(.7)));
        arrow.shoot(lead.x,lead.y+.025*flight*flight,lead.z,2.2f,(float)(7-5*skill));
        arrow.setDeltaMovement(arrow.getDeltaMovement().add(crew.velocity()));
        arrow.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        crew.level.addFreshEntity(arrow);
        look=mark;
        swing();
        crew.level.playSound(null,eye.x,eye.y,eye.z,weapon instanceof CrossbowItem?net.minecraft.sounds.SoundEvents.CROSSBOW_SHOOT:
                net.minecraft.sounds.SoundEvents.ARROW_SHOOT,net.minecraft.sounds.SoundSource.HOSTILE,1,.9f+crew.level.random.nextFloat()*.2f);
    }

    // ------------------------------------------------------------ travelling with the ship
    CompoundTag save() {
        var tag=new CompoundTag();
        if(mob!=null && mob.isAlive()) {
            var body=new CompoundTag();
            boolean held=borrowed;
            var hand=mob.getMainHandItem();
            if(held) mob.setItemSlot(EquipmentSlot.MAINHAND,weapon.copy());
            mob.saveAsPassenger(body);
            if(held) mob.setItemSlot(EquipmentSlot.MAINHAND,hand);
            tag.put("Mob",body);
        }
        tag.putString("Role",role.name());
        var at=visiting() && berth!=null?berth:local;
        tag.putDouble("X",at.x-crew.anchor.getX());
        tag.putDouble("Y",at.y-crew.anchor.getY());
        tag.putDouble("Z",at.z-crew.anchor.getZ());
        if(!bag.isEmpty()) {
            var loot=new net.minecraft.nbt.ListTag();
            for(var stack:bag) if(!stack.isEmpty()) loot.add(stack.save(crew.level.registryAccess()));
            tag.put("Bag",loot);
        }
        tag.putFloat("Facing",facing);
        tag.putBoolean("Hired",hired);
        return tag;
    }
}
