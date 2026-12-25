package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.CarrancaAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.CarrancaAnim;
import com.toin.piratesableseas.giants.body.Body;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/**
 * Carranca-Rei. The face is wood: arrows stick in it and swords slide. An axe is another matter. Behind the mask it is as
 * soft as anything else, and knows it. It bows to anyone who wears a carved face of their own.
 */
public final class Carranca extends Giant {
    private static final int FACE=13;
    private float mask=190;
    @Override protected float[] wear() { return new float[]{mask}; }
    @Override protected void wear(float[] kept) { mask=kept[0]; }
    private int round,side=1;
    private UUID kin;
    public Carranca(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new CarrancaAnim());
        width=14; cruise=4; draft=15; turnMost=1.7f; thrust=.035; climb=.3;
    }
    private boolean bare() { return (gone()&1L<<FACE)!=0; }
    @Override protected double weight() { return 42000; }
    @Override protected double ram() { return act()==CHARGE?2.6:.9; }
    @Override protected BossEvent.BossBarColor colour() { return BossEvent.BossBarColor.RED; }
    @Override protected float deadRoll() { return 0; }
    @Override protected int prizeCut() { return 12; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(h.cut==FACE) {
            boolean axe=by.getEntity() instanceof LivingEntity e && by.getDirectEntity()==e && e.getMainHandItem().is(ItemTags.AXES);
            split(amount*(axe?3:Strike.blunt(by)?1.4f:.4f)*(h.weak()?1.6f:1),by);
            return axe || h.weak()?.35f:0;
        }
        if(h.weak()) return bare()?2.2f:.3f;
        return h.part.startsWith("body")?.45f:.8f;
    }
    private void split(float amount,DamageSource by) {
        if(bare()) return;
        float before=mask;
        mask-=amount;
        var level=(ServerLevel)level();
        var at=at("mask");
        Fx.send(level,Fx.Kind.DEBRIS,at,ahead(),1.4,0xb83220,26);
        if(mask>95 || before<=0) return;
        if(before>95) {
            flag(0,true);
            Fx.send(level,Fx.Kind.DEBRIS,at,ahead(),5,0xb83220,50);
            GiantSounds.play(level,at,GiantSounds.CRACK,8,.6f);
            if(!thrown) act(CRACKED);
        }
        if(mask<=0) {
            lose(FACE);
            for(int i=0;i<4;i++) Fx.send(level,Fx.Kind.DEBRIS,at.add(dice.nextGaussian()*3,dice.nextGaussian()*3,dice.nextGaussian()*3),new Vec3(0,1,0),6,i%2==0?0xb83220:0xe8b040,70);
            Fx.send(level,Fx.Kind.SHAKE,at,1.6);
            GiantSounds.play(level,at,GiantSounds.CRACK,9,.4f);
            GiantSounds.play(level,at,GiantSounds.SCREECH,9,.5f);
            loot(level,"mask",at,by.getEntity());
            act(CRACKED);
        }
    }

    @Override protected void think() {
        var level=(ServerLevel)level();
        var foe=prey(100);
        double sea=sea();
        int t=t();
        wait--;
        if(foe==null) { if(act()!=SWIM) act(SWIM); roam(.26); return; }
        boolean masked=foe.getItemBySlot(EquipmentSlot.HEAD).is(Items.CARVED_PUMPKIN) || foe.getItemBySlot(EquipmentSlot.HEAD).is(Items.JACK_O_LANTERN);
        if(foe.getUUID().equals(kin) && pain<=0 || masked && getHealth()>=getMaxHealth()*.98 && act()!=CRACKED) { meet(level,foe,sea,t); return; }
        var ship=ship(foe);
        Vec3 goal=ship!=null?Ships.centre(ship):foe.position();
        double gap=water(foe,ship),size=ship==null?0:Ships.half(ship);
        boolean rage=bare() || getHealth()<getMaxHealth()*.4;
        switch(act()) {
            case SWIM -> {
                aim(foe.getEyePosition());
                if(wait>0) { circle(goal,28+size,rage?.8:.6,side,sea-3.6); return; }
                if(gap>24 && gap<60 && dice.nextInt(40)==0) { act(CHARGE); GiantSounds.play(level,at("head"),GiantSounds.ROAR,9,.7f); return; }
                if(gap>12) { swim(headingTo(foe.position()),gap<18?.35:.7,sea-3); return; }
                act(RISE);
                GiantSounds.play(level,position(),GiantSounds.GROWL,8,.45f);
                Fx.send(level,Fx.Kind.SPLASH,new Vec3(getX(),sea,getZ()),Vec3.ZERO,11,0xffffff,40);
            }
            case RISE -> { stand(foe,sea); aim(foe.getEyePosition()); if(t>(rage?18:32)) act(round++%3==2?ROAR:BITE); }
            case BITE -> {
                stand(foe,sea);
                if(t<20) aim(foe.position().add(0,.5,0));
                if(t>=BITE_HIT-3 && t<=BITE_HIT+3) blow("face|jaw|mask|chin|tooth",1.8,20,1.8);
                if(t==BITE_HIT) {
                    var at=at("jaw").add(ahead().scale(6));
                    GiantSounds.play(level,at,GiantSounds.CLANG,8,.45f);
                    Fx.send(level,Fx.Kind.SHAKE,at,1.2);
                    if(at.y<sea+4) Fx.send(level,Fx.Kind.SPLASH,new Vec3(at.x,sea,at.z),Vec3.ZERO,10,0xffffff,36);
                    wash(at,9);
                    for(var s:Ships.near(level,new AABB(at,at).inflate(7))) for(int i=0;i<6;i++) {
                        var p=at.lerp(Ships.centre(s),i*.12);
                        if(Ships.smash(level,s,p,3.4,40,this)==0) continue;
                        Fx.send(level,Fx.Kind.DEBRIS,p,new Vec3(0,1,0),3,0x9a7650,36);
                        aim(p);
                        act(CHEW);
                        return;
                    }
                }
                if(t>66) next(rage?16:44);
            }
            case CHEW -> {
                // It has the hull between its teeth and shakes it like a dog with a shoe.
                if(ship==null) { next(20); return; }
                stand(foe,sea);
                var at=at("jaw");
                double k=Math.sin(tickCount*.55)*2.2;
                if(t%3==0) Ships.push(ship,at,new Vec3(-ahead().z*k,.5,ahead().x*k));
                if(t%16==0) { Ships.smash(level,ship,aim(),2.6,20,this); GiantSounds.play(level,at,GiantSounds.CRACK,4,.6f); Fx.send(level,Fx.Kind.DEBRIS,aim(),new Vec3(0,1,0),1.8,0x9a7650,26); Fx.send(level,Fx.Kind.SHAKE,at,.6); }
                if(pain>36) { act(CRACKED); GiantSounds.play(level,at,GiantSounds.SCREECH,7,.6f); return; }
                if(t>100) next(rage?20:50);
            }
            case ROAR -> {
                stand(foe,sea);
                if(t==20) GiantSounds.play(level,at("head"),GiantSounds.ROAR,10,.45f);
                if(t>=22 && t<=62 && t%8==6) {
                    var h=at("jaw");
                    Fx.send(level,Fx.Kind.SHOCK,h,Vec3.ZERO,34,0xffb080,16);
                    Fx.send(level,Fx.Kind.SHAKE,h,.8);
                    for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(h,h).inflate(30),this::fair)) {
                        var d=e.position().subtract(h);
                        if(d.normalize().dot(ahead())<.35) continue;
                        // Holding on helps.
                        fling(e,d.multiply(1,0,1).normalize().add(0,.2,0),e.isShiftKeyDown()?.12:.75);
                        e.hurt(wrath(),force(2));
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,200,1));
                    }
                    if(ship!=null) Ships.push(ship,Ships.centre(ship).add(0,3,0),ahead().scale(1.4));
                }
                if(t>88) next(rage?16:40);
            }
            case CHARGE -> {
                if(t<16) { wantYaw=(float)headingTo(goal); wantSpeed=.2; }
                else if(t<66) { wantSpeed=1.5; speed=Math.max(speed,.9); wantY=sea-2.2; if(t<40) wantYaw=(float)headingTo(goal); blow("face|jaw|mask|chin|tooth",1.2,15,2.4); if(t%3==0) Fx.send(level,Fx.Kind.SPRAY,new Vec3(getX(),sea,getZ()).add(ahead().scale(12)),ahead().scale(.3).add(0,.6,0),4,0xffffff,22); }
                else next(40);
            }
            case CRACKED -> { stand(foe,sea); if(t>120) next(20); }
            default -> act(SWIM);
        }
    }
    private void next(int rest) { act(SWIM); wait=rest; side=dice.nextBoolean()?1:-1; }
    private void stand(ServerPlayer foe,double sea) { wantYaw=(float)headingTo(foe.position()); wantSpeed=0; speed*=.9; wantY=sea-3; }
    /** One carved face to another. */
    private void meet(ServerLevel level,ServerPlayer foe,double sea,int t) {
        aim(foe.getEyePosition());
        if(foe.getUUID().equals(kin)) {
            if(act()==BOW && t<130) { stand(foe,sea); return; }
            if(act()!=SWIM) act(SWIM);
            // Escorts whoever it took for family.
            circle(foe.position(),46,.5,1,sea-4);
            return;
        }
        if(water(foe,ship(foe))>20) { if(act()!=SWIM) act(SWIM); swim(headingTo(foe.position()),.4,sea-3.4); return; }
        kin=foe.getUUID();
        act(BOW);
        stand(foe,sea);
        GiantSounds.play(level,at("head"),GiantSounds.BELL,8,.45f);
        foe.displayClientMessage(Component.translatable("message.sableseas.carranca.bow"),true);
        loot(level,"secret",foe.position().add(0,5,0),foe);
    }
    @Override protected boolean fighting() { return super.fighting() && !(getTarget()!=null && getTarget().getUUID().equals(kin) && pain<=0); }
    @Override protected double born() { return 4; }
}
