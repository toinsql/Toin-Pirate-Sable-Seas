package com.toin.piratesableseas.crew;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.crew.CrewPose.Act;
import com.toin.piratesableseas.anchor.AnchorBlockEntity;
import com.toin.piratesableseas.navigation.*;
import com.toin.piratesableseas.registry.ModBlocks;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3d;

/** A post and the machine that belongs to it. All positions are plot positions of the ship. */
abstract class Station implements CrewStation {
    final CrewShip crew;
    final BlockPos pos;
    Sailor worker;
    Vec3 stand;

    Station(CrewShip crew,BlockPos pos) { this.crew=crew; this.pos=pos.immutable(); }

    @Override public ServerSubLevel ship() { return crew.ship; }
    @Override public BlockPos pos() { return pos; }
    @Override public Vec3 standing() { return stand; }
    @Override public Optional<Mob> worker() { return Optional.ofNullable(worker).map(s->s.mob); }
    @Override public boolean simulated() { return core()!=null; }
    @Override public boolean valid() { return crew.active() && present(); }

    abstract boolean present();
    /** One tick with the worker on the spot. */
    abstract void work(boolean watched);
    void idle() {}
    boolean manned() { return worker!=null && worker.ready() && worker.at(stand); }

    FixtureEntity core() {
        return crew.level.getBlockEntity(pos) instanceof FixtureEntity f && f.isCore()?f:null;
    }
    void take(Sailor sailor) {
        if(worker==sailor) return;
        if(worker!=null) worker.leave();
        sailor.leave();
        worker=sailor;
        sailor.post=this;
        crew.changed(this);
    }
    void abandon(Sailor sailor) {
        if(worker!=sailor) return;
        worker=null;
        sailor.show(Act.NONE,BlockPos.ZERO);
        sailor.rearm();
        crew.changed(this);
    }
    void tick(boolean watched) {
        if(worker!=null && worker.ready()) {
            worker.go(stand);
            if(worker.arrived()) work(watched);
            var machine=core();
            // Whoever is on the way back still holds the machine.
            if(machine!=null) machine.man();
        } else idle();
    }
    Vec3 world(Vec3 local) {
        var p=crew.ship.logicalPose().transformPosition(new Vector3d(local.x,local.y,local.z));
        return new Vec3(p.x,p.y,p.z);
    }
    void sound(SoundEvent sound,float volume,float pitch) {
        var at=world(pos.getCenter());
        crew.level.playSound(null,at.x,at.y,at.z,sound,SoundSource.BLOCKS,volume,pitch*(.94f+crew.level.random.nextFloat()*.12f));
    }
    /** Nearest footing to a wished point, so that guns on odd decks still find a place for the crew. */
    Vec3 footing(Vec3 wish) {
        var cell=crew.deck.settle(wish);
        return cell==null?wish:crew.deck.point(cell);
    }

    // ================================================================ helm
    static final class Wheel extends Station implements CrewStation.Helm {
        private final Direction aft;
        private final List<BlockPos> parts;
        private double wanted;
        private float angle;

        private Wheel(CrewShip crew,BlockPos pos,Direction aft,List<BlockPos> parts) {
            super(crew,pos);
            this.aft=aft;
            this.parts=parts;
            stand=Vec3.atBottomCenterOf(pos).add(aft.getStepX()*1.12,0,aft.getStepZ()*1.12);
        }
        @Override public Kind kind() { return Kind.HELM; }

