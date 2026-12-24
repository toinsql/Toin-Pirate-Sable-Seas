package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.crew.CrewFleet;
import dev.ryanhcode.sable.Sable;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.registries.Registries;

public final class NavalCombat extends SavedData {
    private static final Factory<NavalCombat> FACTORY = new Factory<>(NavalCombat::new,NavalCombat::read);
    private static final int PERIOD = 6000;
    private static final class Battle {
        long last;
        /** The last blow that did not come from a crew of the sea. */
        long rival=Long.MIN_VALUE/2;
        int extensions;
        Map<BlockPos,BlockState> missing = new LinkedHashMap<>();
        long expires() { return last + (2L+extensions)*PERIOD; }
    }
    private final Map<UUID,Battle> battles = new HashMap<>();

    private static NavalCombat get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"sableseas_battles");
    }
    static String watch(ServerLevel level,UUID id) {
        var battle=get(level).battles.get(id);
        long now=level.getGameTime();
        if (battle==null || now>=battle.expires()) return "Fora de combate";
        long safe=battle.last+PERIOD;
        return now<safe ? "Combate "+((safe-now+19)/20)+" s"
                : "Reparo "+((battle.expires()-now+19)/20)+" s";
    }

    static long struck(ServerLevel level,UUID id) {
        var battle=get(level).battles.get(id);
        return battle==null?Long.MIN_VALUE:battle.last;
    }
    /** Hit within the last half minute. */
    static boolean engaged(ServerLevel level,UUID id) {
        long last=struck(level,id),now=level.getGameTime();
        return last<=now && last>=now-600;
    }
    /** A crew of the sea is fighting with this ship. From here on the planks she loses can be put back. */
    static void engage(ServerLevel level,UUID id) {
        var data=get(level);
        long now=level.getGameTime();
        var b=data.battles.computeIfAbsent(id,k->new Battle());
        if(now>=b.expires()) b.missing.clear();
        b.last=now;
        b.extensions=0;
        data.setDirty();
    }
    /** That crew is beaten or gone. The time for repairs starts at once, unless somebody else is still in the fight. */
    static boolean settle(ServerLevel level,UUID id) {
        var data=get(level);
        var b=data.battles.get(id);
        long now=level.getGameTime();
        if(b==null || now>=b.last+PERIOD || now<b.rival+PERIOD) return false;
        b.last=now-PERIOD;
        data.setDirty();
        return true;
    }
    static Map<BlockPos,BlockState> wreckage(ServerLevel level,UUID id) {
        var battle=get(level).battles.get(id);
        return battle==null?Map.of():battle.missing;
    }

    static void expire(ServerLevel level) {
        var data = get(level);
        if (data.battles.values().removeIf(b -> b.expires() <= level.getGameTime())) data.setDirty();
    }

    static void mastFailure(ServerLevel level,BlockPos pos) {
        var ship = Sable.HELPER.getContaining(level,pos);
        if (ship == null) return;
        for (int i=0;i<=64;i++) {
            var above = pos.above(i);
            if (!level.hasChunkAt(above) || Sable.HELPER.getContaining(level,above)!=ship
                    || !(level.getBlockState(above).getBlock() instanceof RigBlock part)) break;
            for (Direction face:Direction.Plane.HORIZONTAL) {
                var at=above.relative(face);
                if (level.hasChunkAt(at) && level.getBlockEntity(at) instanceof RigEntity yard
                        && yard.kind==Rig.YARD && yard.facing().getAxis()==face.getAxis() && yard.hasSail
                        && Sable.HELPER.getContaining(level,at)==ship) {
                    if(yard.damage<4) RigSounds.damage(yard);
                    yard.damage=4;
                    yard.target=0;
                    yard.sync();
                }
            }
            if (i==0) continue;
            if (part.kind.carrier() && level.getBlockEntity(above) instanceof RigEntity rig && rig.hasSail) {
                if(rig.damage<4) RigSounds.damage(rig);
                rig.damage=4;
                rig.target=0;
                rig.sync();
            } else if (part.kind != Rig.MAST && part.kind != Rig.MAST_BAND) break;
        }
    }
    public static void projectile(ProjectileImpactEvent e) {
        if (e.getProjectile().level() instanceof ServerLevel l && e.getRayTraceResult() instanceof BlockHitResult hit
                && e.getProjectile().getDeltaMovement().lengthSqr() > .25
                && !(e.getProjectile() instanceof com.toin.piratesableseas.entity.ThrownWaterEntity)) {
            strike(l,hit.getBlockPos(),false,CrewFleet.blow(l,hit.getBlockPos(),e.getProjectile().getOwner()));
        }
    }
    public static void explosion(ExplosionEvent.Detonate e) {
        if (e.getLevel() instanceof ServerLevel l) {
            var by=e.getExplosion().getIndirectSourceEntity();
            for (BlockPos pos : e.getAffectedBlocks()) strike(l,pos,true,CrewFleet.blow(l,pos,by));
        }
    }

    private static boolean safe(BlockState s) {
        return !s.hasBlockEntity() && (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS)
                || s.is(net.minecraft.world.level.block.Blocks.IRON_BLOCK));
    }

    public static void cannonImpact(ServerLevel level,BlockPos pos,net.minecraft.world.entity.Entity shot) {
        // CBC handles penetration and block destruction. Snapshot repairable material before it does.
        strike(level,pos,true,CrewFleet.blow(level,pos,shot instanceof net.minecraft.world.entity.projectile.Projectile p?p.getOwner():null));
    }

    /** A shot went through a sail. */
    static void canvas(ServerLevel level,BlockPos pos,net.minecraft.world.entity.projectile.Projectile shot) { strike(level,pos,false,CrewFleet.blow(level,pos,shot.getOwner())); }
    static void strike(ServerLevel level,BlockPos pos,boolean blast) { strike(level,pos,blast,false); }
    private static void strike(ServerLevel level,BlockPos pos,boolean blast,boolean crew) {
        var ship = Sable.HELPER.getContaining(level,pos);
        if (ship == null || level.isEmptyBlock(pos)) return;
        var data = get(level);
        long now = level.getGameTime();
        var id = ship.getUniqueId();
        var b = data.battles.computeIfAbsent(id,k -> new Battle());
        if (now >= b.expires()) b.missing.clear();
        b.last = now;
        if (!crew) b.rival = now;
        b.extensions = 0;
        var state = level.getBlockState(pos);
        if (blast && (state.is(Rig.MAST.block.get()) || state.is(Rig.MAST_BAND.block.get())
                || state.is(Rig.MAST_BASE.block.get()))) mastFailure(level,pos);
        if (blast && safe(state) && b.missing.size() < 4096) b.missing.putIfAbsent(pos.immutable(),state);
        if (level.getBlockEntity(pos) instanceof RigEntity r && r.kind != Rig.SAIL_LOFT) {
            if(r.damage<4 && (r.hasSail || r.offset!=null)) RigSounds.damage(r);
            // Battens stop a tear at the next panel.
            boolean held=r.foreAft() && r.kindOfSail()==ForeAft.JUNK && level.random.nextBoolean();
            if(!held || blast) r.damage = Math.min(4,r.damage+(blast && !held ? 2 : 1));
            if (r.damage == 4) {
                if (r.offset!=null) r.rigging.release(r,true);
                r.target=0;
            }
            r.sync();
        }
        data.setDirty();
    }

    static void repair(RigEntity rig,Player p,ItemStack stack) {
        if (!(p.level() instanceof ServerLevel level)) return;
        var ship = Sable.HELPER.getContaining(level,rig.getBlockPos());
        if (ship == null) return;
        var data = get(level);
        var b = data.battles.get(ship.getUniqueId());
        long now = level.getGameTime();
        if (b == null || now >= b.expires()) { RigEntity.tell(p,"Sem reconstrução pendente"); return; }
        if (now < b.last+PERIOD) {
            RigEntity.tell(p,"Em combate • " + (b.last+PERIOD-now+19)/20 + " s");
            return;
        }
        if (stack.is(Rig.EXTENDER.get())) {
            if (b.extensions < 6) {
                b.extensions++;
                RigSounds.play(rig,net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,.55f,1.15f);
                stack.consume(1,p);
                data.setDirty();
            }
            RigEntity.tell(p,"Reparo • " + (b.expires()-now)/20 + " s");
            return;
        }
        int count = 0;
        var it = b.missing.entrySet().iterator();
        while (it.hasNext() && count < 15) {
            var entry = it.next();
            var pos = entry.getKey();
            var state = entry.getValue();
            if (!level.hasChunkAt(pos) || Sable.HELPER.getContaining(level,pos) != ship || !level.mayInteract(p,pos)) continue;
            if (!level.isEmptyBlock(pos)) { it.remove(); continue; }
            var cost = new ItemStack(state.getBlock());
            int slot = p.getInventory().findSlotMatchingItem(cost);
            if (!safe(state) || cost.isEmpty() || slot < 0 && !p.isCreative() || !p.mayUseItemAt(pos,Direction.UP,cost)
                    || !level.isUnobstructed(state,pos,net.minecraft.world.phys.shapes.CollisionContext.empty())) continue;
            if (level.setBlockAndUpdate(pos,state)) {
                if (!p.isCreative()) p.getInventory().removeItem(slot,1);
                it.remove();
                count++;
            }
        }
        data.setDirty();
        if(count>0) RigSounds.play(rig,net.minecraft.sounds.SoundEvents.WOOD_PLACE,.86f,.72f);
        RigEntity.tell(p,"Reconstruídos " + count + " • pendentes " + b.missing.size());
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        battles.forEach((id,b) -> {
            CompoundTag t = new CompoundTag();
            t.putUUID("Ship",id);
            t.putLong("Last",b.last);
            t.putLong("Rival",b.rival);
            t.putInt("Extensions",b.extensions);
            ListTag blocks = new ListTag();
            b.missing.forEach((pos,s) -> {
                var block = NbtUtils.writeBlockState(s);
                block.putLong("Pos",pos.asLong());
                blocks.add(block);
            });
            t.put("Blocks",blocks);
            list.add(t);
        });
        tag.put("Battles",list);
        return tag;
    }

    private static NavalCombat read(CompoundTag tag, HolderLookup.Provider lookup) {
        var data = new NavalCombat();
        for (Tag entry : tag.getList("Battles",10)) {
            var t = (CompoundTag)entry;
            var b = new Battle();
            b.last = t.getLong("Last");
            b.rival = t.contains("Rival") ? t.getLong("Rival") : b.last;
            b.extensions = Math.clamp(t.getInt("Extensions"),0,6);
            for (Tag block : t.getList("Blocks",10)) {
                CompoundTag s = (CompoundTag)block;
                var state = NbtUtils.readBlockState(lookup.lookupOrThrow(Registries.BLOCK),s);
                if (safe(state)) b.missing.put(BlockPos.of(s.getLong("Pos")),state);
            }
            data.battles.put(t.getUUID("Ship"),b);
        }
        return data;
    }
}
