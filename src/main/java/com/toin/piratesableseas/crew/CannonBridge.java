package com.toin.piratesableseas.crew;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The only class that knows Create Big Cannons. Blocks, rounds and effects go by registry name and a handful
 * of methods by reflection, so the mod still runs without it and a missing method only turns one detail off.
 */
final class CannonBridge {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static final String MOD="createbigcannons";
    private static final Class<?> CANNON=type("cannons.big_cannons.BigCannonBlock");
    private static final Map<ResourceLocation,Ballistics.Shell> SHELLS=new HashMap<>();
    private CannonBridge() {}

    private static Class<?> type(String name) {
        try { return Class.forName("rbasamoyai.createbigcannons."+name,false,CannonBridge.class.getClassLoader()); }
        catch(Throwable absent) { return null; }
    }
    private static Method method(Class<?> owner,String name,int count) {
        for(var c=owner;c!=null && c!=Entity.class;c=c.getSuperclass()) for(var m:c.getDeclaredMethods())
            if(m.getName().equals(name) && m.getParameterCount()==count && !m.isBridge()) { m.setAccessible(true); return m; }
        return null;
    }
    static boolean present() { return CANNON!=null; }

    /** Cheap look before {@link #read}. */
    static boolean mount(net.minecraft.world.level.block.entity.BlockEntity entity) {
        var id=BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock());
        return CANNON!=null && id.getNamespace().equals(MOD) && (id.getPath().equals("cannon_carriage") || id.getPath().equals("fixed_cannon_mount"));
    }

    record Gun(BlockPos mount,List<BlockPos> bore,Direction muzzle) {}

    /** The gun standing on a carriage or fixed mount, breech first. Null when it is not a complete big cannon. */
    static Gun read(Level level,BlockPos mount) {
        if(CANNON==null) return null;
        var state=level.getBlockState(mount);
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if(!id.getNamespace().equals(MOD) || !id.getPath().equals("cannon_carriage") && !id.getPath().equals("fixed_cannon_mount")) return null;
        var seat=mount.above();
        if(!tube(level,seat,null)) return null;
        var axis=level.getBlockState(seat).getValue(BlockStateProperties.FACING).getAxis();
        if(axis==Direction.Axis.Y) return null;
        var one=Direction.get(Direction.AxisDirection.POSITIVE,axis);
        BlockPos front=seat,back=seat;
        for(int i=0;i<24 && tube(level,front.relative(one),axis);i++) front=front.relative(one);
        for(int i=0;i<24 && tube(level,back.relative(one.getOpposite()),axis);i++) back=back.relative(one.getOpposite());
        boolean closedFront=closed(level,front),closedBack=closed(level,back);
        if(closedFront==closedBack) return null;
        var muzzle=closedBack?one:one.getOpposite();
        var start=closedBack?back:front;
        int length=start.distManhattan(closedBack?front:back)+1;
        var bore=new ArrayList<BlockPos>();
        for(int i=0;i<length;i++) bore.add(start.relative(muzzle,i));
        return length<2?null:new Gun(mount.immutable(),bore,muzzle);
    }
    private static boolean tube(Level level,BlockPos pos,Direction.Axis axis) {
        var state=level.getBlockState(pos);
        return CANNON.isInstance(state.getBlock()) && state.hasProperty(BlockStateProperties.FACING)
                && (axis==null || state.getValue(BlockStateProperties.FACING).getAxis()==axis);
    }
    private static boolean closed(Level level,BlockPos pos) {
        var state=level.getBlockState(pos);
        try {
            // The same name also exists for assembled contraptions.
            Method opening=null;
            for(var m:CANNON.getMethods())
                if(m.getName().equals("getOpeningType") && m.getParameterCount()==3 && m.getParameterTypes()[0].isInstance(level)) opening=m;
            return opening!=null && !opening.invoke(state.getBlock(),level,state,pos).toString().equals("OPEN");
        } catch(ReflectiveOperationException | IllegalArgumentException broken) {
            return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_end");
        }
    }

    /** Writes powder and shot into a captured barrel, the same way the mod stores a hand loaded gun. */
    static void stow(FixtureEntity core,Gun gun,int charge,ResourceLocation round,double speed) {
        if(core.stowed==charge) return;
        core.stowed=charge;
        int powder=charge<1?0:Math.clamp(Math.round(speed/2),1,Math.max(1,gun.bore.size()-2));
        for(int i=1;i<gun.bore.size();i++) {
            var cell=core.cell(gun.bore.get(i).subtract(core.getBlockPos()));
            if(cell==null || cell.heldData==null) continue;
            for(var key:new String[]{"State","Pos","Data"}) cell.heldData.remove(key);
            if(i<=powder) load(cell.heldData,MOD+":powder_charge","axis",gun.muzzle.getAxis().getName());
            else if(charge>1 && i==powder+1) load(cell.heldData,item(round).toString(),"facing",gun.muzzle.getName());
            cell.setChanged();
        }
    }
    private static void load(CompoundTag barrel,String block,String property,String value) {
        var state=new CompoundTag();
        state.putString("Name",block);
        var properties=new CompoundTag();
        properties.putString(property,value);
        state.put("Properties",properties);
        barrel.put("State",state);
        barrel.putLong("Pos",BlockPos.ZERO.asLong());
    }
    /** What the barrel holds now: 0 nothing, 1 powder, 2 shot as well. */
    static int loaded(Level level,Gun gun) {
        int found=0;
        for(var pos:gun.bore) {
            var entity=level.getBlockEntity(pos);
            if(entity==null) continue;
            var name=entity.saveWithoutMetadata(level.registryAccess()).getCompound("State").getString("Name");
            if(name.endsWith("powder_charge") || name.endsWith("powder_block")) found|=1;
            else if(!name.isEmpty() && !name.equals("minecraft:air")) found|=2;
        }
        return found==3?2:found==1?1:0;
    }
    private static ResourceLocation item(ResourceLocation round) {
        return round.toString().equals(MOD+":shot")?round.withPath("solid_shot"):round;
    }
    static ItemStack stack(ResourceLocation round) {
        var item=BuiltInRegistries.ITEM.get(item(round));
        return item==Items.AIR?new ItemStack(Items.IRON_BLOCK):new ItemStack(item);
    }
    static ItemStack powder() {
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(MOD,"powder_charge"));
        return item==Items.AIR?new ItemStack(Items.GUNPOWDER):new ItemStack(item);
    }

    /** Reads gravity and drag from the round itself, so datapacks that change them keep the aim true. */
    static Ballistics.Shell shell(ServerLevel level,ResourceLocation round) {
        return SHELLS.computeIfAbsent(round,id->{
            try {
                var probe=create(level,id);
                if(probe==null) return Ballistics.Shell.SHOT;
                var forces=method(probe.getClass(),"getForces",2);
                if(forces==null) return Ballistics.Shell.SHOT;
                var slow=new Vec3(1,0,0);
                var fast=new Vec3(3,0,0);
                probe.setDeltaMovement(slow);
                var a=(Vec3)forces.invoke(probe,probe.position(),slow);
                probe.setDeltaMovement(fast);
                var b=(Vec3)forces.invoke(probe,probe.position(),fast);
                boolean squared=-b.x>-a.x*5;
                return new Ballistics.Shell(a.y,Math.max(0,-a.x),squared);
            } catch(Throwable changed) {
                LOGGER.warn("Using default ballistics for {}: {}",id,changed.toString());
                return Ballistics.Shell.SHOT;
            }
        });
    }
    static void forget() { SHELLS.clear(); }

    private static Entity create(ServerLevel level,ResourceLocation id) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(type->type.create(level)).orElse(null);
    }

    static Entity fire(ServerLevel level,ResourceLocation round,Vec3 muzzle,Vec3 direction,double speed,double spread,Vec3 way,LivingEntity gunner) {
        var shot=create(level,round);
        if(shot==null) return null;
        shot.setPos(muzzle);
        try {
            var charge=method(shot.getClass(),"setChargePower",1);
            if(charge!=null) charge.invoke(shot,(float)speed);
            var fuze=method(shot.getClass(),"setFuze",1);
            var tip=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(MOD,"impact_fuze"));
            if(fuze!=null && tip!=Items.AIR) fuze.invoke(shot,new ItemStack(tip));
        } catch(ReflectiveOperationException partial) { LOGGER.debug("Round {} fired bare",round,partial); }
        if(shot instanceof Projectile projectile) {
            projectile.setOwner(gunner);
            projectile.shoot(direction.x,direction.y,direction.z,(float)speed,(float)spread);
        } else shot.setDeltaMovement(direction.scale(speed));
        shot.setDeltaMovement(shot.getDeltaMovement().add(way));
        level.addFreshEntity(shot);
        shot.xRotO=shot.getXRot();
        shot.yRotO=shot.getYRot();
        smoke(level,muzzle,direction,speed);
        return shot;
    }
    private static void smoke(ServerLevel level,Vec3 at,Vec3 direction,double speed) {
        var plume=particle(level,"big_cannon_plume",t->{
            t.putFloat("size",1.4f);
            t.putFloat("power",(float)speed);
            t.putInt("lifetime",10);
        });
        float pitch=.92f+level.random.nextFloat()*.16f;
        var blast=particle(level,"cannon_blast_wave",t->{
            t.putDouble("blast_radius",speed*8);
            t.putString("sound_event",MOD+":fire_big_cannon");
            t.putString("sound_source",SoundSource.BLOCKS.getName());
            t.putFloat("volume",13);
            t.putFloat("pitch",pitch);
            t.putFloat("air_absorption",2);
            t.putFloat("power",(float)speed);
        });
        for(var player:level.players()) {
            double far=player.distanceToSqr(at);
            if(far>512*512) continue;
            level.sendParticles(player,plume!=null?plume:ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,true,at.x,at.y,at.z,0,direction.x,direction.y,direction.z,1);
            if(blast!=null) player.connection.send(new ClientboundLevelParticlesPacket(blast,true,at.x,at.y,at.z,0,0,0,1,0));
        }
        if(blast==null) level.playSound(null,at.x,at.y,at.z,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.BLOCKS,6,.7f);
    }
    private static ParticleOptions particle(ServerLevel level,String name,java.util.function.Consumer<CompoundTag> fill) {
        var id=ResourceLocation.fromNamespaceAndPath(MOD,name);
        if(!BuiltInRegistries.PARTICLE_TYPE.containsKey(id)) return null;
        var tag=new CompoundTag();
        tag.putString("type",id.toString());
        fill.accept(tag);
        return ParticleTypes.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE),tag)
                .resultOrPartial(problem->LOGGER.debug("No {}: {}",name,problem)).orElse(null);
    }
    static ResourceLocation sound(String path) { return ResourceLocation.fromNamespaceAndPath(MOD,path); }
}