        /** Follows the transmission down from the wheel: shafts, the bearing and every rudder blade under it. */
        static Wheel find(CrewShip crew,BlockPos pos) {
            var level=crew.level;
            if(level.getBlockEntity(pos) instanceof FixtureEntity f)
                return f.isCore() && f.kind()==FixtureEntity.Kind.HELM
                        ?new Wheel(crew,pos,f.facing,f.cells.stream().map(pos::offset).toList()):null;
            var state=level.getBlockState(pos);
            if(!wheel(state)) return null;
            var parts=new ArrayList<BlockPos>(List.of(pos.immutable()));
            var below=pos.below();
            while(parts.size()<48 && shaft(level.getBlockState(below))) { parts.add(below); below=below.below(); }
            if(level.getBlockEntity(below) instanceof MechanicalBearingBlockEntity bearing) {
                parts.add(below);
                // A rudder left over by the last pilot goes home before it is taken apart.
                if(bearing.isRunning()) bearing.disassemble();
                var open=new ArrayDeque<BlockPos>(List.of(below.below()));
                while(!open.isEmpty() && parts.size()<96) {
                    var next=open.poll();
                    if(parts.contains(next) || !CrewRig.rudder(level.getBlockState(next))) continue;
                    parts.add(next);
                    for(var side:Direction.values()) open.add(next.relative(side));
                }
            }
            return new Wheel(crew,pos,state.getValue(HorizontalDirectionalBlock.FACING),parts);
        }
        static boolean wheel(BlockState state) {
            return state.is(Rig.WHEEL.get()) || BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("simulated:steering_wheel");
        }
        private static boolean shaft(BlockState state) {
            var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
            return id.getNamespace().equals("create") && (id.getPath().equals("shaft") || id.getPath().endsWith("_encased_shaft"))
                    && state.getValue(BlockStateProperties.AXIS)==Direction.Axis.Y;
        }
        @Override boolean present() { return core()!=null || wheel(crew.level.getBlockState(pos)); }
        @Override public void rudder(double degrees) { wanted=Math.clamp(degrees,-45,45); }
        @Override public double rudder() { return angle; }

        @Override void work(boolean watched) {
            var machine=core();
            if(machine==null) machine=FixtureEntity.capture(crew.level,FixtureEntity.Kind.HELM,pos,parts,aft);
            if(machine==null) return;
            worker.face(pos.getCenter());
            worker.show(Act.HELM,pos);
            float before=angle;
            angle=Mth.approach(angle,(float)wanted,1.4f);
            if(before<0 && angle>=0 || before>0 && angle<=0) sound(SoundEvents.TRIPWIRE_CLICK_ON,.5f,.7f);
            if(watched) machine.show(angle,0,0,0,0);
        }
        @Override void idle() {
            var machine=crew.selfSteering()?core():null;
            if(machine==null) { angle=Mth.approach(angle,0,.4f); return; }
            // The binnacle holds the course, and the spokes turn with nobody near.
            machine.man();
            angle=Mth.approach(angle,(float)wanted,.8f);
            machine.show(angle,0,0,0,0);
        }
    }

    // ================================================================ gun
    static final class Gun extends Station implements CrewStation.Cannon {
        final CannonBridge.Gun gun;
        private final Vec3 behind,beside;
        Sailor mate;
        private float yaw,pitch,wantYaw,wantPitch;
        int phase=CannonDrill.EMPTY,ticks,length;
        private boolean aimed;
        /** This crew's own mistake with this round, drawn when it is loaded. */
        private double slipYaw,slipPitch;
        private long lastAim;

