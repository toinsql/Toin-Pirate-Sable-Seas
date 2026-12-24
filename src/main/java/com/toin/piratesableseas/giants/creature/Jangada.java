package com.toin.piratesableseas.giants.creature;

import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.anim.RaftAnim;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A few logs, a shirt for a sail and three boxes. Solid like the rest, and it can sink. */
public final class Jangada extends Giant {
    public boolean sinking;
    public Jangada(EntityType<? extends Giant> type,Level level,Kind kind) {
        super(type,level,kind,new RaftAnim());
        width=6; cruise=-.15; draft=2; turnMost=.2f; climb=.4;
    }
    @Override protected double weight() { return 600; }
    @Override protected double ram() { return 0; }
    @Override public float shine() { return .25f; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void think() {
        var level=(ServerLevel)level();
        if(sinking) { wantRoll=26; wantY=sea()-6; climb=.03; if(getY()<sea()-5) discard(); return; }
        // Whoever is on it paddles towards the first sail in sight.
        var near=level.getNearestPlayer(this,130);
        if(near!=null && !near.isSpectator() && flat(near.position())>13) swim(headingTo(near.position()),.07,sea()+.15); else roam(.02);
        wantY=sea()+.15;
        if(tickCount%70==0) Fx.send(level,Fx.Kind.RING,new Vec3(getX(),sea(),getZ()),Vec3.ZERO,8,0xffffff,40);
    }
    @Override protected boolean struck(int hunk,Vec3 at,DamageSource by,float amount) {
        var level=(ServerLevel)level();
        var h=body.hunks[hunk];
        GiantSounds.play(level,at,GiantSounds.CHIP,1,.7f);
        if(!h.part.startsWith("crate")) return false;
        lose(h.cut);
        GiantSounds.play(level,at,GiantSounds.CRACK,1.6f,1.3f);
        Fx.send(level,Fx.Kind.DEBRIS,at,new Vec3(0,1,0),1.2,0x9a7650,24);
        loot(level,"crate",at,by.getEntity());
        return true;
    }
    @Override protected double born() { return 0; }
}
