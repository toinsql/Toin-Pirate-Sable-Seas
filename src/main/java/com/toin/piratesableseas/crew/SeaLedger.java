package com.toin.piratesableseas.crew;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** What the sea remembers: who is wanted, who had a visit, which ship was robbed and the letters on their way. */
final class SeaLedger extends SavedData {
    private static final Factory<SeaLedger> FACTORY=new Factory<>(SeaLedger::new,SeaLedger::read);
    private static final double FORGET=1200;
    record Letter(String to,String from,ItemStack item) {}
    private record Crime(double points,long time) {}
    private final Map<UUID,Crime> crimes=new HashMap<>();
    /** Game time of the last visit by kind of ship and guest, and of the last robbery by ship. */
    private final Map<String,Long> dates=new HashMap<>();
    private final List<Letter> mail=new ArrayList<>();

    static SeaLedger of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY,"sableseas_sea_ledger"); }
    private static SeaLedger read(CompoundTag tag,HolderLookup.Provider lookup) {
        var data=new SeaLedger();
        for(var each:tag.getList("Crimes",Tag.TAG_COMPOUND)) {
            var c=(CompoundTag)each;
            data.crimes.put(c.getUUID("Who"),new Crime(c.getDouble("Points"),c.getLong("Time")));
        }
        var dates=tag.getCompound("Dates");
        for(var key:dates.getAllKeys()) data.dates.put(key,dates.getLong(key));
        for(var each:tag.getList("Mail",Tag.TAG_COMPOUND)) {
            var c=(CompoundTag)each;
            ItemStack.parse(lookup,c.get("Item")).ifPresent(item->data.mail.add(new Letter(c.getString("To"),c.getString("From"),item)));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        var crimes=new ListTag();
        this.crimes.forEach((who,c)->{
            var t=new CompoundTag();
            t.putUUID("Who",who);
            t.putDouble("Points",c.points);
            t.putLong("Time",c.time);
            crimes.add(t);
        });
        tag.put("Crimes",crimes);
        var dates=new CompoundTag();
        this.dates.forEach(dates::putLong);
        tag.put("Dates",dates);
        var mail=new ListTag();
        for(var letter:this.mail) {
            var t=new CompoundTag();
            t.putString("To",letter.to);
            t.putString("From",letter.from);
            t.put("Item",letter.item.save(lookup));
            mail.add(t);
        }
        tag.put("Mail",mail);
        return tag;
    }

    // ------------------------------------------------------------ law
    static double points(ServerLevel level,UUID who) {
        var c=of(level).crimes.get(who);
        return c==null?0:Math.max(0,c.points-Math.max(0,level.getGameTime()-c.time)/FORGET);
    }
    static boolean wanted(ServerLevel level,Player player) {
        return CrewConfig.law.get() && !player.isCreative() && !player.isSpectator() && points(level,player.getUUID())>=CrewConfig.wanted.get();
    }
    static void crime(ServerPlayer player,double points) {
        if(!CrewConfig.law.get() || points>0 && (player.isCreative() || player.isSpectator())) return;
        var level=player.serverLevel();
        boolean before=wanted(level,player);
        var data=of(level);
        double sum=Math.clamp(points(level,player.getUUID())+points,0,60);
        if(sum==0) data.crimes.remove(player.getUUID()); else data.crimes.put(player.getUUID(),new Crime(sum,level.getGameTime()));
        data.setDirty();
        boolean after=wanted(level,player);
        if(before!=after) player.displayClientMessage(Component.translatable(after?"message.sableseas.wanted":"message.sableseas.wanted.over"),false);
    }

    // ------------------------------------------------------------ visits
    long since(String key,UUID who,long now) {
        var last=dates.get(key+"/"+who);
        return last==null || last>now?Long.MAX_VALUE:now-last;
    }
    void date(String key,UUID who,long now) {
        dates.values().removeIf(t->now-t>400_000);
        dates.put(key+"/"+who,now);
        setDirty();
    }

    // ------------------------------------------------------------ mail
    void post(String to,String from,ItemStack item) { mail.add(new Letter(to,from,item)); setDirty(); }
    boolean waiting(String name) { return mail.stream().anyMatch(l->l.to.equalsIgnoreCase(name)); }
    List<Letter> collect(String name) {
        var mine=mail.stream().filter(l->l.to.equalsIgnoreCase(name)).toList();
        if(!mine.isEmpty()) { mail.removeAll(mine); setDirty(); }
        return mine;
    }
}
