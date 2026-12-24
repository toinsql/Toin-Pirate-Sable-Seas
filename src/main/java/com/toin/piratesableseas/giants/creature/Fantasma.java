package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.ShipAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.ShipAnim;
import com.toin.piratesableseas.giants.body.*;
import com.toin.piratesableseas.giants.event.GhostCrew;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/**
 * The ghost ship. It keeps close, it goes through your hull as if it weren't there, and its crew comes over a few at a
 * time. Its three lamps hold it in this world. Its wheel only wants somebody to bring a light for the souls.
 */
public final class Fantasma extends Giant {
    public static final String MARK="sableseas_ghost";
    private final float[] lamp={36,30,30};
    private final List<Mob> crew=new ArrayList<>();
    private int haunt=160,cross=700,over=260,side=1;
    private boolean manned,robbed,done;
    /** Whoever it came for. */
    public UUID prey;
    private int broken;
    @Override protected float[] wear() { return new float[]{broken,manned?1:0,robbed?1:0}; }
    @Override protected void wear(float[] kept) { broken=(int)kept[0]; manned=kept[1]>0; robbed=kept[2]>0; }
    public Fantasma(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new ShipAnim());
        width=14; cruise=0; draft=9; turnMost=.95f; thrust=.012; climb=.4;
    }
    @Override protected boolean meets() { return false; }
    // It goes through a ship and through whoever stands on her, and leaves them where they were.
    @Override protected boolean firm(Entity e) { return act()!=PASS || !Ships.inside(e); }
    @Override public int ember() { return 11; }
    @Override public float shine() { return .3f; }
    @Override protected float pace() { return .02f; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected String title() { return "entity.sableseas.fantasma"; }
    private float fade=2;
    @Override public float ghost() { return fade; }
    @Override public void shimmer() {
        float to=act()==BANISH || act()==PEACE && m.t>120?2:act()==RISE?Math.max(1,2-m.t/70f):1;
        fade+=net.minecraft.util.Mth.clamp(to-fade,-.03f,act()==PEACE?.008f:.014f);
    }
    public boolean leaving() { return act()==BANISH || act()==PEACE; }

    private Vec3 deck() {
        double a=Math.toRadians(m.yaw);
        for(int i=0;i<12;i++) {
            double x=(dice.nextDouble()-.5)*8,z=-9+dice.nextDouble()*19,wx=getX()+x*Math.cos(a)-z*Math.sin(a),wz=getZ()+x*Math.sin(a)+z*Math.cos(a);
            double top=solid.top(wx-.3,wz-.3,wx+.3,wz+.3,getY()+4.5,getY()+8.5,null);
            if(top>Double.NEGATIVE_INFINITY) return new Vec3(wx,top+.05,wz);
        }
        return position().add(0,9,0);
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        int t=t();
        crew.removeIf(c->!c.isAlive() || c.isRemoved());
        if(act()==RISE) {
            wantSpeed=.12; climb=.55;
            wantY=sea()-16*Math.max(0,1-t/90.);
            if(t==2) { GiantSounds.play(level,position().add(0,12,0),GiantSounds.BELL,8,.6f); Fx.send(level,Fx.Kind.MIST,position().add(0,6,0),new Vec3(0,.4,0),26,0x9fd8cc,220); }
            if(t%9==0 && t<100) Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX()+dice.nextGaussian()*9,sea(),getZ()+dice.nextGaussian()*9),Vec3.ZERO,7,0xc8fff0,34);
            if(t==60 || t==100) GiantSounds.play(level,position().add(0,12,0),GiantSounds.BELL,8,.6f);
            if(t>115) act(HAUNT);
            return;
        }
        if(leaving()) {
            wantSpeed=act()==PEACE?.3:.04;
            wantY=act()==PEACE?sea():sea()-Math.max(0,t-30)*.12;
            climb=.3;
            if(t%8==0) Fx.send(level,Fx.Kind.MIST,any("hull|deck|sail"),new Vec3(0,.12,0),4,0x9fe8d8,60);
            if(t>(act()==PEACE?320:130)) { vanish(level); discard(); }
            return;
        }
        if(!manned && t>20) man(level);
        var foe=foe(level);
        if(foe==null) { roam(.2); wantY=sea(); if(tickCount>1200 && tickCount%200==0) leave(level); return; }
        setTarget(foe);
        // Not a thing of the day.
        if(level.isDay() && !level.isRaining() && !level.isThundering() && tickCount>400 && !puppet) { leave(level); return; }
        var ship=Ships.under(foe);
        var c=ship==null?foe.position():Ships.centre(ship);
        double gap=flat(c),half=ship==null?6:Ships.half(ship),fast=ship==null?0:Ships.speed(ship).horizontalDistance();
        wantY=sea();
        if(riders().contains(foe)) {
            // Boarded. It drifts on with its visitor, and leaves the welcome to the crew.
            if(act()!=HAUNT) act(HAUNT);
            wantSpeed=.07; cross=Math.max(cross,300);
            wantYaw=m.yaw+Rig.clamp(Rig.wrap(wantYaw-m.yaw),-4,4);
            for(var m:crew) if(m.getTarget()==null && m.distanceToSqr(foe)<30*30 && fair(foe)) m.setTarget(foe);
            return;
        }
        if(act()==PASS) {
            // Straight through. It is cold in there.
            if(t<30) wantYaw=(float)headingTo(c);
            wantSpeed=.5+fast;
            var box=getBoundingBox().deflate(2,4,2);
            if(t%6==0) for(var p:level.players()) if(p.isAlive() && !p.isSpectator() && box.contains(p.position()) && once(p)) chill(level,p);
            if(t%4==0) Fx.send(level,Fx.Kind.MIST,any("hull|deck"),ahead().scale(.1),3,0xa8f0e2,50);
            if(t>70 && gap>half+34 || t>300) { act(HAUNT); cross=900+dice.nextInt(700); side=-side; }
            return;
        }
        // Alongside, as close as a ship dares.
        double near=half+(over>0?17:12);
        circle(c,near+4,Math.clamp((gap-near)*.012,-.05,.7)+.10+fast*1.05,side,sea());
        if(gap<near+22) wantSpeed=Math.max(.06,fast+Math.clamp((gap-near)*.02,-.04,.2)+.06);
        if(--haunt<=0) { haunt=130+dice.nextInt(170); haunt(level,foe,ship); }
        if(--over<=0 && gap<near+26) { over=150+dice.nextInt(120); board(level,foe,ship); }
        if(--cross<=0 && gap<half+60) { act(PASS); GiantSounds.play(level,position(),GiantSounds.BELL,8,.5f); GiantSounds.play(level,position(),GiantSounds.DRONE,7,.6f); }
    }
    private ServerPlayer foe(ServerLevel level) {
        if(prey!=null && level.getServer().getPlayerList().getPlayer(prey) instanceof ServerPlayer p && p.level()==level && p.isAlive() && !p.isSpectator() && flat(p.position())<260) return p;
        ServerPlayer best=null;
        double d=220*220;
        for(var p:level.players()) if(p.isAlive() && !p.isSpectator() && p.distanceToSqr(this)<d) { d=p.distanceToSqr(this); best=p; }
        return best;
    }
    private void chill(ServerLevel level,ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,120,0,false,false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,80,1,false,false));
        p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze()+60,p.getTicksFrozen()+200));
        if(fair(p)) p.hurt(damageSources().freeze(),force(3));
        GiantSounds.play(level,p.position(),GiantSounds.WHISPER,1.6f,.9f);
        p.displayClientMessage(Component.translatable("message.sableseas.fantasma.through"),true);
    }
    /** The crew, as other mods want it. */
    private void man(ServerLevel level) {
        manned=true;
        if(level.getDifficulty()==Difficulty.PEACEFUL) return;
        for(var e:GhostCrew.draw(level,this,GiantsConfig.get(GiantsConfig.ghostMobs))) {
            var at=deck();
            var made=e.type().create(level);
            if(!(made instanceof Mob mob)) { if(made!=null) made.discard(); continue; }
            mob.moveTo(at.x,at.y,at.z,dice.nextFloat()*360,0);
            net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(mob,level,level.getCurrentDifficultyAt(mob.blockPosition()),MobSpawnType.EVENT,null);
            if(e.nbt()!=null) { var tag=mob.saveWithoutId(new CompoundTag()); var id=mob.getUUID(); tag.merge(e.nbt()); mob.load(tag); mob.setUUID(id); mob.moveTo(at.x,at.y,at.z,mob.getYRot(),0); }
            mob.addTag(MARK);
            mob.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,100,0,false,false));
            mob.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,MobEffectInstance.INFINITE_DURATION,0,false,false));
            if(level.addFreshEntity(mob)) crew.add(mob);
        }
    }
    /** A couple of them step across. */
    private void board(ServerLevel level,ServerPlayer foe,ServerSubLevel ship) {
        int n=1+dice.nextInt(2);
        for(var c:List.copyOf(crew)) {
            if(n==0) break;
            if(c.distanceToSqr(this)>40*40 || !c.isAlive()) continue;
            Vec3 to=null;
            for(int i=0;i<16 && to==null;i++) {
                if(ship!=null) {
                    var pos=Ships.crown(level,ship,dice);
                    if(pos==null || !level.getBlockState(pos).blocksMotion()) continue;
                    var w=Ships.out(ship,pos,1.05);
                    if(w.distanceTo(foe.position())<16) to=w;
                } else if(!foe.isInWater()) to=foe.position().add(dice.nextGaussian()*4,1,dice.nextGaussian()*4);
            }
            if(to==null) return;
            Fx.send(level,Fx.Kind.MIST,c.position().add(0,1,0),Vec3.ZERO,2.4,0xa8f0e2,40);
            Fx.send(level,Fx.Kind.BEAM,c.position().add(0,1,0),to.subtract(c.position()),.5,0x7fffe0,16);
            Fx.send(level,Fx.Kind.MIST,to.add(0,1,0),Vec3.ZERO,2.4,0xa8f0e2,40);
            GiantSounds.play(level,to,GiantSounds.WHISPER,2,1.3f);
            c.teleportTo(to.x,to.y,to.z);
            c.setTarget(foe);
            n--;
        }
    }
    /** Small things that nobody can prove afterwards. */
    private void haunt(ServerLevel level,ServerPlayer foe,ServerSubLevel ship) {
        double a=dice.nextDouble()*Math.PI*2;
        var close=foe.position().add(Math.cos(a)*3,1,Math.sin(a)*3);
        switch(dice.nextInt(ship==null?4:7)) {
            case 0 -> GiantSounds.play(level,close,GiantSounds.WHISPER,1.2f,.7f+dice.nextFloat()*.5f);
            case 1 -> { for(int i=0;i<3;i++) GiantSounds.play(level,position().add(0,12,0),GiantSounds.BELL,6,.55f); }
            case 2 -> level.playSound(null,close.x,close.y,close.z,SoundEvents.CHAIN_PLACE,SoundSource.HOSTILE,1.2f,.6f);
            case 3 -> volley(level,foe,ship);
            // Somebody walks across the deck. There is nobody there.
            case 4 -> { for(int i=0;i<5;i++) { var p=close.add(Math.cos(a)*i*1.1,-1,Math.sin(a)*i*1.1); level.playSound(null,p.x,p.y,p.z,SoundEvents.WOOD_STEP,SoundSource.HOSTILE,1.1f,.75f); } }
            case 5,6 -> doors(level,ship,foe);
            default -> {}
        }
    }
    private void volley(ServerLevel level,ServerPlayer foe,ServerSubLevel ship) {
        var c=ship==null?foe.position():Ships.centre(ship);
        for(int i=0;i<3;i++) {
            var from=any("gun");
            var to=c.add(dice.nextGaussian()*7,ship==null?0:3,dice.nextGaussian()*7);
            lob(from,to,5,34+i*7,3.4,5,0,0x7fffe0);
            Fx.send(level,Fx.Kind.BLAST,from,Vec3.ZERO,1.8,0x8fffe8,14);
        }
        GiantSounds.play(level,position(),GiantSounds.BOOM,5,.7f);
    }
    /** Doors, hatches and gates of your own ship open and shut by themselves. */
    private void doors(ServerLevel level,ServerSubLevel ship,ServerPlayer foe) {
        var box=ship.getPlot().getBoundingBox();
        if(box==null) return;
        int n=0;
        for(var pos:BlockPos.betweenClosed(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ())) {
            var s=level.getBlockState(pos);
            if(!s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) continue;
            boolean open=s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
            var p=pos.immutable();
            if(s.getBlock() instanceof DoorBlock d) { if(s.getValue(DoorBlock.HALF)==net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) d.setOpen(null,level,s,p,!open); else continue; }
            else if(s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock) level.setBlock(p,s.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN,!open),3);
            else continue;
            var w=Ships.out(ship,p,.5);
            level.playSound(null,w.x,w.y,w.z,open?SoundEvents.WOODEN_TRAPDOOR_CLOSE:SoundEvents.WOODEN_TRAPDOOR_OPEN,SoundSource.HOSTILE,1.6f,.6f);
            if(++n>=5) break;
        }
        if(n==0) GiantSounds.play(level,foe.position(),GiantSounds.CRACK,1.4f,.5f);
    }
    private void vanish(ServerLevel level) {
        for(var c:crew) { Fx.send(level,Fx.Kind.MIST,c.position().add(0,1,0),Vec3.ZERO,2.4,0xa8f0e2,40); c.discard(); }
        crew.clear();
    }
    public void leave(ServerLevel level) {
        if(leaving()) return;
        act(BANISH);
        GiantSounds.play(level,position().add(0,12,0),GiantSounds.BELL,8,.5f);
    }
    @Override public void onRemovedFromLevel() {
        // It isn't saved, so neither may its crew be.
        if(level() instanceof ServerLevel level) for(var c:crew) if(!c.isRemoved()) c.discard();
        // Back from beyond the edge of the loaded sea, it takes on hands again.
        crew.clear();
        manned=false;
        super.onRemovedFromLevel();
    }
    @Override public void remove(RemovalReason why) {
        if(level() instanceof ServerLevel level && why!=RemovalReason.UNLOADED_TO_CHUNK) vanish(level);
        super.remove(why);
    }

    // ------------------------------------------------------------ how to be rid of it
    @Override protected boolean struck(int hunk,Vec3 at,DamageSource by,float amount) {
        var level=(ServerLevel)level();
        var h=body.hunks[hunk];
        if(leaving() || act()==RISE) return false;
        if(h.part.startsWith("lamp")) {
            int i=h.part.charAt(4)-'0';
            if(lamp[i]<=0) return false;
            lamp[i]-=amount;
            GiantSounds.play(level,at,GiantSounds.CHIME,2,.7f);
            Fx.send(level,Fx.Kind.SPARKS,at,Vec3.ZERO,1.4,0x7fffe0,16,by.getEntity() instanceof ServerPlayer p?p.getId():0);
            if(lamp[i]>0) return true;
            lose(h.cut);
            broken++;
            GiantSounds.play(level,at,GiantSounds.SCREECH,7,1.4f);
            Fx.send(level,Fx.Kind.SHOCK,at,Vec3.ZERO,16,0x7fffe0,20);
            Fx.send(level,Fx.Kind.BLAST,at,Vec3.ZERO,3,0x7fffe0,24);
            for(var p:level.players()) if(p.distanceToSqr(this)<100*100) p.displayClientMessage(Component.translatable(broken<3?"message.sableseas.fantasma.lamp":"message.sableseas.fantasma.gone",3-broken),true);
            if(broken<3) { over=Math.min(over,20); haunt=10; }
            else { loot(level,"prize",at,by.getEntity()); reward(level); leave(level); }
            return true;
        }
        if(h.part.startsWith("chest") && !robbed) {
            robbed=true;
            lose(h.cut);
            GiantSounds.play(level,at,GiantSounds.CRACK,2,.8f);
            loot(level,"chest",at,by.getEntity());
            // It wasn't unguarded.
            over=0; cross=Math.min(cross,80);
            for(var c:crew) if(by.getEntity() instanceof LivingEntity l) c.setTarget(l);
            GiantSounds.play(level,position().add(0,12,0),GiantSounds.SCREECH,7,.8f);
            return true;
        }
        Fx.send(level,Fx.Kind.MIST,at,Vec3.ZERO,.9,0xa8f0e2,24);
        GiantSounds.play(level,at,GiantSounds.WHISPER,.8f,1.6f);
        return false;
    }
    private void reward(ServerLevel level) {
        if(done) return;
        done=true;
        for(var p:level.players()) if(p.distanceToSqr(this)<120*120) { p.giveExperiencePoints(120); Feats.give(p,"fantasma"); }
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk hunk,Vec3 at) {
        var item=player.getItemInHand(hand);
        if(!hunk.part.startsWith("wheel") && !hunk.part.startsWith("post") || leaving()) return InteractionResult.PASS;
        if(!item.is(Items.SOUL_LANTERN) && !item.is(Items.SOUL_TORCH) && !item.is(Items.SOUL_CAMPFIRE)) return InteractionResult.PASS;
        if(level().isClientSide) return InteractionResult.SUCCESS;
        item.consume(1,player);
        var level=(ServerLevel)level();
        act(PEACE);
        vanish(level);
        GiantSounds.play(level,position().add(0,12,0),GiantSounds.CHIME,6,.6f);
        GiantSounds.play(level,position().add(0,12,0),GiantSounds.SONG,6,.9f);
        Fx.send(level,Fx.Kind.GLOW,at,Vec3.ZERO,9,0x9fffe8,60);
        loot(level,"secret",at,player);
        reward(level);
        for(var p:level.players()) if(p.distanceToSqr(this)<100*100) p.displayClientMessage(Component.translatable("message.sableseas.fantasma.peace"),false);
        return InteractionResult.SUCCESS;
    }
    @Override protected double born() { return 16; }
}
