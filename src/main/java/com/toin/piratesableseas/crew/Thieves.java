package com.toin.piratesableseas.crew;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.crew.CrewPose.Act;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Comes alongside in the dark, sends a few hands over the rail, empties what it can and runs. What may be taken, and
 * what that means, is up to a {@link Robbery}: the one here goes for chests and barrels, a server can bring its own.
 */
final class Thieves implements ShipHabit {
    private static final ResourceLocation CONTAINERS=ResourceLocation.fromNamespaceAndPath("sableseas","containers");
    private static final Map<ResourceLocation,Robbery> SYSTEMS=new ConcurrentHashMap<>();
    static { SYSTEMS.put(CONTAINERS,new Containers()); }
    static void register(ResourceLocation id,Robbery robbery) { SYSTEMS.put(id,robbery); }

    /** Commands run as the thief, where the thief is, for servers that keep their robbery system in datapacks or scripts. */
    record Commands(String start,String take,String end) {
        static final Codec<Commands> CODEC=RecordCodecBuilder.create(i->i.group(
                Codec.STRING.optionalFieldOf("start","").forGetter(Commands::start),
                Codec.STRING.optionalFieldOf("take","").forGetter(Commands::take),
                Codec.STRING.optionalFieldOf("end","").forGetter(Commands::end)).apply(i,Commands::new));
    }
    record Settings(List<String> victims,int thieves,int stacks,int search,double sight,int rest,boolean night,ResourceLocation robbery,Commands commands) {
        static final MapCodec<Settings> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
                Codec.STRING.listOf().optionalFieldOf("victims",List.of("players","merchants")).forGetter(Settings::victims),
                Codec.intRange(1,16).optionalFieldOf("thieves",3).forGetter(Settings::thieves),
                Codec.intRange(0,256).optionalFieldOf("max_stacks",6).forGetter(Settings::stacks),
                Codec.intRange(5,2400).optionalFieldOf("search_ticks",70).forGetter(Settings::search),
                Codec.doubleRange(16,256).optionalFieldOf("sight",96.).forGetter(Settings::sight),
                Codec.intRange(0,1_000_000).optionalFieldOf("cooldown_ticks",9000).forGetter(Settings::rest),
                Codec.BOOL.optionalFieldOf("only_at_night",false).forGetter(Settings::night),
                ResourceLocation.CODEC.optionalFieldOf("robbery",CONTAINERS).forGetter(Settings::robbery),
                Commands.CODEC.optionalFieldOf("commands",new Commands("","","")).forGetter(Settings::commands)).apply(i,Settings::new));
    }

    /** One of the party. */
    private static final class Thief {
        final Sailor who;
        BlockPos goal;
        int progress,need;
        long set;
        boolean back,done;
        float health;
        Thief(Sailor who) { this.who=who; health=who.mob.getHealth(); }
    }
    private enum Phase { PROWL, STALK, ABOARD, RUN }

    private final CrewShip crew;
    private final Settings rules;
    private Phase phase=Phase.PROWL;
    private ServerSubLevel mark;
    private Job job;
    private long since,rest;
    private boolean clean;
    private final List<Thief> party=new ArrayList<>();
    private final Set<BlockPos> tried=new HashSet<>();

    Thieves(CrewedShip ship,Settings rules) { crew=(CrewShip)ship; this.rules=rules; }
    private Robbery system() {
        var wide=ResourceLocation.tryParse(CrewConfig.robber.get());
        var chosen=wide!=null && !CrewConfig.robber.get().isEmpty()?SYSTEMS.get(wide):null;
        return chosen!=null?chosen:SYSTEMS.getOrDefault(rules.robbery,SYSTEMS.get(CONTAINERS));
    }

    /** What the robbery system gets to see. */
    private final class Job implements Robbery.Heist {
        final ServerSubLevel victim;
        final long started=crew.level.getGameTime();
        final List<ItemStack> haul=new ArrayList<>();
        int taken;
        Job(ServerSubLevel victim) { this.victim=victim; }
        @Override public CrewedShip thieves() { return crew; }
        @Override public ServerSubLevel victim() { return victim; }
        @Override public Optional<CrewedShip> crew() { return Optional.ofNullable(crew.fleet.at(victim)); }
        @Override public List<ServerPlayer> witnesses() { return near(victim,24); }
        @Override public int taken() { return taken; }
        @Override public int limit() { return Math.min(rules.stacks,CrewConfig.stacks.get()); }
        @Override public long started() { return started; }
    }
    private List<ServerPlayer> near(ServerSubLevel ship,double far) {
        var box=ship.boundingBox();
        var around=new AABB(box.minX(),box.minY(),box.minZ(),box.maxX(),box.maxY(),box.maxZ()).inflate(far);
        return crew.level.players().stream().filter(p->!p.isSpectator() && p.isAlive() && around.contains(p.position())).toList();
    }

    @Override public boolean think(CrewedShip ship) {
        long now=crew.level.getGameTime();
        if(phase!=Phase.PROWL && (mark==null || mark.isRemoved())) { over(false); return false; }
        switch(phase) {
            case PROWL -> {
                // Home from a job that a save or a fight cut short.
                if(now%40<5) for(var s:crew.sailors) if(!s.lent && !s.bag.isEmpty() && s.ready()) {
                    var holds=Goods.holds(crew.level,crew.ship);
                    s.bag.replaceAll(stack->Goods.stow(crew.level,holds,stack));
                    s.bag.removeIf(ItemStack::isEmpty);
                    if(!s.bag.isEmpty()) s.spill(); else s.rearm();
                }
                if(now<rest || now%40>=5 || crew.troubled() || !CrewConfig.robbery.get() || rules.night && !crew.level.isNight()) return false;
                mark=prey(now);
                if(mark==null) return false;
                go(Phase.STALK,now);
            }
            case STALK -> {
                if(crew.troubled() || now-since>2600 || crew.position().distanceTo(Sailor.world(mark,middle()))>rules.sight*1.6) { rest=now+600; over(false); return false; }
                if(crew.alongside(mark,1.6)<4.2 && calm()) board(now);
            }
            case ABOARD -> {
                // With the last hand back over the rail she is off, and the loot goes below on the way.
                if(party.stream().allMatch(t->t.back && t.who.floor()==crew.ship && !t.who.flying())) crew.course(Seamanship.wrap(crew.bearing(Sailor.world(mark,middle()))+180),1,true);
                else crew.alongside(mark,1.6);
                boolean chased=crew.troubled() && !alone(),late=now-since>1500;
                if(chased && clean) { clean=false; crew.shout("caught"); }
                for(var t:List.copyOf(party)) act(t,!clean || now-since>900);
                party.removeIf(t->t.done);
                if(late) for(var t:party) { t.who.lent=false; t.who.discharge(); crew.sailors.remove(t.who); }
                if(party.isEmpty() || late) flee(now);
            }
            case RUN -> {
                var at=Sailor.world(mark,middle());
                double far=crew.position().distanceTo(at);
                if(now-since>1400 || far>rules.sight*1.8) { over(true); rest=now+rules.rest; return false; }
                if(crew.quarry!=null) return false;
                crew.course(Seamanship.wrap(crew.bearing(at)+180),1,true);
            }
        }
        return true;
    }
    private void go(Phase next,long now) { phase=next; since=now; }
    /** Their own grudges count as trouble. A victim that shoots back is part of the job. */
    private boolean alone() { return crew.quarry==null && !crew.underFire(); }
    private boolean calm() { var v=mark.latestLinearVelocity; return Math.hypot(v.x-crew.velocity().x*20,v.z-crew.velocity().z*20)<2.6; }
    private Vec3 middle() { var c=mark.getPlot().getCenterBlock(); return new Vec3(c.getX()+.5,c.getY(),c.getZ()+.5); }

    // ------------------------------------------------------------ choosing
    private ServerSubLevel prey(long now) {
        var container=SubLevelContainer.getContainer(crew.level);
        if(container==null) return null;
        ServerSubLevel best=null;
        double close=rules.sight;
        for(var each:container.getAllSubLevels()) {
            if(!(each instanceof ServerSubLevel other) || other==crew.ship || other.isRemoved()) continue;
            var box=other.boundingBox();
            double x=(box.minX()+box.maxX())*.5,z=(box.minZ()+box.maxZ())*.5,far=Math.hypot(x-crew.position().x,z-crew.position().z);
            if(far>=close || Math.max(box.maxX()-box.minX(),box.maxZ()-box.minZ())<5 || box.maxY()<crew.level.getSeaLevel() || box.minY()>crew.level.getSeaLevel()+2) continue;
            var theirs=crew.fleet.at(other);
            if(theirs!=null && (theirs.def!=null || theirs.brain!=null)) {
                if(!CrewConfig.robCrews.get() || !rules.victims.contains(theirs.faction()) || theirs.troubled()) continue;
            } else if(!rules.victims.contains("players") || theirs==null && !players(other)) continue;
            if(!crew.fleet.chart.water(x,z,crew.draft()) || other.latestLinearVelocity.length()>crew.handling().speed()*.85) continue;
            if(SeaLedger.of(crew.level).since("robbed",other.getUniqueId(),now)<CrewConfig.truce.get()*1200L) continue;
            var job=new Job(other);
            if(!system().allowed(job) || system().targets(job).isEmpty()) continue;
            best=other;
            close=far;
        }
        return best;
    }
    /** Somebody is there to notice. Creative players may be robbed too, so that builders can try it. */
    private boolean players(ServerSubLevel ship) { return !CrewConfig.witness.get() || !near(ship,24).isEmpty(); }

    // ------------------------------------------------------------ the job
    private void board(long now) {
        job=new Job(mark);
        if(!system().allowed(job) || NeoForge.EVENT_BUS.post(new HeistEvent.Start(job)).isCanceled()) { rest=now+rules.rest; over(false); return; }
        SeaLedger.of(crew.level).date("robbed",mark.getUniqueId(),now);
        tried.clear();
        party.clear();
        clean=true;
        var hands=new ArrayList<>(crew.sailors);
        hands.removeIf(s->!s.ready() || s.pinned || s.post instanceof Station.Wheel || s.role==Role.HELMSMAN || s.role==Role.CAPTAIN);
        hands.sort(Comparator.comparingInt(s->s.role==Role.SAILOR?0:s.role==Role.MARINE?1:2));
        for(var s:hands.subList(0,Math.min(hands.size(),rules.thieves))) { s.leave(); s.lent=true; party.add(new Thief(s)); }
        if(party.isEmpty()) { over(false); return; }
        go(Phase.ABOARD,now);
        crew.shout("thieves");
        run(rules.commands.start,party.getFirst().who.mob);
        for(var p:job.witnesses()) {
            p.displayClientMessage(Component.translatable("message.sableseas.crew.order.robbed").withStyle(net.minecraft.ChatFormatting.RED),false);
            crew.level.playSound(null,p.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.8f,.7f);
        }
        var others=crew.fleet.at(mark);
        if(others!=null) others.shout("robbed");
    }
    private void act(Thief t,boolean leave) {
        var s=t.who;
        if(s.mob==null || !s.mob.isAlive() || !crew.sailors.contains(s)) { t.done=true; return; }
        if(s.flying()) return;
        if(s.free()) return;
        if(s.mob.getHealth()<t.health-.1f) {
            // A blow makes them drop something and run.
            if(!s.bag.isEmpty()) drop(s,s.bag.removeLast());
            t.back=true;
        }
        t.health=s.mob.getHealth();
        if(s.floor()==crew.ship) { ashore(t,leave); return; }
        if(leave || job.taken>=job.limit() || s.bag.size()>=3) t.back=true;
        long now=crew.level.getGameTime();
        if(!t.back && t.goal==null) {
            for(var pos:system().targets(job)) {
                if(tried.contains(pos) || party.stream().anyMatch(o->pos.equals(o.goal))) continue;
                var stand=s.deck().settle(pos.getCenter());
                if(stand==null || !s.reaches(stand)) { tried.add(pos); continue; }
                t.goal=pos;
                t.progress=0;
                t.set=now;
                t.need=Math.max(5,system().effort(job,s.mob,pos,rules.search));
                break;
            }
            if(t.goal==null) t.back=true;
        }
        if(t.back) {
            if(t.goal!=null) { lid(t.goal,false); t.goal=null; }
            s.show(s.bag.isEmpty()?Act.NONE:Act.CARRY,BlockPos.ZERO);
            crew.cross(s.mob,crew.ship);
            return;
        }
        var stand=s.deck().settle(t.goal.getCenter());
        if(stand==null || now-t.set>500) { tried.add(t.goal); t.goal=null; return; }
        s.go(s.deck().point(stand));
        if(!s.at(s.deck().point(stand))) { s.show(s.bag.isEmpty()?Act.NONE:Act.CARRY,BlockPos.ZERO); return; }
        s.face(t.goal.getCenter());
        s.show(Act.LOOT,t.goal);
        if(t.progress==0) lid(t.goal,true);
        t.progress+=5;
        system().working(job,s.mob,t.goal,Math.min(1,t.progress/(double)t.need));
        if(t.progress<t.need) return;
        take(s,t.goal);
        lid(t.goal,false);
        if(system().targets(job).stream().noneMatch(t.goal::equals) || s.bag.size()>=3) tried.add(t.goal);
        t.goal=null;
    }
    private void take(Sailor s,BlockPos pos) {
        var loot=new ArrayList<ItemStack>();
        for(var stack:system().take(job,s.mob,pos)) if(!stack.isEmpty()) loot.add(stack);
        if(loot.isEmpty()) { tried.add(pos); return; }
        var event=new HeistEvent.Take(job,s.mob,pos,loot);
        if(NeoForge.EVENT_BUS.post(event).isCanceled()) {
            tried.add(pos);
            for(var stack:loot) { var left=Goods.stow(crew.level,List.of(pos),stack); if(!left.isEmpty()) drop(s,left); }
            return;
        }
        loot.removeIf(ItemStack::isEmpty);
        if(loot.isEmpty()) return;
        job.taken+=loot.size();
        for(var stack:loot) job.haul.add(stack.copy());
        s.bag.addAll(loot);
        s.carry(loot.getLast().copy());
        s.swing();
        run(rules.commands.take,s.mob);
    }
    /** Back home: into the hold with it, and over again while there is time. */
    private void ashore(Thief t,boolean leave) {
        var s=t.who;
        if(!s.bag.isEmpty()) {
            var holds=Goods.holds(crew.level,crew.ship);
            var stand=holds.isEmpty()?null:crew.deck.settle(holds.getFirst().getCenter());
            if(stand!=null) {
                s.go(crew.deck.point(stand));
                s.show(Act.CARRY,BlockPos.ZERO);
                if(!s.at(crew.deck.point(stand))) return;
                s.face(holds.getFirst().getCenter());
            }
            var loot=new ArrayList<>(s.bag);
            system().delivered(job,s.mob,loot);
            s.bag.clear();
            for(var stack:loot) { var left=Goods.stow(crew.level,holds,stack); if(!left.isEmpty()) s.bag.add(left); }
            s.rearm();
            if(!s.bag.isEmpty()) { t.done=true; s.lent=false; s.show(Act.NONE,BlockPos.ZERO); return; }
        }
        s.show(Act.NONE,BlockPos.ZERO);
        if(leave || t.back) { t.done=true; s.lent=false; return; }
        crew.cross(s.mob,mark);
    }
    private void drop(Sailor s,ItemStack stack) {
        var item=new net.minecraft.world.entity.item.ItemEntity(crew.level,s.mob.getX(),s.mob.getY()+.6,s.mob.getZ(),stack);
        item.setDefaultPickUpDelay();
        crew.level.addFreshEntity(item);
        if(s.bag.isEmpty()) s.rearm(); else s.carry(s.bag.getLast().copy());
    }
    /** The lid of a chest or the hatch of a barrel, seen and heard by whoever is awake. */
    private void lid(BlockPos pos,boolean open) {
        var state=crew.level.getBlockState(pos);
        boolean barrel=state.getBlock() instanceof net.minecraft.world.level.block.BarrelBlock;
        if(barrel) crew.level.setBlock(pos,state.setValue(net.minecraft.world.level.block.BarrelBlock.OPEN,open),3);
        else crew.level.blockEvent(pos,state.getBlock(),1,open?1:0);
        var at=Sailor.world(mark,pos.getCenter());
        crew.level.playSound(null,at.x,at.y,at.z,barrel?open?SoundEvents.BARREL_OPEN:SoundEvents.BARREL_CLOSE:open?SoundEvents.CHEST_OPEN:SoundEvents.CHEST_CLOSE,SoundSource.BLOCKS,.4f,1.1f);
    }
    private void run(String command,Mob thief) {
        if(command.isEmpty() || thief==null) return;
        var server=crew.level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(crew.level).withEntity(thief)
                .withPosition(thief.position()).withPermission(2).withSuppressedOutput(),command);
    }
    private void flee(long now) {
        party.clear();
        system().finished(job,clean);
        NeoForge.EVENT_BUS.post(new HeistEvent.End(job,clean));
        run(rules.commands.end,crew.sailors.isEmpty()?null:crew.sailors.getFirst().mob);
        if(!job.haul.isEmpty()) {
            crew.shout("away");
            int items=job.haul.stream().mapToInt(ItemStack::getCount).sum();
            var from=Sailor.world(mark,middle());
            for(var p:job.witnesses()) {
                p.displayClientMessage(Component.translatable("message.sableseas.robbed",Goods.list(job.haul)).withStyle(net.minecraft.ChatFormatting.GOLD),false);
                p.displayClientMessage(Component.translatable("message.sableseas.robbed.away",Goods.toward(from,crew.position()),items),false);
            }
        }
        go(Phase.RUN,now);
    }
    /** Done with this one, one way or the other. */
    private void over(boolean told) {
        if(phase==Phase.ABOARD && !told) {
            for(var t:party) { t.who.lent=false; t.who.show(Act.NONE,BlockPos.ZERO); }
            system().finished(job,false);
            NeoForge.EVENT_BUS.post(new HeistEvent.End(job,false));
        }
        party.clear();
        mark=null;
        job=null;
        phase=Phase.PROWL;
    }
    @Override public void end(CrewedShip ship) { if(phase!=Phase.PROWL) over(false); }
    @Override public String toString() { return phase+(job==null?"":" levaram "+job.taken+" turma "+party.stream().map(t->(t.who.visiting()?"la":"ca")+(t.back?"-volta":"")+" "+t.progress).toList()); }

    // ------------------------------------------------------------ the system that comes with the mod
    /** Chests, barrels and whatever else holds items, one stack at a time. */
    private static final class Containers implements Robbery {
        private static final TagKey<net.minecraft.world.level.block.Block> SAFE=TagKey.create(Registries.BLOCK,ResourceLocation.fromNamespaceAndPath("sableseas","thief_proof"));
        private static final TagKey<net.minecraft.world.item.Item> KEPT=TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath("sableseas","thieves_ignore"));
        @Override public List<BlockPos> targets(Heist heist) {
            var level=heist.level();
            var found=new ArrayList<BlockPos>();
            for(var pos:Goods.holds(level,heist.victim())) {
                if(level.getBlockState(pos).is(SAFE) || locked(level,pos) || slots(level,pos).isEmpty()) continue;
                found.add(pos);
            }
            Collections.shuffle(found,new Random(heist.started()));
            return found;
        }
        /** A lock set with a name or a command keeps them out as it keeps players out. */
        private static boolean locked(ServerLevel level,BlockPos pos) {
            var entity=level.getBlockEntity(pos);
            return entity instanceof net.minecraft.world.level.block.entity.BaseContainerBlockEntity && entity.saveWithoutMetadata(level.registryAccess()).contains("Lock");
        }
        private static List<Integer> slots(ServerLevel level,BlockPos pos) {
            var items=Goods.of(level,pos);
            var full=new ArrayList<Integer>();
            if(items!=null) for(int i=0;i<items.getSlots();i++) {
                var stack=items.getStackInSlot(i);
                if(!stack.isEmpty() && !stack.is(KEPT) && !items.extractItem(i,stack.getMaxStackSize(),true).isEmpty()) full.add(i);
            }
            return full;
        }
        @Override public List<ItemStack> take(Heist heist,Mob thief,BlockPos at) {
            var full=slots(heist.level(),at);
            if(full.isEmpty()) return List.of();
            var items=Goods.of(heist.level(),at);
            int slot=full.get(thief.getRandom().nextInt(full.size()));
            return List.of(items.extractItem(slot,items.getStackInSlot(slot).getMaxStackSize(),false));
        }
    }
}
