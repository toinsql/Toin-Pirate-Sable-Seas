package com.toin.piratesableseas.giants.creature;

import static com.toin.piratesableseas.giants.anim.NautilusAnim.*;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.NautilusAnim;
import com.toin.piratesableseas.giants.body.Body;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Náutilo-Torre. An old merchant with ten arms: gold or nacre for whatever the sea brought it. Rude customers get a shut door. */
public final class Nautilo extends Giant {
    private int deals=8,restock;
    private Player customer;
    private boolean fine;
    public Nautilo(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new NautilusAnim());
        width=12; cruise=7; draft=14; turnMost=.8f; thrust=.01; climb=.1;
    }
    @Override protected double weight() { return 12000; }
    @Override protected double ram() { return .3; }
    @Override protected float pace() { return .07f; }
    @Override protected float deadRoll() { return 0; }
    @Override protected double deadDepth() { return 6; }
    @Override public int blood() { return 0x2a5a8a; }
    @Override protected float soft(Body.Hunk h,DamageSource by,float amount) {
        if(h.armor()) return Strike.blunt(by)?.6f:act()==HIDE?0:.12f;
        return act()==HIDE?.2f:h.weak()?2:1.1f;
    }
    @Override protected void hurtAt(Body.Hunk h,Vec3 at,DamageSource by,float took) {
        if(act()==HIDE || carcass()) return;
        var level=(ServerLevel)level();
        act(HIDE);
        GiantSounds.play(level,at,GiantSounds.CLANG,5,.45f);
        Fx.send(level,Fx.Kind.INK,at("body"),Vec3.ZERO,6,0x141020,90);
    }
    @Override protected InteractionResult touched(Player player,InteractionHand hand,Body.Hunk h,Vec3 at) {
        var stack=player.getItemInHand(hand);
        boolean nacre=stack.is(Items.NAUTILUS_SHELL);
        if(!nacre && !stack.is(Items.GOLD_INGOT) && !stack.is(Items.EMERALD) || act()!=SWIM) return InteractionResult.PASS;
        if(level() instanceof ServerLevel level) {
            if(deals<=0) { GiantSounds.play(level,at,GiantSounds.CLANG,3,.6f); act(HIDE); return InteractionResult.SUCCESS; }
            stack.consume(1,player);
            deals--;
            customer=player;
            fine=nacre;
            act(TRADE);
            GiantSounds.play(level,at,GiantSounds.CHIME,3,1.2f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override protected void think() {
        var level=(ServerLevel)level();
        double sea=sea();
        int t=t();
        if(++restock>6000) { restock=0; deals=8; }
        switch(act()) {
            case SWIM -> {
                roam(.1);
                // Curious about anybody who carries gold.
                if(tickCount%20==0) for(var p:level.players()) if(p.distanceToSqr(this)<30*30 && fair(p) && (p.getMainHandItem().is(Items.GOLD_INGOT) || p.getMainHandItem().is(Items.NAUTILUS_SHELL) || p.getMainHandItem().is(Items.EMERALD))) customer=p;
                if(customer!=null && customer.isAlive() && customer.distanceToSqr(this)<34*34) {
                    double d=flat(customer.position());
                    swim(headingTo(customer.position()),d>15?.2:0,Math.clamp(customer.getY()+7,sea-14,sea+5));
                } else customer=null;
            }
            case TRADE -> {
                wantSpeed=0;
                if(customer!=null) wantYaw=(float)headingTo(customer.position());
                if(t==44) { loot(level,fine?"nacre":"trade",at("tentacle"),customer); Fx.send(level,Fx.Kind.GLOW,at("tentacle"),Vec3.ZERO,2,0xffd878,18); GiantSounds.play(level,at("tentacle"),GiantSounds.CHIME,3,.9f); }
                if(t>60) act(SWIM);
            }
            case HIDE -> {
                // Shoots off backwards, then waits behind its door.
                if(t<14) { way=way.add(ahead().scale(-.06)); shove=shove.add(ahead().scale(-.11)); }
                wantSpeed=0; wantY=sea-9;
                if(t%30==0) Fx.send(level,Fx.Kind.BUBBLES,position(),new Vec3(0,.2,0),5,0xffffff,40);
                if(t>260) act(SWIM);
            }
            default -> act(SWIM);
        }
    }
}
