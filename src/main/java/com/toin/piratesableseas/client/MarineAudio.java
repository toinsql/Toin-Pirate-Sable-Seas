package com.toin.piratesableseas.client;

import com.toin.piratesableseas.SableSeasConfig;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import com.toin.piratesableseas.ocean.OceanEnvironment;
import com.toin.piratesableseas.ocean.RegionalSea;
import com.toin.piratesableseas.registry.ModSounds;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;

/** One listener mix. No world edits, per-ship sound channels or network traffic. */
final class MarineAudio {
    private MarineAudio() {}

    private static final Channel SEA=new Channel(ModSounds.OPEN_SEA,SoundSource.AMBIENT,true);
    private static final Channel SURF=new Channel(ModSounds.SURF,SoundSource.AMBIENT,false);
    private static final Channel BELOW=new Channel(ModSounds.SUBMERGED_SEA,SoundSource.AMBIENT,true);
    private static final Channel BOW=new Channel(ModSounds.BOW_WASH,SoundSource.BLOCKS,false);
    private static final RandomSource random=RandomSource.create();
    private static ClientLevel world;
    private static int age, nextCreak, nextImpact;
    private static double water, land, coastX, coastZ, lastHeight;
    private static UUID previous, nearest;
    private static double proximity, speed, beam, shipX, shipY, shipZ, bowX, bowZ;
    private static boolean ship;

    static void begin(Minecraft mc) {
        ClientLevel level=mc.player!=null && mc.level!=null && mc.level.dimension()==Level.OVERWORLD
                ?mc.level:null;
        if(world!=level) {
            SEA.clear(mc);
            SURF.clear(mc);
            BELOW.clear(mc);
            BOW.clear(mc);
            world=level;
            water=land=Double.POSITIVE_INFINITY;
            age=0;
            nextCreak=65;
            nextImpact=24;
            previous=null;
        }
        nearest=null;
        proximity=0;
    }

    // Called only for vessels actually intersecting water, during existing wake sampling.
    static void vessel(Vec3 eye,UUID id,double x,double y,double z,double width,TrailField.Track track,boolean large) {
        double distance=Math.max(0,Math.sqrt(eye.distanceToSqr(x,y,z))-Math.min(15,width*1.45));
        double gain=MarineMix.fade(distance,4,36);
        if(gain<=proximity) return;
        double vx=track.velocityX(), vz=track.velocityZ();
        double motion=Math.hypot(vx,vz);
        double reach=Math.min(12,width*1.65)/Math.max(.04,motion);
        nearest=id;
        proximity=gain;
        speed=motion*20;
        ship=large;
        beam=width;
        shipX=x; shipY=y; shipZ=z;
        bowX=x+vx*reach;
        bowZ=z+vz*reach;
    }

    // Sample loaded columns only. A lake, river or pond without a marine biome
    // nearby must not start the breakers. Never ask the chunk provider to load land.
    private static void coast(Vec3 eye,int sea) {
        water=land=Double.POSITIVE_INFINITY;
        double wetX=0,wetZ=0,dryX=0,dryZ=0;
        var pos=new BlockPos.MutableBlockPos();
        for(int i=-6;i<=6;i++) for(int j=-6;j<=6;j++) {
            if(i*i+j*j>36) continue;
            int x=(int)Math.floor(eye.x)+i*7,z=(int)Math.floor(eye.z)+j*7;
            if(!world.hasChunk(x>>4,z>>4)) continue;
            pos.set(x,sea-1,z);
            var state=world.getBlockState(pos);
            double d=7*Math.sqrt(i*i+j*j);
            if(state.getFluidState().is(FluidTags.WATER)) {
                if(d>=water) continue;
                var biome=world.getBiome(pos);
                if(!OceanEnvironment.isStrictOceanBiome(biome) && !biome.is(net.minecraft.tags.BiomeTags.IS_BEACH)) continue;
                if(!world.canSeeSky(pos.above())) continue;
                water=d; wetX=x+.5; wetZ=z+.5;
            } else if(state.blocksMotion() && d<land) {
                land=d; dryX=x+.5; dryZ=z+.5;
            }
        }
        if(water<44 && land<39) {
            coastX=(wetX+dryX)*.5;
            coastZ=(wetZ+dryZ)*.5;
        }
    }

    // Distance attenuation is already part of the vessel mix. A listener on a
    // large stern can be farther from the bow than OpenAL's normal 16-block cutoff.
    private static void detail(Minecraft mc,SoundEvent sound,double x,double y,double z,float gain,float pitch) {
        mc.getSoundManager().play(new net.minecraft.client.resources.sounds.SimpleSoundInstance(
                sound.getLocation(),SoundSource.BLOCKS,gain,pitch,random,false,0,
                SoundInstance.Attenuation.NONE,x,y,z,false));
    }

