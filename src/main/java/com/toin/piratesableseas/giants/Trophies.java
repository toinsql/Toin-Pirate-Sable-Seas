package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.registry.ModItems;
import java.util.*;
import java.util.function.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.registries.DeferredItem;

/** One thing worth having from each of the big ones. Every power runs on the server and says what it does with light and sound. */
public final class Trophies {
    /** True when it did something, which starts the cooldown. */
    public interface Power { boolean use(ServerLevel level,ServerPlayer p,ItemStack stack); }
    public interface Habit { void tick(ServerLevel level,ServerPlayer p,boolean held); }
    /** Something that goes on for a while. Returns false when it is over. */
    private interface Spell { boolean tick(ServerLevel level,int age); }
    private record Going(ServerLevel level,Spell spell,int[] age) {}
    private static final List<Going> GOING=new ArrayList<>();
    private static final Map<UUID,Integer> LANDING=new HashMap<>();

    public static final DeferredItem<Item>
            LANTERN=trophy("boiuna_lantern",Rarity.RARE,400,Trophies::hypnotise,null),
            RING=trophy("norato_ring",Rarity.EPIC,0,null,Trophies::river),
            GRAPPLE=trophy("kraken_grapple",Rarity.RARE,30,Trophies::grapple,null),
            CONCH=trophy("hermit_conch",Rarity.RARE,700,Trophies::dome,null),
            LADLE=trophy("umibozu_ladle",Rarity.RARE,200,Trophies::bail,null),
            HARPOON=trophy("storm_harpoon",Rarity.EPIC,160,Trophies::storm,null),
            LURE=trophy("abyss_lure",Rarity.EPIC,6000,Trophies::call,(l,p,held)->{ if(held) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,260,0,true,false)); }),
            HEART=trophy("maelstrom_heart",Rarity.EPIC,500,Trophies::whirl,null),
            SHARD=trophy("moon_shard",Rarity.EPIC,900,Trophies::moon,null),
            MASK=trophy("carranca_mask",Rarity.EPIC,500,Trophies::scowl,(l,p,held)->ward(p)),
            VEIL=trophy("veil_cape",Rarity.RARE,140,Trophies::leap,null),
            CHART=trophy("star_chart",Rarity.RARE,300,Trophies::chart,null),
            BLADDER=trophy("puffer_bladder",Rarity.UNCOMMON,260,Trophies::inflate,null),
            BAIT=trophy("giant_bait",Rarity.UNCOMMON,200,Trophies::bait,null),
            AMBERGRIS=trophy("ambergris",Rarity.RARE,200,Trophies::incense,null);
    public static final DeferredItem<Item> CLUB=GiantItems.add(ModItems.ITEMS.register("thunder_club",()->new Weapon(6,-3.1f,120,Trophies::thunder,false))),
            MAW=GiantItems.add(ModItems.ITEMS.register("maw_blade",()->new Weapon(5,-2.3f,0,null,true)));
    private Trophies() {}
    static void init() {}
    private static DeferredItem<Item> trophy(String name,Rarity rare,int cooldown,Power power,Habit habit) {
        boolean spent=name.equals("giant_bait") || name.equals("ambergris");
        return GiantItems.add(ModItems.ITEMS.register(name,()->new Trophy(new Item.Properties().stacksTo(spent?16:1).rarity(rare).fireResistant(),cooldown,power,habit,spent)));
    }

    /** An item with one power on the right click and maybe a habit while carried. */
    private static final class Trophy extends Item {
        private final int cooldown;
        private final Power power;
        private final Habit habit;
        private final boolean spent;
        Trophy(Properties p,int cooldown,Power power,Habit habit,boolean spent) { super(p); this.cooldown=cooldown; this.power=power; this.habit=habit; this.spent=spent; }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) { return fire(this,power,cooldown,spent,level,p,hand); }
        @Override public void inventoryTick(ItemStack stack,Level level,Entity e,int slot,boolean selected) {
            if(habit!=null && e instanceof ServerPlayer p && p.tickCount%20==0) habit.tick(p.serverLevel(),p,selected || p.getOffhandItem()==stack);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,List<Component> out,TooltipFlag flag) { tip(this,out); }
        @Override public boolean isFoil(ItemStack stack) { return !spent; }
    }
    private static final class Weapon extends SwordItem {
        private final int cooldown;
        private final Power power;
        private final boolean thirsty;
        Weapon(int damage,float speed,int cooldown,Power power,boolean thirsty) {
            super(Tiers.NETHERITE,new Item.Properties().rarity(Rarity.EPIC).fireResistant().attributes(SwordItem.createAttributes(Tiers.NETHERITE,damage,speed)));
            this.cooldown=cooldown; this.power=power; this.thirsty=thirsty;
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand) { return power==null?super.use(level,p,hand):fire(this,power,cooldown,false,level,p,hand); }
        @Override public boolean hurtEnemy(ItemStack stack,LivingEntity to,LivingEntity by) {
            if(thirsty && by.level() instanceof ServerLevel level && by.getHealth()<by.getMaxHealth()) {
                by.heal(2.5f);
                Fx.send(level,Fx.Kind.BEAM,to.getBoundingBox().getCenter(),by.getEyePosition().subtract(to.getBoundingBox().getCenter()).scale(.8),.18,0xd0283a,8);
            }
            return super.hurtEnemy(stack,to,by);
        }
        @Override public void appendHoverText(ItemStack stack,TooltipContext c,List<Component> out,TooltipFlag flag) { tip(this,out); }
    }
    private static void tip(Item item,List<Component> out) { out.add(Component.translatable(item.getDescriptionId()+".tip").withStyle(ChatFormatting.GRAY)); }
    private static InteractionResultHolder<ItemStack> fire(Item item,Power power,int cooldown,boolean spent,Level level,Player p,InteractionHand hand) {
        var stack=p.getItemInHand(hand);
        if(power==null) return InteractionResultHolder.pass(stack);
        if(p instanceof ServerPlayer q) {
            if(!power.use(q.serverLevel(),q,stack)) return InteractionResultHolder.fail(stack);
            if(!p.isCreative() || spent) p.getCooldowns().addCooldown(item,p.isCreative()?20:cooldown);
            if(spent) stack.consume(1,p);
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    static void tick(ServerLevel level) {
        if(level.dimension()==Level.OVERWORLD) LANDING.entrySet().removeIf(e->{ if(level.getServer().getPlayerList().getPlayer(e.getKey()) instanceof ServerPlayer p) p.resetFallDistance(); return e.setValue(e.getValue()-1)<0; });
        for(var it=new ArrayList<>(GOING).iterator();it.hasNext();) {
            var g=it.next();
            if(g.level==level && !g.spell.tick(level,g.age[0]++)) GOING.remove(g);
        }
    }
    static void forget() { GOING.clear(); LANDING.clear(); }
    private static void go(ServerLevel level,Spell s) { GOING.add(new Going(level,s,new int[1])); }

    // ------------------------------------------------------------ helpers
    private static Vec3 sight(ServerLevel level,ServerPlayer p,double reach) {
        var a=p.getEyePosition();
        var b=a.add(p.getLookAngle().scale(reach));
        var hit=level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var end=hit.getType()==HitResult.Type.MISS?b:dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,hit.getLocation());
        var body=Strike.first(level,a,end);
        return body==null?end:body.getValue().at();
    }
    private static boolean foe(LivingEntity e,Player p) { return e!=p && e.isAlive() && !(e instanceof Player q && (q.isCreative() || q.isSpectator() || !p.canHarmPlayer(q))) && !(e instanceof TamableAnimal t && t.isOwnedBy(p)) && !e.isAlliedTo(p); }
    private static List<LivingEntity> foes(ServerLevel level,Vec3 at,double r,Player p) { return level.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(r),e->!(e instanceof Giant) && foe(e,p) && e.getBoundingBox().getCenter().distanceTo(at)<r); }
    private static void giants(ServerLevel level,Vec3 at,double r,Consumer<Giant> what) { for(var g:Giants.in(level)) if(!g.carcass() && g.solid!=null && g.solid.touches(at.x-r,at.y-r,at.z-r,at.x+r,at.y+r,at.z+r)) what.accept(g); }

    // ------------------------------------------------------------ powers
    private static boolean hypnotise(ServerLevel level,ServerPlayer p,ItemStack s) {
        GiantSounds.play(level,p.position(),GiantSounds.HUM,2,1);
        Fx.send(level,Fx.Kind.SHOCK,p.getEyePosition(),Vec3.ZERO,16,0xffc65a,24);
        for(var e:foes(level,p.position(),16,p)) {
            var to=e.getEyePosition().subtract(p.getEyePosition()).normalize();
            if(to.dot(p.getLookAngle())<.3) continue;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,160,5));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,160,2));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING,160));
            if(e instanceof Mob m) { m.setTarget(null); m.getNavigation().stop(); m.lookAt(p,180,90); }
        }
        return true;
    }
    private static void river(ServerLevel level,ServerPlayer p,boolean held) {
        if(!p.isInWater()) return;
        p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING,60,0,true,false));
        p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE,60,0,true,false));
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,260,0,true,false));
    }
    private static boolean grapple(ServerLevel level,ServerPlayer p,ItemStack s) {
        var at=sight(level,p,48);
        var way=at.subtract(p.getEyePosition());
        double d=way.length();
        if(d>47 || d<2) return false;
        GiantSounds.play(level,p.position(),GiantSounds.SQUISH,1.4f,.7f);
        Fx.send(level,Fx.Kind.BEAM,p.getEyePosition().add(0,-.4,0),way,.35,0x8a1f3a,16);
        go(level,(l,age)->{
            if(!p.isAlive() || p.level()!=l || p.isShiftKeyDown()) return false;
            var left=at.subtract(p.position().add(0,.6,0));
            p.resetFallDistance();
            if(left.length()<2.2 || age>40) { p.setDeltaMovement(p.getDeltaMovement().scale(.35).add(0,.42,0)); p.hurtMarked=true; land(p,60); return false; }
            p.setDeltaMovement(p.getDeltaMovement().scale(.55).add(left.normalize().scale(.62)));
            p.hurtMarked=true;
            return true;
        });
        return true;
    }
    private static void land(ServerPlayer p,int ticks) { LANDING.merge(p.getUUID(),ticks,Math::max); }
    private static boolean thunder(ServerLevel level,ServerPlayer p,ItemStack s) {
        var at=sight(level,p,7);
        boolean wet=p.isInWaterOrRain() || !level.getFluidState(BlockPos.containing(at)).isEmpty();
        float hurt=wet?26:15;
        p.swing(InteractionHand.MAIN_HAND,true);
        GiantSounds.play(level,at,GiantSounds.BOOM,2.6f,1.3f);
        GiantSounds.play(level,at,GiantSounds.CRACK,2,1.4f);
        Fx.send(level,Fx.Kind.SHOCK,at,Vec3.ZERO,wet?9:6,0xcdf6ff,12);
        Fx.send(level,Fx.Kind.BEAM,p.getEyePosition().add(0,-.4,0),at.subtract(p.getEyePosition()),.5,0xbdf2ff,6);
        Fx.send(level,Fx.Kind.SHAKE,at,.5);
        for(var e:foes(level,at,4.5,p)) { e.hurt(level.damageSources().playerAttack(p),hurt); Giant.fling(e,e.position().subtract(p.position()).normalize(),1.6); }
        giants(level,at,1.5,g->Strike.hit(g,at,level.damageSources().playerAttack(p),hurt*1.6f));
        return true;
    }
    private static boolean dome(ServerLevel level,ServerPlayer p,ItemStack s) {
        GiantSounds.play(level,p.position(),GiantSounds.BELL,2.4f,.7f);
        go(level,(l,age)->{
            if(!p.isAlive() || p.level()!=l || age>200) return false;
            var c=p.position().add(0,1,0);
            if(age%8==0) Fx.send(l,Fx.Kind.SHOCK,c,Vec3.ZERO,6.4,0xffd9a0,14);
            for(var e:l.getEntitiesOfClass(Projectile.class,new AABB(c,c).inflate(7.5),e->e.getOwner()!=p && e.getDeltaMovement().dot(c.subtract(e.position()))>0)) {
                e.setDeltaMovement(e.getDeltaMovement().scale(-.7)); e.hurtMarked=true; e.setOwner(p);
                Fx.send(l,Fx.Kind.SPARKS,e.position(),Vec3.ZERO,.8,0xffd9a0,12);
            }
            for(var e:foes(l,c,5.4,p)) Giant.fling(e,e.position().subtract(c).multiply(1,0,1).normalize(),.55);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,10,1,true,false));
            return true;
        });
        return true;
    }
    /** The ladle without a bottom takes out what the monk poured in. */
    private static boolean bail(ServerLevel level,ServerPlayer p,ItemStack s) {
        var ship=Ships.under(p);
        if(ship!=null) {
            var hold=ShipFloodManager.status(level,ship.getUniqueId().toString());
            if(hold==null || hold.volume()<.05) return false;
            go(level,(l,age)->{
                if(ship.isRemoved() || age>100) return false;
                var now=ShipFloodManager.status(l,ship.getUniqueId().toString());
                if(now==null || now.volume()<.05) return false;
                double out=Math.max(.6,now.volume()/25.);
                for(int i=0;i<now.interiorCells() && out>0;i++) out-=ShipFloodManager.drain(l,ship.getUniqueId().toString(),i,(float)Math.min(1,out));
                if(age%5==0) { var c=p.position(); Fx.send(l,Fx.Kind.SPRAY,c.add(0,1.2,0),p.getLookAngle().add(0,.5,0),1.4,0xffffff,18); GiantSounds.play(l,c,GiantSounds.SPLASH,1,1.5f); }
                return true;
            });
            return true;
        }
        // On dry land it is just a very thirsty ladle.
        var at=BlockPos.containing(sight(level,p,6).add(p.getLookAngle().scale(.3)));
        int n=0;
        for(var q:BlockPos.betweenClosed(at.offset(-3,-3,-3),at.offset(3,3,3))) if(level.getBlockState(q).is(net.minecraft.world.level.block.Blocks.WATER) && q.getY()>level.getSeaLevel() && level.mayInteract(p,q)) { level.setBlock(q,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),3); n++; }
        if(n>0) GiantSounds.play(level,p.position(),GiantSounds.GULP,1,1.6f);
        return n>0;
    }
    private static boolean storm(ServerLevel level,ServerPlayer p,ItemStack s) {
        var at=sight(level,p,70);
        p.swing(InteractionHand.MAIN_HAND,true);
        bolt(level,at,p,18);
        for(int i=0;i<2;i++) { int k=i; go(level,(l,age)->{ if(age<8+k*7) return true; bolt(l,at.add((l.random.nextDouble()-.5)*6,0,(l.random.nextDouble()-.5)*6),p,10); return false; }); }
        return true;
    }
    static void bolt(ServerLevel level,Vec3 at,ServerPlayer p,float hurt) {
        var top=at.add(level.random.nextGaussian()*8,46,level.random.nextGaussian()*8);
        Fx.send(level,Fx.Kind.BOLT,top,at.subtract(top),1.1,0xbfe4ff,9);
        Fx.send(level,Fx.Kind.FLASH,at,Vec3.ZERO,.35,0xe0f4ff,6);
        Fx.send(level,Fx.Kind.SHOCK,at,Vec3.ZERO,6,0xbfe4ff,10);
        GiantSounds.play(level,at,GiantSounds.ZAP,5,1);
        var by=p==null?level.damageSources().lightningBolt():level.damageSources().source(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT,p);
        for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(4),e->!(e instanceof Giant) && e!=p && e.isAlive())) e.hurt(by,hurt);
        giants(level,at,3,g->Strike.hit(g,at,by,hurt*1.8f));
    }
    private static boolean open(ServerLevel level,Player p) {
        if(level.dimension()==Level.OVERWORLD && Waters.depth(level,p.getX(),p.getZ())>=14) return true;
        p.displayClientMessage(Component.translatable("message.sableseas.lure.shallow"),true);
        return false;
    }
    private static boolean call(ServerLevel level,ServerPlayer p,ItemStack s) { return summon(level,p,true); }
    private static boolean bait(ServerLevel level,ServerPlayer p,ItemStack s) { return summon(level,p,false); }
    /** Whatever is out there comes to see. */
    private static boolean summon(ServerLevel level,ServerPlayer p,boolean monster) {
        if(!open(level,p)) return false;
        var g=Giants.summon(level,p,monster);
        if(g==null) { p.displayClientMessage(Component.translatable("message.sableseas.lure.shallow"),true); return false; }
        var at=p.position().add(p.getLookAngle().multiply(1,0,1).normalize().scale(9));
        var sea=new Vec3(at.x,Waters.surface(level,at.x,at.z),at.z);
        Fx.send(level,Fx.Kind.GLOW,sea.add(0,-2,0),Vec3.ZERO,6,monster?0x9adfff:0xffe2a0,120);
        Fx.send(level,Fx.Kind.RING,sea,Vec3.ZERO,60,monster?0x9adfff:0xffffff,80);
        GiantSounds.play(level,sea,monster?GiantSounds.HUM:GiantSounds.SPLASH,4,.6f);
        p.displayClientMessage(Component.translatable(monster?"message.sableseas.lure.monster":"message.sableseas.lure.animal"),true);
        return true;
    }
    private static boolean whirl(ServerLevel level,ServerPlayer p,ItemStack s) {
        var hit=sight(level,p,32);
        var at=Waters.depth(level,hit.x,hit.z)>2 && level.dimension()==Level.OVERWORLD?new Vec3(hit.x,Waters.surface(level,hit.x,hit.z),hit.z):hit;
        go(level,(l,age)->{
            if(age>200) return false;
            if(age%10==0) Fx.send(l,Fx.Kind.RING,at,Vec3.ZERO,14-(age/10%3)*3,0xbfefff,20);
            // The hole in the middle keeps pulling the sea in.
            if(age%8==0) com.toin.piratesableseas.api.water.SeaWater.splash(l,at,5,1.3);
            if(age%4==0) { double a=age*.5; Fx.send(l,Fx.Kind.SPRAY,at.add(Math.cos(a)*7,.4,Math.sin(a)*7),new Vec3(-Math.sin(a),.35,Math.cos(a)).scale(.5),1.6,0xffffff,14); }
            if(age%40==0) GiantSounds.play(l,at,GiantSounds.DRONE,3,1.1f);
            for(var e:foes(l,at,14,p)) {
                var d=at.subtract(e.position());
                double r=Math.max(1,Math.hypot(d.x,d.z));
                e.setDeltaMovement(e.getDeltaMovement().scale(.86).add((d.x/r)*.10-(d.z/r)*.13,r<3?-.09:.01,(d.z/r)*.10+(d.x/r)*.13));
                e.hurtMarked=true;
                if(age%20==0 && r<5) e.hurt(l.damageSources().playerAttack(p),7);
            }
            if(age%20==0) giants(l,at,8,g->Strike.hit(g,at,l.damageSources().playerAttack(p),9));
            return true;
        });
        return true;
    }
    private static boolean moon(ServerLevel level,ServerPlayer p,ItemStack s) {
        for(var q:level.players()) if(q.distanceToSqr(p)<12*12) {
            q.addEffect(new MobEffectInstance(MobEffects.JUMP,500,3));
            q.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,560));
            q.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,500,1));
            if(level.isNight()) q.addEffect(new MobEffectInstance(MobEffects.REGENERATION,300,1));
        }
        Fx.send(level,Fx.Kind.JET,p.position().add(0,40,0),new Vec3(0,-40,0),2.4,0xe8f0ff,40);
        Fx.send(level,Fx.Kind.GLOW,p.position().add(0,1,0),Vec3.ZERO,5,0xdfe8ff,50);
        GiantSounds.play(level,p.position(),GiantSounds.CHIME,3,.6f);
        return true;
    }
    /** The figurehead's face: whatever means harm loses its nerve. */
    private static boolean scowl(ServerLevel level,ServerPlayer p,ItemStack s) {
        GiantSounds.play(level,p.position(),GiantSounds.ROAR,3,1.2f);
        Fx.send(level,Fx.Kind.SHOCK,p.getEyePosition(),Vec3.ZERO,22,0xff5a3a,22);
        Fx.send(level,Fx.Kind.SHAKE,p.position(),.7);
        for(var e:foes(level,p.position(),20,p)) if(e instanceof Enemy || e instanceof Mob m && m.getTarget()==p) {
            var away=e.position().subtract(p.position()).multiply(1,0,1).normalize();
            Giant.fling(e,away.add(0,.25,0),1.1);
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,240,1));
            if(e instanceof PathfinderMob m) { m.setTarget(null); m.getNavigation().moveTo(e.getX()+away.x*24,e.getY(),e.getZ()+away.z*24,1.5); }
        }
        return true;
    }
    private static void ward(ServerPlayer p) {
        // One ill at a time, and never what the player drank on purpose.
        if(p.tickCount%60!=0) return;
        for(var e:List.copyOf(p.getActiveEffects())) if(e.getEffect().value().getCategory()==MobEffectCategory.HARMFUL && e.getDuration()>20) { p.removeEffect(e.getEffect()); return; }
    }
    private static boolean leap(ServerLevel level,ServerPlayer p,ItemStack s) {
        var look=p.getLookAngle();
        p.setDeltaMovement(look.x*1.15,Math.max(.95,look.y*1.4),look.z*1.15);
        p.hurtMarked=true;
        GiantSounds.play(level,p.position(),GiantSounds.WIND,1.6f,1.5f);
        go(level,(l,age)->{
            if(!p.isAlive() || p.level()!=l || age>120 || age>6 && (p.onGround() || p.isInWater())) return false;
            p.resetFallDistance();
            if(age>10) {
                // Glides where the rider looks, and never drops like a stone.
                var v=p.getDeltaMovement();
                var a=p.getLookAngle();
                p.setDeltaMovement(v.x*.9+a.x*.085,Math.max(v.y,-.16),v.z*.9+a.z*.085);
                p.hurtMarked=true;
            }
            if(age%4==0) Fx.send(l,Fx.Kind.SPARKS,p.position(),Vec3.ZERO,.6,0xb8a0ff,12);
            return true;
        });
        land(p,140);
        return true;
    }
    private static boolean chart(ServerLevel level,ServerPlayer p,ItemStack s) {
        var found=level.findNearestMapStructure(StructureTags.DOLPHIN_LOCATED,p.blockPosition(),12,false);
        if(found==null) { p.displayClientMessage(Component.translatable("message.sableseas.tubarao.nothing"),true); return true; }
        var way=new Vec3(found.getX()-p.getX(),0,found.getZ()-p.getZ());
        p.displayClientMessage(Component.translatable("message.sableseas.chart",(int)way.length()),true);
        stars(level,p.getEyePosition().add(0,1.5,0),way.normalize());
        GiantSounds.play(level,p.position(),GiantSounds.CHIME,1.6f,1);
        return true;
    }
    /** A small constellation that ends where it points. */
    public static void stars(ServerLevel level,Vec3 from,Vec3 way) {
        Vec3 last=null;
        for(int i=0;i<7;i++) {
            var a=from.add(way.scale(1+i*2.4)).add(-way.z*Math.sin(i*2.1)*1.1,Math.sin(i*1.4)*.7,way.x*Math.sin(i*2.1)*1.1);
            Fx.send(level,Fx.Kind.GLOW,a,Vec3.ZERO,.5,0xbfe0ff,150);
            if(last!=null) Fx.send(level,Fx.Kind.BEAM,last,a.subtract(last),.05,0x9fd0ff,150);
            last=a;
        }
    }
    private static boolean inflate(ServerLevel level,ServerPlayer p,ItemStack s) {
        GiantSounds.play(level,p.position(),GiantSounds.BREATH,2,1.7f);
        go(level,(l,age)->{
            if(!p.isAlive() || p.level()!=l || age>110) return false;
            p.resetFallDistance();
            p.setAirSupply(p.getMaxAirSupply());
            boolean under=p.isUnderWater();
            if(age<60 || under) { p.setDeltaMovement(p.getDeltaMovement().x,under?.7:.36,p.getDeltaMovement().z); p.hurtMarked=true; }
            else p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,60,0,true,false));
            if(age%6==0) Fx.send(l,Fx.Kind.BUBBLES,p.position(),new Vec3(0,.1,0),.8,0xffffff,12);
            return !p.isShiftKeyDown() || age<8;
        });
        land(p,200);
        return true;
    }
    private static boolean incense(ServerLevel level,ServerPlayer p,ItemStack s) {
        var c=p.position();
        go(level,(l,age)->{
            if(age>200) return false;
            if(age%10==0) Fx.send(l,Fx.Kind.MIST,c.add(0,1,0),Vec3.ZERO,3.4,0xf4dfae,50);
            if(age%40==0) for(var q:l.players()) if(q.position().distanceTo(c)<10) { q.addEffect(new MobEffectInstance(MobEffects.REGENERATION,100,1)); q.addEffect(new MobEffectInstance(MobEffects.LUCK,1200)); }
            return true;
        });
        GiantSounds.play(level,c,GiantSounds.BREATH,1.4f,.8f);
        return true;
    }
}
