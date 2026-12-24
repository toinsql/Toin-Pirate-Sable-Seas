package com.toin.piratesableseas.giants;

import com.toin.piratesableseas.registry.ModEntities;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/**
 * One species. weight: how often it turns up by itself. depth: blocks of water it needs. health counts before armour and
 * weak spots. meat and bone: handfuls in each cut of the carcass.
 */
public record Kind(String name,boolean monster,double health,double weight,int depth,double room,int meat,int bone,Supplier<? extends EntityType<? extends Giant>> type) {
    private static final Map<String,Kind> ALL=new LinkedHashMap<>();
    public interface Maker { Giant make(EntityType<? extends Giant> type,Level level,Kind kind); }

    public static Kind of(String name,boolean monster,double health,double weight,int depth,double room,int meat,int bone,Maker maker) {
        var self=new Kind[1];
        var type=ModEntities.ENTITIES.register(name,()->EntityType.Builder.<Giant>of((t,l)->maker.make(t,l,self[0]),MobCategory.MISC)
                .sized(6,4).fireImmune().clientTrackingRange(16).updateInterval(1).build("sableseas:"+name));
        self[0]=new Kind(name,monster,health,weight,depth,room,meat,bone,type);
        ALL.put(name,self[0]);
        return self[0];
    }
    /** Some only come with their weather. */
    public double mood(Level level) {
        return switch(name) {
            case "raijura" -> level.isThundering()?6:0;
            case "breu","candeeiro" -> level.isNight()?1.6:.1;
            case "comelua" -> level.isNight()?1:0;
            case "medusa" -> level.isNight()?2:.6;
            default -> 1;
        };
    }
    public static Collection<Kind> all() { return ALL.values(); }
    public static Kind get(String name) { return ALL.get(name); }
}
