package com.toin.piratesableseas.water;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.giants.Giant;
import com.toin.piratesableseas.hull.HullInteriorQuery;
import com.toin.piratesableseas.ocean.GerstnerOcean;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/** Small things and the water: what falls in makes a ring, what swims leaves a wake, and all of it drifts with the flow. */
final class WaterTouch {
    /**
     * What a kind of entity does to the water. Any mod or data pack sets it in
     * {@code data/sableseas/data_maps/entity_type/water_touch.json}.
     * @param weight how much water it throws when it falls in, over what its size says. Zero leaves the water alone
     * @param radius of that splash, in blocks, or 0 to go by its size
     * @param drift  how well the water carries it. Zero for something that stands firm
     */
    record Touch(float weight,float radius,float drift) {
        static final Codec<Touch> CODEC=RecordCodecBuilder.create(i->i.group(
                Codec.floatRange(0,100).optionalFieldOf("weight",1f).forGetter(Touch::weight),
                Codec.floatRange(0,24).optionalFieldOf("radius",0f).forGetter(Touch::radius),
                Codec.floatRange(0,4).optionalFieldOf("drift",1f).forGetter(Touch::drift)).apply(i,Touch::new));
        static final Touch PLAIN=new Touch(1,0,1);
    }
    static final DataMapType<EntityType<?>,Touch> MAP=DataMapType.builder(ResourceLocation.fromNamespaceAndPath("sableseas","water_touch"),Registries.ENTITY_TYPE,Touch.CODEC)
            .synced(Touch.CODEC,false).build();
    private static final ThreadLocal<WaterGrid.Spot> SPOT=ThreadLocal.withInitial(WaterGrid.Spot::new);
    /** Most a creature gains in one tick, in blocks per tick. */
    private static final double MOST=.09;
    private WaterTouch() {}

    private static Touch touch(Entity e) {
        var t=e.getType().builtInRegistryHolder().getData(MAP);
        return t==null?Touch.PLAIN:t;
    }

    static void tick(Entity e) {
        Level level=e.level();
        if(level.dimension()!=Level.OVERWORLD || e instanceof Giant || e.isSpectator()) return;
        int sea=level.getSeaLevel();
        double y=e.getY();
        if(y>sea+24 || y<sea-24 && e.yo<sea-24 || !WaterConfig.entities()) return;
        double fall=e.yo-y,pace=Math.hypot(e.getX()-e.xo,e.getZ()-e.zo);
        boolean calm=LiveWater.moving(level)==null;
        if(fall>.22 && fall<12 && y<sea+12) enter(level,e,fall);
        if(e.isPassenger()) return;
        boolean boat=e instanceof Boat;
        if(pace>.06 && pace<3 && (boat || e instanceof LivingEntity) && Math.abs(y-sea)<8) swim(level,e,pace,boat);
        if(!calm) drift(level,e,boat);
    }

    /** From air into the water within this tick. */
    private static void enter(Level level,Entity e,double fall) {
        double x=e.getX(),z=e.getZ();
        if(!LiveWater.sea(level,x,z)) return;
        double surface=GerstnerOcean.getVisualSurfaceHeightFast(level,x,z,level.getGameTime(),0);
        if(e.yo<=surface || e.getY()>surface) return;
        var t=touch(e);
        if(t.weight<=0 || HullInteriorQuery.isDryInterior(level,x,surface-.2,z)) return;
        double f=(e.yo-surface)/Math.max(1e-3,fall);
        x=Mth.lerp(f,e.xo,x); z=Mth.lerp(f,e.zo,z);
        double w=e.getBbWidth(),size=Math.cbrt(w*w*e.getBbHeight());
        // An arrow drops like a stone but there is little of it. A cannonball weighs far more than it looks.
        double speed=e instanceof Projectile?Math.min(3,Math.hypot(fall,.5*Math.hypot(e.getX()-e.xo,e.getZ()-e.zo))):Math.min(2,fall);
        double depth=.75*speed*size*Math.sqrt(t.weight);
        if(depth<.07) return;
        double radius=t.radius>0?t.radius:Math.max(1.1,.9*size+.5*Math.sqrt(depth));
        LiveWater.splash(level,x,z,radius,Math.min(5,depth));
        // Something as heavy as a cannonball also throws up a crown.
        if(t.weight>=8 && level instanceof net.minecraft.server.level.ServerLevel server)
            com.toin.piratesableseas.giants.Fx.send(server,com.toin.piratesableseas.giants.Fx.Kind.SPLASH,new Vec3(x,surface,z),Vec3.ZERO,Math.min(6,1.2+radius*.8),0xffffff,26);
    }