        private Gun(CrewShip crew,CannonBridge.Gun gun) {
            super(crew,gun.mount());
            this.gun=gun;
            var out=Vec3.atLowerCornerOf(gun.muzzle().getNormal());
            var side=Vec3.atLowerCornerOf(gun.muzzle().getClockWise().getNormal());
            var breech=Vec3.atBottomCenterOf(gun.bore().getFirst()).subtract(0,1,0);
            var mouth=Vec3.atBottomCenterOf(gun.bore().getLast()).subtract(0,1,0);
            behind=footing(breech.subtract(out));
            var one=footing(mouth.subtract(out).add(side));
            var two=footing(mouth.subtract(out).subtract(side));
            beside=one.distanceToSqr(mouth)<=two.distanceToSqr(mouth)?one:two;
            stand=behind;
        }
        static Gun find(CrewShip crew,BlockPos pos) {
            var level=crew.level;
            if(level.getBlockEntity(pos) instanceof FixtureEntity f) {
                if(!f.isCore() || f.kind()!=FixtureEntity.Kind.CANNON) return null;
                var bore=f.cells.stream().filter(o->!o.equals(BlockPos.ZERO)).map(pos::offset).toList();
                var station=new Gun(crew,new CannonBridge.Gun(pos.immutable(),bore,f.facing));
                station.phase=f.phase; station.ticks=f.phaseTicks; station.length=f.phaseLength;
                return station;
            }
            var gun=CannonBridge.read(level,pos);
            if(gun==null) return null;
            var station=new Gun(crew,gun);
            station.phase=CannonBridge.loaded(level,gun)==2?CannonDrill.READY:CannonDrill.EMPTY;
            return station;
        }
        @Override public Kind kind() { return Kind.CANNON; }
        @Override boolean present() {
            if(core()!=null) return true;
            return CannonBridge.read(crew.level,pos)!=null;
        }
        @Override public boolean loaded() { return phase==CannonDrill.READY; }
        /** World direction of the bore with the gun square to the ship. */
        Vec3 beam() {
            var d=crew.ship.logicalPose().transformNormal(new Vector3d(gun.muzzle().getStepX(),0,gun.muzzle().getStepZ()));
            return new Vec3(d.x,d.y,d.z);
        }
        private Vec3 pivot() { return pos.above().getCenter(); }
        private double reach() { return gun.bore().getLast().distManhattan(pos.above())+.6; }

