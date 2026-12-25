package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.SerpentAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.SerpentAnim;
import com.toin.piratesableseas.giants.body.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Boiúna. By night it comes as the lanterns of a quiet ship. Whoever looks into them walks towards them; whoever shoots
 * them out fights a blind snake. Milk in the mouth breaks the spell, as the river people say.
 */
public final class Boiuna extends Giant {
    private final float[] eyes=new float[2];
    @Override protected float[] wear() { return eyes.clone(); }
    @Override protected void wear(float[] kept) { System.arraycopy(kept,0,eyes,0,kept.length); }
    private int side=1,round;
    private double turnAt;
    public Boiuna(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new SerpentAnim());
        width=7; cruise=3; draft=12; turnMost=2.4f; thrust=.035; climb=.35;
        flag(SHIP,true);
    }
    @Override protected double weight() { return 14000; }
    @Override protected double ram() { return act()==COIL?.35:1; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.YELLOW; }
    @Override protected float pace() { return .05f+m.speed*.34f; }
    @Override protected float deadRoll() { return 0; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(h.weak()) return flag(h.part.endsWith("_l")?EYE_L:EYE_R)?1:2.2f;
        if(h.part.startsWith("jaw") || h.part.startsWith("tongue")) return act()==STRIKE || act()==DAZED?1.8f:1;
        if(h.part.startsWith("head") || h.part.startsWith("hood")) return act()==DAZED?1.4f:.75f;
        return Strike.blunt(by)?.7f:.4f;
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        flag(SHIP,false);
        if(!h.weak() || took<=0) return;
        int q=h.part.endsWith("_l")?0:1;
        if(flag(q) || (eyes[q]+=took)<26) return;
        var level=(ServerLevel)level();
        flag(q,true);
        Fx.send(level,Fx.Kind.BLAST,at,Vec3.ZERO,3,0xffb43c,22);
        Fx.send(level,Fx.Kind.SHAKE,at,1);
        GiantSounds.play(level,at,GiantSounds.SCREECH,7,.7f);
        act(DAZED);
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        if(!stack.is(Items.MILK_BUCKET) || !(h.part.startsWith("jaw") || h.part.startsWith("tongue") || h.part.startsWith("head"))) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level) {
            if(!player.isCreative()) player.setItemInHand(hand,new ItemStack(Items.BUCKET));
            Fx.send(level,Fx.Kind.SHOCK,at,Vec3.ZERO,40,0xfff6da,44);
            Fx.send(level,Fx.Kind.FLASH,at,Vec3.ZERO,.7,0xfffbe8,30);
            GiantSounds.play(level,at,GiantSounds.CHIME,6,.8f);
            for(var p:level.players()) if(p.distanceToSqr(this)<120*120) p.displayClientMessage(Component.translatable("message.sableseas.boiuna.free"),false);
            loot(level,"secret",at,player);
            die(damageSources().playerAttack(player));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    private Vec3 lamp(int q) { return at(q==0?"eye_l":"eye_r"); }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var foe=prey(flag(SHIP)?120:100);
        double sea=sea();
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.22); wantY=sea-2.4; return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double size=ship==null?0:Ships.half(ship);
        double gap=water(foe,ship);
        boolean blind=flag(EYE_L) && flag(EYE_R),rage=getHealth()<getMaxHealth()*.45;
        int t=t();
        wait--;
        if(flag(SHIP)) {
            // The disguise: two lanterns on the water that keep their distance, then don't.
            circle(goal,34+size,.24,side,sea-1.6);
            aim(foe.getEyePosition());
            if(tickCount%60==0) GiantSounds.play(level,position(),GiantSounds.WHISPER,3,.8f);
            if(pain>0 || t>420 && gap<50 || gap<9) { flag(SHIP,false); GiantSounds.play(level,position(),GiantSounds.ROAR,7,.8f); wait=20; act(SWIM); }
            return;
        }
        switch(act()) {
            case SWIM -> {
                aim(foe.getEyePosition());
                if(wait>0) { circle(goal,22+size,.62,side,sea-2.2); return; }
                // Comes up beside whoever it wants, not beside the middle of the ship.
                if(gap>(ship==null?17:9) || flat(foe.position())>27) { swim(headingTo(foe.position()),gap<14?.35:.72,sea-2); return; }
                act(RISE);
                GiantSounds.play(level,position(),GiantSounds.HISS,6,.6f);
                Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,7,0xffffff,34);
            }
            case RISE -> {
                stand(goal,sea);
                aim(foe.getEyePosition());
                if(t<34) return;
                int n=round++;
                act(ship!=null && n%4==3?COIL:!blind && n%3==1?GAZE:STRIKE);
            }
            case STRIKE -> {
                stand(goal,sea);
                if(t<20) aim(foe.position().add(0,.6,0));
                if(t==18) GiantSounds.play(level,at("head"),GiantSounds.HISS,6,1);
                if(t>=STRIKE_HIT-3 && t<=STRIKE_HIT+4) blow("head|jaw",1.6,17,1.5);
                if(t==STRIKE_HIT) {
                    var at=at("jaw");
                    GiantSounds.play(level,at,GiantSounds.CRASH,5,1.1f);
                    Fx.send(level,Fx.Kind.SHAKE,at,.9);
                    for(var s:Ships.near(level,new AABB(at,at).inflate(5))) if(Ships.smash(level,s,at,3,28,this)>0) {
                        Ships.push(s,at,aim().subtract(getX(),getY()+14,getZ()).normalize().multiply(1,.3,1).scale(4.5));
                        Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),2.4,0x9a7650,30);
                    }
                    if(at.y<sea+3) Fx.send(level,Fx.Kind.SPLASH,new Vec3(at.x,sea,at.z),Vec3.ZERO,6,0xffffff,30);
                    wash(at,8);
                }
                if(t>66) { if(rage && dice.nextInt(3)!=0) act(STRIKE); else rest(46); }
            }
            case GAZE -> {
                stand(goal,sea);
                aim(foe.getEyePosition());
                if(t==6) GiantSounds.play(level,at("head"),GiantSounds.HUM,7,.6f);
                if(t>18 && t%2==0) for(int q=0;q<2;q++) if(!flag(q)) charm(level,q);
                if(pain>40) { act(DAZED); return; }
                if(t>130) rest(40);
            }
            case COIL -> {
                // Swims a ring around the hull and closes it.
                if(ship==null) { rest(20); return; }
                double r=Math.max(9,size*.75+13-t*.05);
                circle(goal,r,1.05,side,sea-1.4);
                if(t>60 && t%24==0 && gap<24) {
                    double a=dice.nextDouble()*Math.PI*2;
                    var at=goal.add(Math.cos(a)*size*.6,-1,Math.sin(a)*size*.6);
                    for(int i=0;i<6 && Ships.smash(level,ship,at,2.5,20,this)==0;i++) at=at.lerp(goal,.25);
                    Ships.push(ship,at,goal.subtract(at).normalize().scale(1.6));
                    GiantSounds.play(level,at,GiantSounds.CRACK,3,.55f);
                    Fx.send(level,Fx.Kind.SHAKE,goal,.5);
                }
                if(pain>55) { act(DAZED); return; }
                if(t>260) rest(50);
            }
            case DAZED -> {
                stand(goal,sea);
                speed*=.8;
                if(t>110) rest(30);
            }
            default -> act(SWIM);
        }
    }
    private void rest(int ticks) {
        act(SWIM);
        wait=getHealth()<getMaxHealth()*.45?ticks/2:ticks;
        side=dice.nextBoolean()?1:-1;
    }
    private void stand(Vec3 goal,double sea) { wantYaw=(float)headingTo(getTarget()!=null?getTarget().position():goal); wantSpeed=0; speed*=.92; wantY=sea-2; }
    /** Eyes that meet the lantern can't leave it, unless they look away in time. */
    private void charm(ServerLevel level,int q) {
        var lamp=lamp(q);
        for(var p:level.players()) {
            if(!fair(p) || p.distanceToSqr(lamp)>46*46) continue;
            var to=lamp.subtract(p.getEyePosition());
            double d=to.length();
            if(to.dot(p.getLookAngle())/d<.88 || p.hasEffect(MobEffects.BLINDNESS)) continue;
            if(level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),lamp,net.minecraft.world.level.ClipContext.Block.VISUAL,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS) continue;
            if(q==0 || flag(EYE_L)) Fx.send(level,Fx.Kind.BEAM,lamp,p.getEyePosition().subtract(lamp),.35,0xffc65a,5);
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION,60,0,true,false));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,14,1,true,false));
            var pull=to.multiply(1,0,1).normalize().scale(.085);
            p.setDeltaMovement(p.getDeltaMovement().add(pull));
            p.hurtMarked=true;
            if(t()%40==0) p.hurt(wrath(),force(2));
        }
    }
    @Override protected double born() { return 3; }
}