    /** A bit of water moves from in front to behind: the wake opens by itself. */
    private static void swim(Level level,Entity e,double pace,boolean boat) {
        double x=e.getX(),z=e.getZ();
        if(!LiveWater.sea(level,x,z)) return;
        double surface=GerstnerOcean.getVisualSurfaceHeightFast(level,x,z,level.getGameTime(),0),top=e.getY()+e.getBbHeight();
        if(e.getY()>surface+.2 || top<surface-1.2 || HullInteriorQuery.isDryInterior(level,x,e.getY()+.1,z)) return;
        double size=Math.min(3,Math.cbrt(e.getBbWidth()*e.getBbWidth()*e.getBbHeight())),half=Math.max(.6,e.getBbWidth()*.6);
        double dx=(x-e.xo)/pace,dz=(z-e.zo)/pace,much=Math.min(.35,(boat?.34:.24)*pace*size*touch(e).weight)*WaterConfig.strength();
        var w=LiveWater.of(level);
        if(w==null || much<.012) return;
        drop(w,x+dx*half,z+dz*half,much);
        drop(w,x-dx*half,z-dz*half,-much);
        w.wake();
    }
    /** Shares a little water between the four nearest cells. */
    private static void drop(LiveWater w,double x,double z,double much) {
        x-=.5; z-=.5;
        int bx=Mth.floor(x),bz=Mth.floor(z);
        double a=x-bx,b=z-bz;
        w.grid.add(bx,bz,(float)(much*(1-a)*(1-b)));
        w.grid.add(bx+1,bz,(float)(much*a*(1-b)));
        w.grid.add(bx,bz+1,(float)(much*(1-a)*b));
        w.grid.add(bx+1,bz+1,(float)(much*a*b));
    }

    /** The water slows everything towards standing still. Where it moves itself, that means towards its own speed. */
    private static void drift(Level level,Entity e,boolean boat) {
        // Whoever decides where it goes also takes the push.
        if(level.isClientSide?!e.isControlledByLocalInstance():e instanceof Player) return;
        boolean living=e instanceof LivingEntity,item=e instanceof ItemEntity;
        if(!boat && !living && !item || !boat && !e.isInWater()) return;
        if(e instanceof Player p && p.getAbilities().flying) return;
        var s=SPOT.get();
        double x=e.getX(),z=e.getZ();
        if(!LiveWater.sample(level,x,z,s)) return;
        double push=WaterConfig.swimmers()*touch(e).drift;
        if(push<=0 || Math.abs(s.flowX)+Math.abs(s.flowZ)<.003) return;
        double surface=GerstnerOcean.getVisualSurfaceHeightFast(level,x,z,level.getGameTime(),0),below=surface-e.getY()-(living?.6*e.getBbHeight():0);
        if(boat && (below<-.6 || below>2)) return;
        if(HullInteriorQuery.isDryInterior(level,x,e.getY()+.1,z)) return;
        double grip=boat?.16:item?.2:e.onGround()?.12:.2;
        // The crest takes along more than the trough gives back, as for hulls.
        double crest=Math.clamp(1+1.5*s.height,.15,boat?1.8:2);
        // Boats already follow the bare flow a little, back and forth alike.
        if(boat) crest+=(crest-1)*.15/grip;
        s.flowX*=crest; s.flowZ*=crest;
        // Dive, and it passes over.
        if(below>1) grip/=1+.35*(below-1);
        var v=e.getDeltaMovement();
        double ax=(item?s.flowX-v.x:s.flowX)*grip*push,az=(item?s.flowZ-v.z:s.flowZ)*grip*push,l=Math.hypot(ax,az);
        if(!(l<1e6)) return;
        if(l>MOST) { ax*=MOST/l; az*=MOST/l; }
        e.setDeltaMovement(v.add(ax,0,az));
    }
}
