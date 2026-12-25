package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.giants.Giant;
import com.toin.piratesableseas.giants.event.SeaEvents;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.phys.AABB;

/** A paper with what is really going on around: ships in sight, monsters, strange weather and who is wanted. */
final class Gazette {
    private Gazette() {}

    static ItemStack print(CrewShip crew,ServerPlayer reader) {
        var level=crew.level;
        var here=reader.position();
        var lines=new ArrayList<Component>();
        var ships=new ArrayList<>(crew.fleet.ships());
        ships.removeIf(s->s==crew || s.def==null || !s.active());
        ships.sort(Comparator.comparingDouble(s->s.position().distanceToSqr(here)));
        for(var s:ships.subList(0,Math.min(4,ships.size())))
            lines.add(Component.translatable("gazette.sableseas.ship",s.name().copy().withStyle(ChatFormatting.DARK_BLUE),round(s.position().distanceTo(here)),Goods.toward(here,s.position())));
        for(var g:level.getEntitiesOfClass(Giant.class,new AABB(reader.blockPosition()).inflate(400,120,400),g->g.kind.monster() && !g.carcass()))
            if(lines.size()<7) lines.add(Component.translatable("gazette.sableseas.monster",g.getDisplayName().copy().withStyle(ChatFormatting.DARK_RED),round(g.position().distanceTo(here)),Goods.toward(here,g.position())));
        for(var other:level.players()) if(lines.size()<8 && SeaLedger.wanted(level,other))
            lines.add(Component.translatable("gazette.sableseas.wanted",other.getDisplayName()).withStyle(ChatFormatting.DARK_RED));
        for(var e:SeaEvents.in(level)) if(lines.size()<9 && e.centre()!=null)
            lines.add(Component.translatable("gazette.sableseas.event",Component.translatable("event.sableseas."+e.name),Goods.toward(here,e.centre())));
        if(lines.isEmpty()) lines.add(Component.translatable("gazette.sableseas.quiet"));
        lines.add(Component.translatable(level.isRaining() || level.isThundering()?"gazette.sableseas.storm":"gazette.sableseas.fair"));

        var pages=new ArrayList<Filterable<Component>>();
        for(int i=0;i<lines.size();i+=3) {
            var page=Component.empty();
            if(i==0) page.append(Component.translatable("gazette.sableseas.title").withStyle(ChatFormatting.BOLD)).append(Component.translatable("gazette.sableseas.intro").withStyle(ChatFormatting.ITALIC));
            for(int k=i;k<Math.min(lines.size(),i+3);k++) page.append(lines.get(k)).append("\n\n");
            pages.add(Filterable.passThrough(page));
        }
        var book=new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,new WrittenBookContent(Filterable.passThrough(""),"",0,pages,true));
        book.set(DataComponents.ITEM_NAME,Component.translatable("item.sableseas.gazette"));
        return book;
    }
    private static int round(double far) { return (int)Math.max(10,Math.round(far/10)*10); }
}
