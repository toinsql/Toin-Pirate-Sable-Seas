package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import static com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler.localToWorld;

/** Transient, server-side cues. Never serialized or replayed on a client sync. */
final class RigSounds {
    // Adjacent yards are often linked to a single input. Avoid stacking the
    // same transient on every sail in the same tick and saturating the mixer.
    private static final java.util.Map<net.minecraft.world.level.Level,Batch> batches=new java.util.WeakHashMap<>();
    private static final class Batch {
        long tick;
        final java.util.ArrayList<Cue> cues=new java.util.ArrayList<>();
        boolean alreadyAudible(long now,SoundEvent sound,double x,double y,double z) {
            if(tick!=now) {tick=now;cues.clear();}
            for(var cue:cues) if(cue.sound==sound && cue.point.distanceToSqr(x,y,z)<144) return true;
            if(cues.size()<64) cues.add(new Cue(sound,new net.minecraft.world.phys.Vec3(x,y,z)));
            return false;
        }
    }
    private record Cue(SoundEvent sound,net.minecraft.world.phys.Vec3 point) {}

    private long lastMove=-100, lastCloth=-100, lastBrace=-100, nextFlutter;
    private int direction;

    static void play(BlockEntity at,SoundEvent event,float volume,float pitch) {
        var level=at.getLevel();
        if(level==null || level.isClientSide) return;
        var local=at.getBlockPos().getCenter();
        var world=localToWorld(level,local);
        double x=world==null?local.x:world.x, y=world==null?local.y:world.y, z=world==null?local.z:world.z;
        if(event.getLocation().getNamespace().equals("sableseas") &&
                batches.computeIfAbsent(level,k->new Batch()).alreadyAudible(level.getGameTime(),event,x,y,z)) return;
        level.playSound(null,x,y,z,event,SoundSource.BLOCKS,volume,
                pitch*(.96f+.08f*level.random.nextFloat()));
    }

    static void tie(RigEntity rig) {
        play(rig,SoundEvents.LEASH_KNOT_PLACE,.6f,1.14f);
    }

    static void damage(RigEntity rig) {
        play(rig,rig.hasSail?ModSounds.CANVAS_TEAR.get():SoundEvents.WOOD_BREAK,.72f,.88f);
    }

    void tick(RigEntity rig,long now,int before,int oldAngle) {
        if(!rig.hasSail || rig.damage>=4) {
            direction=0;
            return;
        }
        int step=Integer.compare(rig.opening,before);
        float size=Math.clamp(1.16f-.028f*rig.width,.82f,1.1f);
        if(step!=0) {
            // A low RPM motor can advance just one notch at a time. Keep the
            // same cadence across these gaps, independently of input packets.
            if(now-lastCloth>=13 || (step!=direction && now-lastCloth>=5)) {
                play(rig,step>0?ModSounds.UNFURL.get():ModSounds.FURL.get(),.53f,step>0?size:size*.85f);
                lastCloth=now;
            }
            direction=step;
            lastMove=now;
            if(rig.opening==0 || rig.opening==60) {
                play(rig,rig.opening==60?ModSounds.CANVAS_SNAP.get():ModSounds.BELAY.get(),.58f,size);
                direction=0;
            }
        } else if(direction!=0 && now-lastMove>=5) {
            play(rig,ModSounds.BELAY.get(),.31f,1.14f);
            direction=0;
        }
        if(oldAngle!=rig.angle && now-lastBrace>=11) {
            play(rig,ModSounds.HAUL.get(),.36f,.97f);
            lastBrace=now;
        }
        if(now>=nextFlutter) {
            double load=Math.abs(rig.pressure);
            if(nextFlutter!=0 && rig.opening>14 && load>3
                    && now-lastMove>30 && now-lastBrace>20) {
                float gain=(float)Math.min(.36,.06+.012*load)*rig.opening/60f;
                play(rig,ModSounds.CANVAS_SNAP.get(),gain,size);
            }
            nextFlutter=now+Math.max(60,200-(int)(load*6))+rig.getLevel().random.nextInt(245);
        }
    }
}