        @Override public boolean aim(Vec3 target,Vec3 velocity) {
            var rules=crew.gunnery();
            var origin=world(pivot());
            var pose=crew.ship.logicalPose();
            var shell=CannonBridge.shell(crew.level,crew.round());
            var way=crew.velocityAt(origin);
            Ballistics.Aim solution=null;
            Vec3 out=beam();
            for(int i=0;i<2;i++) {
                var from=origin.add(out.scale(reach()));
                solution=Ballistics.solve(target.x-from.x,target.y-from.y,target.z-from.z,velocity.x,velocity.y,velocity.z,
                        way.x,way.y,way.z,rules.charge(),shell,Math.toRadians(-45),Math.toRadians(70));
                if(solution==null) return aimed=false;
                double c=Math.cos(solution.pitch());
                out=new Vec3(-Math.sin(solution.yaw())*c,Math.sin(solution.pitch()),Math.cos(solution.yaw())*c);
            }
            var inside=pose.transformNormalInverse(new Vector3d(out.x,out.y,out.z));
            double turn=Seamanship.wrap(Seamanship.heading(inside.x,inside.z)-gun.muzzle().toYRot())+slipYaw;
            double rise=Math.toDegrees(Math.asin(Math.clamp(inside.y,-1,1)))+slipPitch;
            aimed=Math.abs(turn)<=rules.traverse() && rise>=-rules.depress() && rise<=rules.elevate();
            wantYaw=(float)Math.clamp(turn,-rules.traverse(),rules.traverse());
            wantPitch=(float)Math.clamp(rise,-rules.depress(),rules.elevate());
            lastAim=crew.level.getGameTime();
            return aimed;
        }
        @Override public boolean laid() {
            return aimed && crew.level.getGameTime()-lastAim<8 && Math.abs(yaw-wantYaw)<.7f && Math.abs(pitch-wantPitch)<.6f;
        }
        Vec3 bore() {
            double y=Math.toRadians(gun.muzzle().toYRot()+yaw),p=Math.toRadians(pitch),c=Math.cos(p);
            var d=crew.ship.logicalPose().transformNormal(new Vector3d(-Math.sin(y)*c,Math.sin(p),Math.cos(y)*c));
            return new Vec3(d.x,d.y,d.z);
        }
        @Override public boolean fire() {
            if(!loaded() || !manned() || core()==null) return false;
            var event=new CrewedShipEvent.Fire(crew,this,crew.round());
            if(NeoForge.EVENT_BUS.post(event).isCanceled()) return false;
            var rules=crew.gunnery();
            var out=bore();
            var mouth=world(pivot()).add(out.scale(reach()));
            CannonBridge.fire(crew.level,event.round(),mouth,out,rules.charge(),rules.spread(),crew.velocityAt(mouth),worker.mob);
            worker.swing();
            crew.fired(this);
            next(CannonDrill.KICK);
            return true;
        }
        private void next(int phase) {
            this.phase=phase;
            ticks=0;
            length=phase==CannonDrill.READY || phase==CannonDrill.EMPTY?0:CannonDrill.length(phase,crew.reload(mate!=null && mate.ready()));
            switch(phase) {
                case CannonDrill.SWAB -> sound(SoundEvents.BUCKET_EMPTY,.35f,1.3f);
                case CannonDrill.POWDER -> sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(),.8f,.7f);
                case CannonDrill.ROUND -> sound(SoundEvents.ANVIL_PLACE,.18f,1.6f);
                case CannonDrill.RUN_OUT -> sound(SoundEvents.WOODEN_TRAPDOOR_OPEN,.8f,.55f);
                case CannonDrill.READY -> {
                    sound(SoundEvents.LEVER_CLICK,.6f,.6f);
                    double loose=(1-crew.skill())*3.4*crew.bracket();
                    slipYaw=crew.level.random.nextGaussian()*loose;
                    slipPitch=crew.level.random.nextGaussian()*loose*.55;
                }
                default -> {}
            }
        }
        @Override void work(boolean watched) {
            var machine=core();
            if(machine==null) {
                int found=CannonBridge.loaded(crew.level,gun);
                var cells=new ArrayList<BlockPos>(gun.bore());
                cells.addFirst(pos);
                machine=FixtureEntity.capture(crew.level,FixtureEntity.Kind.CANNON,pos,cells,gun.muzzle());
                if(machine==null) return;
                yaw=pitch=wantYaw=wantPitch=0;
                // Somebody may have loaded or emptied the real gun meanwhile.
                int charge=machine.stowed=found;
                phase=charge==2?CannonDrill.READY:charge==1?CannonDrill.ROUND:CannonDrill.EMPTY;
                ticks=0;
                length=phase==CannonDrill.ROUND?CannonDrill.length(phase,crew.reload(false)):0;
            }
            if(phase==CannonDrill.EMPTY && !crew.resting()) next(CannonDrill.SWAB);
            boolean serving=phase>=CannonDrill.SWAB && phase<=CannonDrill.RAM;
            // With a mate at the muzzle the gunner never leaves the breech.
            boolean helped=mate!=null && mate.ready();
            stand=serving && !helped?beside:behind;
            var hands=helped?mate:worker;
            if(helped) mate.go(serving || phase==CannonDrill.KICK?beside:footing(beside.lerp(behind,.5)));
            boolean on=hands.at(serving?beside:helped?hands.local:behind);
            if(serving) {
                if(on) {
                    ticks++;
                    var mouth=gun.bore().getLast();
                    hands.face(mouth.getCenter().subtract(Vec3.atLowerCornerOf(gun.muzzle().getNormal())));
                    boolean rod=phase==CannonDrill.SWAB || phase==CannonDrill.RAM;
                    hands.show(rod?Act.SWAB:Act.CARRY,pos);
                    if(phase==CannonDrill.POWDER) hands.carry(CannonBridge.powder());
                    else if(phase==CannonDrill.ROUND) hands.carry(CannonBridge.stack(crew.round()));
                    else hands.carry(ItemStack.EMPTY);
                    if(phase==CannonDrill.RAM && ticks%Math.max(1,length/3)==length/6) sound(SoundEvents.WOOD_HIT,.7f,.6f);
                }
                if(helped) { worker.face(pos.getCenter()); worker.show(Act.LAY,pos); }
            } else {
                hands.rearm();
                if(helped) mate.show(Act.NONE,BlockPos.ZERO);
                if(worker.at(behind)) {
                    worker.face(pos.getCenter());
                    worker.show(Act.LAY,pos);
                    ticks++;
                }
            }
            if(length>0 && ticks>=length) next(CannonDrill.after(phase));
            boolean lay=phase==CannonDrill.READY && crew.level.getGameTime()-lastAim<20;
            yaw=Mth.approach(yaw,lay?wantYaw:0,1.1f);
            pitch=Mth.approach(pitch,lay?wantPitch:0,.9f);
            CannonBridge.stow(machine,gun,CannonDrill.charge(phase),crew.round(),crew.gunnery().charge());
            if(watched) machine.show(yaw,pitch,phase,ticks,length);
            else { machine.phase=phase; machine.phaseTicks=ticks; machine.phaseLength=length; }
        }
        @Override void abandon(Sailor sailor) {
            if(mate==sailor) {
                mate=null;
                sailor.show(Act.NONE,BlockPos.ZERO);
                sailor.rearm();
                return;
            }
            super.abandon(sailor);
            aimed=false;
            stand=behind;
            if(mate!=null) mate.leave();
        }
        void help(Sailor sailor) {
            if(mate==sailor) return;
            sailor.leave();
            mate=sailor;
            sailor.post=this;
        }
    }

    // ================================================================ sail
    static class Winch extends Station implements CrewStation.Sail {
        private long hauling;
        private double share=-1,brace;
        private int mending;
        /** Order from the captain. It waits here until somebody stands at the winch. */
        void order(double share,double brace) { this.share=share; this.brace=brace; }
        /** How far the sail is from what was ordered. The sailors go where it is largest. */
        double pending() {
            double most=0;
            if(share>=0) for(var sail:sails())
                most=Math.max(most,Math.abs(CrewRig.opening(sail)-share)+CrewRig.slack(sail,brace)/60+CrewRig.damage(sail)*.4);
            return most;
        }
        Winch(CrewShip crew,BlockPos pos) {
            super(crew,pos);
            var center=Vec3.atBottomCenterOf(pos);
            var aft=Vec3.atLowerCornerOf(crew.bow.getOpposite().getNormal());
            stand=footing(center.add(aft));
        }
        /** What this post commands: the sail at the other end of the line. */
        List<net.minecraft.world.level.block.entity.BlockEntity> sails() {
            var sail=CrewRig.sail(crew.level.getBlockEntity(pos));
            return sail==null?List.of():List.of(sail);
        }
        @Override public Kind kind() { return Kind.SAIL; }
        @Override public boolean simulated() { return manned(); }
        @Override boolean present() { return !sails().isEmpty(); }
        @Override public void canvas(double share) {
            for(var sail:sails()) {
                if(Math.abs(CrewRig.opening(sail)-share)>.05) hauling=crew.level.getGameTime()+50;
                CrewRig.set(sail,share);
            }
        }
        @Override public double canvas() { return sails().stream().mapToDouble(CrewRig::opening).average().orElse(0); }
        @Override public void brace(double degrees) { for(var sail:sails()) CrewRig.brace(sail,degrees); }
        @Override public double condition() { return sails().stream().mapToDouble(CrewRig::condition).average().orElse(0); }
        double area() { return sails().stream().mapToDouble(CrewRig::area).sum(); }
        @Override void work(boolean watched) {
            worker.face(pos.getCenter());
            var sails=sails();
            if(share>=0) {
                if(sails.stream().anyMatch(s->Math.abs(CrewRig.opening(s)-share)>.12)) canvas(share);
                if(sails.stream().anyMatch(s->CrewRig.slack(s,brace)>7)) { brace(brace); hauling=Math.max(hauling,crew.level.getGameTime()+25); }
                var torn=sails.stream().filter(s->CrewRig.damage(s)>0).findFirst().orElse(null);
                if(torn!=null && !crew.underFire() && ++mending>160) { mending=0; CrewRig.mend(torn); }
            }
            boolean busy=crew.level.getGameTime()<hauling;
            worker.show(busy?Act.HAUL:Act.NONE,busy?pos:BlockPos.ZERO);
        }
    }
    /** The gratings at the head of the ship. One hand out there minds every jib that has no winch of its own. */
    static final class Heads extends Winch {
        private List<net.minecraft.world.level.block.entity.BlockEntity> found=List.of();
        private long looked=Long.MIN_VALUE;
        Heads(CrewShip crew,BlockPos pos) { super(crew,pos); stand=footing(Vec3.atBottomCenterOf(pos.above())); }
        @Override List<net.minecraft.world.level.block.entity.BlockEntity> sails() {
            long now=crew.level.getGameTime();
            if(looked!=Long.MIN_VALUE && now-looked<40 && now>=looked) { if(found.stream().noneMatch(net.minecraft.world.level.block.entity.BlockEntity::isRemoved)) return found; }
            looked=now;
            var led=new HashSet<>();
            for(var s:crew.stations) if(s instanceof Winch w && !(w instanceof Heads)) led.addAll(w.sails());
            return found=crew.machines().stream().filter(e->CrewRig.jib(e) && !led.contains(e)).toList();
        }
        @Override boolean present() { return CrewRig.part(crew.level.getBlockEntity(pos))==CrewRig.Part.BEAKHEAD && super.present(); }
    }

    // ================================================================ sweeps and pump
    /** A thwart between two sweeps, one over each rail. Rowers sit with their backs to the bow. */
    static final class Bench extends Station implements CrewStation.Sweep {
        final List<BlockPos> sweeps=new ArrayList<>();
        Bench(CrewShip crew,BlockPos pos) { super(crew,pos); add(pos); }
        void add(BlockPos sweep) {
            sweeps.add(sweep.immutable());
            double x=0,z=0;
            for(var p:sweeps) { x+=p.getX()+.5; z+=p.getZ()+.5; }
            var middle=new Vec3(x/sweeps.size(),pos.getY(),z/sweeps.size());
            // Alone at the rail, the hand sits a step inboard of the sweep.
            if(sweeps.size()==1 && CrewRig.part(crew.level.getBlockEntity(sweep))!=null)
                middle=middle.subtract(Vec3.atLowerCornerOf(CrewRig.outward(crew.level.getBlockEntity(sweep)).getNormal()).scale(1.2));
            stand=footing(middle);
        }
        /** Blocks from the plot's origin toward the bow. Sweeps abreast share a thwart. */
        static int row(CrewShip crew,BlockPos at) { return at.getX()*crew.bow.getStepX()+at.getZ()*crew.bow.getStepZ(); }
        @Override public Kind kind() { return Kind.SWEEP; }
        @Override public boolean simulated() { return manned(); }
        @Override boolean present() {
            sweeps.removeIf(p->CrewRig.part(crew.level.getBlockEntity(p))!=CrewRig.Part.SWEEP);
            return !sweeps.isEmpty();
        }
        @Override public void row(int ahead,int turn) { for(var p:sweeps) CrewRig.row(crew.level,p,crew.bow,Integer.signum(ahead),Integer.signum(turn)); }
        @Override void work(boolean watched) {
            worker.face(worker.local.subtract(Vec3.atLowerCornerOf(crew.bow.getNormal())));
            boolean pulls=crew.pilot.stroke!=0 || crew.pilot.pull!=0;
            worker.show(pulls?Act.ROW:Act.NONE,pulls?pos:BlockPos.ZERO);
            if(pulls) row(crew.pilot.stroke,crew.pilot.pull);
        }
    }
    static final class Pump extends Station implements CrewStation.Pump {
        /** Another hull that the hose hangs in, for a crew that helps out. */
        ServerSubLevel hose;
        Pump(CrewShip crew,BlockPos pos) {
            super(crew,pos);
            stand=footing(Vec3.atBottomCenterOf(pos).subtract(Vec3.atLowerCornerOf(CrewRig.outward(crew.level.getBlockEntity(pos)).getNormal())));
        }
        @Override public Kind kind() { return Kind.PUMP; }
        @Override public boolean simulated() { return false; }
        @Override boolean present() { return CrewRig.part(crew.level.getBlockEntity(pos))==CrewRig.Part.PUMP; }
        @Override public double pump() { return CrewRig.pump(crew.level,pos,hose!=null && !hose.isRemoved()?hose:crew.ship); }
        boolean wanted() { return hose!=null || crew.flooding()>(worker==null?.003:.0004); }
        @Override void work(boolean watched) {
            if(!wanted()) { worker.show(Act.NONE,BlockPos.ZERO); return; }
            worker.face(pos.getCenter());
            worker.show(Act.PUMP,pos);
            pump();
        }
    }

    // ================================================================ lookout and rail
    static final class Post extends Station {
        final CrewedShip.Role role;
        /** What a habit wants done here, if anything. */
        private Act act=Act.NONE;
        private ItemStack tool=ItemStack.EMPTY;
        private Vec3 toward;
        void duty(Act act,ItemStack tool,Vec3 toward) { this.act=act; this.tool=tool; this.toward=toward; }
        void rest() {
            if(act==Act.NONE) return;
            duty(Act.NONE,ItemStack.EMPTY,null);
            if(worker!=null) { worker.show(Act.NONE,BlockPos.ZERO); worker.rearm(); }
        }
        /** Up in the crow's nest, where one sees farther. */
        final boolean aloft;
        Post(CrewShip crew,BlockPos pos,CrewedShip.Role role) {
            super(crew,pos);
            this.role=role;
            aloft=CrewRig.nest(crew.level.getBlockState(pos));
            stand=footing(Vec3.atBottomCenterOf(pos));
        }
        @Override public Kind kind() { return Kind.POST; }
        @Override public boolean simulated() { return false; }
        @Override boolean present() { return crew.deck.settle(stand)!=null; }
        @Override void work(boolean watched) {
            var mark=crew.mark();
            if(act!=Act.NONE) {
                if(toward!=null) worker.face(toward);
                worker.show(act,BlockPos.ZERO);
                if(!tool.isEmpty()) worker.carry(tool);
                return;
            }
            if(role==CrewedShip.Role.LOOKOUT) {
                worker.look=mark;
                if(mark==null && crew.level.getGameTime()%90==0) worker.facing=crew.level.random.nextInt(360);
                else if(mark!=null) worker.facing=(float)Seamanship.wrap(crew.bearing(mark)-crew.turn());
                worker.show(mark!=null?Act.POINT:Act.SPY,BlockPos.ZERO);
                if(mark==null) worker.carry(new ItemStack(net.minecraft.world.item.Items.SPYGLASS)); else worker.rearm();
            }
        }
    }

    // ================================================================ anchor
    /** One handle of an anchor capstan. Whoever holds it lets the anchor go or walks it home, round and round. */
    static final class Capstan extends Station implements CrewStation.Capstan {
        private static final double REACH=1.3;
        final int slot;
        private long tried=-10_000;
        Capstan(CrewShip crew,BlockPos pos,int slot) {
            super(crew,pos);
            this.slot=slot;
            stand=footing(Vec3.atBottomCenterOf(pos).add(slot==0?1.2:-1.2,0,0));
        }
        private AnchorBlockEntity drum() { return crew.level.getBlockEntity(pos) instanceof AnchorBlockEntity a?a:null; }
        @Override public Kind kind() { return Kind.CAPSTAN; }
        @Override public boolean simulated() { return false; }
        @Override boolean present() { return drum()!=null; }
        @Override public boolean raised() { var d=drum(); return d==null || !d.hauling() && (!d.hasRope() || d.getAnchorState()==AnchorBlockEntity.State.RAISED); }
        /** Off the bottom: she can go while the last of the chain comes in. */
        boolean free() { var d=drum(); return raised() || d.hauling(); }
        @Override public boolean drop() { var d=drum(); return d!=null && d.drop(); }
        @Override public void weigh() { var d=drum(); if(d!=null) d.lean(crew.alarmed()?2.2:1.5); }
        boolean wanted() {
            var d=drum();
            if(d==null) return false;
            if(!raised()) return d.hauling() || !crew.pilot.riding();
            return slot==0 && crew.pilot.riding() && (d.hasRope() || crew.def!=null && crew.level.getGameTime()-tried>1200);
        }
        /** Room to walk all the way around. */
        private boolean circle() {
            for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) if((x!=0 || z!=0) && !crew.deck.stands(pos.offset(x,0,z))) return false;
            return true;
        }
        @Override void tick(boolean watched) {
            // On the handles the feet follow the drum, not a path over the deck.
            if(worker!=null && worker.ready() && !raised() && wanted() && worker.local.distanceToSqr(Vec3.atBottomCenterOf(pos))<2.4*2.4 && worker.arrived()) { work(watched); return; }
            super.tick(watched);
        }
        @Override void work(boolean watched) {
            var d=drum();
            if(d==null || !wanted()) return;
            if(raised()) {
                worker.face(pos.getCenter());
                if(!d.hasRope()) { tried=crew.level.getGameTime(); d.rig(crew.level,ModBlocks.ANCHOR_HEAD_SMALL.get(),ModBlocks.ANCHOR_HEAD.get()); }
                if(d.drop()) { worker.swing(); crew.shout("anchor"); }
                worker.leave();
                return;
            }
            if(d.getAnchorState()!=AnchorBlockEntity.State.RAISING) crew.shout("weigh");
            weigh();
            worker.show(Act.HAUL,pos);
            if(circle()) {
                var at=d.handle(slot,REACH);
                worker.local=worker.local.lerp(new Vec3(at.x,pos.getY()+crew.deck.foot(BlockPos.containing(at)),at.z),.35);
                var ahead=d.handle(slot,REACH).subtract(pos.getCenter());
                worker.facing=(float)Seamanship.heading(ahead.z,-ahead.x);
                stand=worker.local;
            } else worker.face(pos.getCenter());
        }
    }

    // ================================================================ odd jobs
    /** Work that ends: a leak, a lost plank, water in the hold, a fire, a lamp. */
    static final class Errand extends Station {
        enum Job { PLUG, PLANK, BAIL, REBUILD, DOUSE, RING, LIGHT, MEND, TIE, UNTIE;
            /** Ticks it takes. */
            int time() { return switch(this) { case BAIL -> 14; case DOUSE -> 16; case RING -> 12; case LIGHT -> 20; case TIE,UNTIE -> 30; case REBUILD -> 46; default -> 70; }; }
        }
        final Job job;
        private int done;
        boolean over;
        Errand(CrewShip crew,Job job,BlockPos pos,Vec3 stand) { super(crew,pos); this.job=job; this.stand=stand; }
        @Override public Kind kind() { return Kind.POST; }
        @Override public boolean simulated() { return false; }
        @Override boolean present() { return !over && crew.needed(this); }
        @Override void work(boolean watched) {
            worker.face(pos.getCenter());
            switch(job) {
                case BAIL,DOUSE -> { worker.show(Act.THROW,pos); worker.carry(new ItemStack(done%14<7?Items.WATER_BUCKET:Items.BUCKET)); }
                case RING,TIE,UNTIE -> worker.show(Act.HAUL,pos);
                case LIGHT -> { worker.show(Act.POINT,pos); worker.carry(new ItemStack(Items.FLINT_AND_STEEL)); }
                // Spars and sails go up on a line.
                default -> worker.show(pos.getY()-stand.y>4?Act.HAUL:Act.HAMMER,pos);
            }
            if(++done%14==1 || job==Job.RING && done%4==0) {
                worker.swing();
                if(job==Job.BAIL) sound(SoundEvents.BUCKET_FILL,.5f,.9f);
                else if(job==Job.PLUG || job==Job.PLANK || job==Job.REBUILD || job==Job.MEND) sound(SoundEvents.WOOD_HIT,.9f,.8f);
            }
            if(job==Job.BAIL?done%14==0:done>=job.time()) crew.finished(this);
        }
        @Override public String toString() { return job+(manned()?"+":worker==null?"?":"-")+" "+pos.subtract(crew.anchor).toShortString(); }
    }
}
