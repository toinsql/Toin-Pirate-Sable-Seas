package com.toin.piratesableseas.giants.event;

import com.toin.piratesableseas.giants.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;

/** One thing going on at sea. Runs on the server; the clients only hear its {@link SeaMood} and its effects. */
public abstract class SeaEvent {
    private static int count;
    protected final int id=++count;
    protected final ServerLevel level;
    protected final RandomSource dice;
    protected final UUID who;
    protected Vec3 centre;
    protected int t,life;
    protected double radius=110;
    protected float power=1;
    protected Vec3 way=Vec3.ZERO;
    public String name;
    private boolean over;

    protected SeaEvent(ServerLevel level,ServerPlayer p,int life) {
        this.level=level;
        this.life=life;
        dice=level.random;
        who=p.getUUID();
        centre=p.position();
    }
    /** Returns false when there is no place for it. */
    protected boolean begin() { return true; }
    protected abstract void tick();
    protected void end() {}
    protected SeaMood.Kind mood() { return SeaMood.Kind.NONE; }

    public Vec3 centre() { return centre; }
    public int age() { return t; }
    public void stop() { life=Math.min(life,t); }
    boolean step() {
        if(over) return false;
        tick();
        if(++t>=life) { finish(); return false; }
        if(t%20==1) tell(life-t);
        return true;
    }
    void finish() {
        if(over) return;
        over=true;
        end();
        tell(0);
    }
    private void tell(int left) {
        if(mood()!=SeaMood.Kind.NONE) PacketDistributor.sendToPlayersNear(level,null,centre.x,centre.y,centre.z,radius+260,new SeaMood(id,mood(),centre,(float)radius,left,power,way));
    }

    // ------------------------------------------------------------ shared by most of them
    protected ServerPlayer target() {
        return level.getServer().getPlayerList().getPlayer(who) instanceof ServerPlayer p && p.level()==level && p.isAlive()?p:null;
    }
    /** The middle drifts after whoever it is about. */
    protected void follow(double most) {
        var p=target();
        if(p==null) return;
        var d=p.position().subtract(centre);
        double l=d.length();
        if(l>1) centre=centre.add(d.scale(Math.min(1,most/l)));
    }
    protected double sea(double x,double z) { return Waters.surface(level,x,z); }
    protected Vec3 on(double x,double z) { return new Vec3(x,sea(x,z),z); }
    protected List<ServerPlayer> crowd() {
        var out=new ArrayList<ServerPlayer>();
        for(var p:level.players()) if(!p.isSpectator() && Math.hypot(p.getX()-centre.x,p.getZ()-centre.z)<radius && Math.abs(p.getY()-level.getSeaLevel())<70) out.add(p);
        return out;
    }
    protected static boolean fair(Entity e) { return !(e instanceof Giant) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())); }
    protected void say(String key,Object... args) { for(var p:crowd()) p.displayClientMessage(Component.translatable("message.sableseas."+key,args),true); }
    protected float force(double damage) { return (float)(damage*GiantsConfig.get(GiantsConfig.damage)); }
    protected ServerSubLevel ship() { var p=target(); return p==null?null:Ships.under(p); }
    protected List<ServerSubLevel> ships() { return Ships.near(level,new AABB(centre,centre).inflate(radius,60,radius)); }
    protected DamageSource harm() { return level.damageSources().source(SeaEvents.HARM); }
    protected void loot(String table,Vec3 at,Vec3 way,double wide) {
        var key=ResourceKey.create(Registries.LOOT_TABLE,ResourceLocation.fromNamespaceAndPath("sableseas","giants/event_"+table));
        var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,at).create(LootContextParamSets.CHEST);
        for(var stack:level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params)) {
            var item=new ItemEntity(level,at.x,at.y,at.z,stack);
            item.setDeltaMovement(way.x+dice.nextGaussian()*wide,way.y+dice.nextDouble()*wide,way.z+dice.nextGaussian()*wide);
            item.setPickUpDelay(8);
            level.addFreshEntity(item);
        }
    }
    /** Out at sea, with water under it, at some distance. Null when there is none. */
    protected Vec3 place(double near,double far,int depth) {
        for(int i=0;i<60;i++) {
            // Where the server keeps less of the sea loaded, it comes from closer by.
            if(i==24 || i==42) { near*=.72; far*=.72; }
            double a=dice.nextDouble()*Math.PI*2,d=near+dice.nextDouble()*(far-near),x=centre.x+Math.cos(a)*d,z=centre.z+Math.sin(a)*d;
            if(level.getChunkSource().getChunkNow((int)Math.floor(x)>>4,(int)Math.floor(z)>>4)!=null && Waters.depth(level,x,z)>=depth) return on(x,z);
        }
        return null;
    }
}