    static void mix(Minecraft mc) {
        if(world==null || mc.isPaused() || !SableSeasConfig.CLIENT_SPEC.isLoaded()) return;
        var camera=mc.gameRenderer.getMainCamera();
        Vec3 eye=camera.getPosition();
        int sea=world.getSeaLevel();
        boolean below=camera.getFluidInCamera()==FogType.WATER;
        if(age++%10==0) {
            if(eye.y>sea+65 || eye.y<sea-66) water=land=Double.POSITIVE_INFINITY;
            else coast(eye,sea);
        }
        if(water>44 && nearest==null && !SEA.live() && !SURF.live() && !BELOW.live() && !BOW.live()) {
            previous=null;
            return;
        }
        var cfg=RegionalSea.config(eye.x,eye.z);
        double energy=MarineMix.swell(cfg.heightScale(),cfg.windSpeed(),GerstnerOcean.getWeatherIntensity());
        double height=MarineMix.fade(Math.abs(eye.y-sea),8,below?68:62);
        double exposure=below?0:world.canSeeSky(BlockPos.containing(eye))?1:.23;
        double seaGain=SableSeasConfig.seaVolume.get()*height*MarineMix.fade(water,5,44);
        double coast=MarineMix.breakers(water,land);
        SEA.set(mc,seaGain*exposure*(.22+.19*energy)*(1-.45*coast),.91+.09*energy,0,0,0);
        BELOW.set(mc,below?seaGain*.38:0,.85+.06*energy,0,0,0);
        SURF.set(mc,SableSeasConfig.surfVolume.get()*height*exposure*coast*(.16+.42*energy),
                .87+.13*energy,coastX,sea,coastZ);

        double level=proximity*SableSeasConfig.vesselVolume.get()*(below?.08:.48+.52*exposure);
        BOW.set(mc,level*MarineMix.wash(speed,beam,energy),.77+Math.min(.48,speed*.066),bowX,shipY,bowZ);
        if(nearest!=null && level>.04 && !below) {
            double impact=nearest.equals(previous)?Math.abs(shipY-lastHeight):0;
            if(ship && age>=nextCreak) {
                detail(mc,ModSounds.TIMBER.get(),shipX,shipY+1,shipZ,
                        (float)(level*(.14+.14*energy)),.81f+random.nextFloat()*.31f);
                nextCreak=age+(int)((116+random.nextInt(235))/(.55+.54*energy+.045*speed));
            }
            if(age>=nextImpact && speed>.85 && impact>.045) {
                detail(mc,ModSounds.BOW_HIT.get(),bowX,shipY,bowZ,
                        (float)(level*Math.min(.72,.11+impact*1.4+speed*.032)),.81f+random.nextFloat()*.39f);
                nextImpact=age+22+random.nextInt(57);
            }
        }
        previous=nearest;
        lastHeight=shipY;
    }

    private static final class Channel {
        final Supplier<SoundEvent> event;
        final SoundSource category;
        final boolean relative;
        Loop loop;
        Channel(Supplier<SoundEvent> event,SoundSource category,boolean relative) {
            this.event=event;
            this.category=category;
            this.relative=relative;
        }
        boolean live() { return loop!=null; }
        void clear(Minecraft mc) {
            if(loop==null) return;
            mc.getSoundManager().stop(loop);
            loop=null;
        }
        void set(Minecraft mc,double gain,double pitch,double x,double y,double z) {
            if(loop!=null && (loop.isStopped() || age%40==0 && !mc.getSoundManager().isActive(loop))) clear(mc);
            if(loop==null) {
                if(gain<.004 || mc.options.getSoundSourceVolume(category)<=0
                        || mc.options.getSoundSourceVolume(SoundSource.MASTER)<=0) return;
                loop=new Loop(this,x,y,z);
                mc.getSoundManager().play(loop);
            }
            loop.target=(float)Math.clamp(gain,0,1);
            loop.frequency=(float)pitch;
            if(gain>.003) loop.locate(x,y,z);
        }
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        float target,frequency=1;
        Loop(Channel channel,double x,double y,double z) {
            super(channel.event.get(),channel.category,RandomSource.create());
            looping=true;
            relative=channel.relative;
            attenuation=SoundInstance.Attenuation.NONE; // Distance is already in the mix.
            volume=.004f;
            this.x=x; this.y=y; this.z=z;
        }
        void locate(double tx,double ty,double tz) {
            x+=(tx-x)*.23; y+=(ty-y)*.23; z+=(tz-z)*.23;
        }
        @Override public void tick() {
            volume+=(target-volume)*(target>volume?.075f:.105f);
            pitch+=(frequency-pitch)*.055f;
            if(target<.003f && volume<.003f) stop();
        }
    }
}
