package com.toin.piratesableseas.giants;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.context.CommandContext;
import com.toin.piratesableseas.giants.body.Rig;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /sableseas giant ... joins the mod's existing command. */
final class GiantCommand {
    private GiantCommand() {}
    static void register(RegisterCommandsEvent event) {
        var giant=Commands.literal("giant").requires(s->s.hasPermission(2));
        giant.then(Commands.literal("spawn").then(Commands.argument("name",StringArgumentType.word())
                .suggests((c,b)->SharedSuggestionProvider.suggest(Kind.all().stream().map(Kind::name),b))
                .executes(c->spawn(c,60)).then(Commands.argument("distance",DoubleArgumentType.doubleArg(0,300)).executes(c->spawn(c,DoubleArgumentType.getDouble(c,"distance"))))));
        giant.then(Commands.literal("act").then(Commands.argument("number",IntegerArgumentType.integer(0,30)).executes(c->near(c,g->{
            g.act(IntegerArgumentType.getInteger(c,"number"));
            return say("act",g.getDisplayName(),IntegerArgumentType.getInteger(c,"number"));
        }))));
        giant.then(Commands.literal("fell").executes(c->near(c,g->{ g.setHealth(.5f); g.die(g.damageSources().generic()); return say("fell",g.getDisplayName()); })));
        giant.then(Commands.literal("remove").executes(c->near(c,g->{ g.discard(); return say("remove",g.getDisplayName()); })));
        giant.then(Commands.literal("info").executes(c->{
            var all=Giants.in(c.getSource().getLevel());
            for(var g:all) c.getSource().sendSuccess(()->say("info",g.getDisplayName(),Math.round(g.getHealth()),Math.round(g.getMaxHealth()),g.act(),g.phase(),
                    (int)Math.sqrt(g.distanceToSqr(c.getSource().getPosition())),g.blockPosition().toShortString()),false);
            c.getSource().sendSuccess(()->say("cost",all.size(),Math.round(Giants.cost)),false);
            return all.size();
        }));
        event.getDispatcher().register(Commands.literal("sableseas").then(giant));
    }
    static Component say(String key,Object... args) { return Component.translatable("commands.sableseas.giant."+key,args); }

    private static int spawn(CommandContext<CommandSourceStack> c,double distance) {
        var source=c.getSource();
        var kind=Kind.get(StringArgumentType.getString(c,"name"));
        if(kind==null) { source.sendFailure(say("unknown",StringArgumentType.getString(c,"name"))); return 0; }
        float look=source.getRotation().y;
        for(int pass=0;pass<2;pass++) for(int i=0;i<24;i++) {
            double a=Math.toRadians(look+(i%2==0?1:-1)*((i+1)/2)*15);
            var at=source.getPosition().add(-Math.sin(a)*distance,0,Math.cos(a)*distance);
            if(pass==0 && !Waters.room(source.getLevel(),at.x,at.z,kind.room(),kind.depth())) continue;
            // The second time around, shallow water will do.
            if(pass==1 && Waters.depth(source.getLevel(),at.x,at.z)<8) continue;
            var g=Giants.spawn(source.getLevel(),kind,at,Rig.wrap(look+90),true);
            if(g==null) continue;
            source.sendSuccess(()->say("spawned",g.getDisplayName(),(int)distance),true);
            return 1;
        }
        source.sendFailure(say("no_water"));
        return 0;
    }
    private interface Deed { Component on(Giant g); }
    private static int near(CommandContext<CommandSourceStack> c,Deed deed) {
        var g=Giants.in(c.getSource().getLevel()).stream().min(Comparator.comparingDouble(x->x.distanceToSqr(c.getSource().getPosition()))).orElse(null);
        if(g==null) { c.getSource().sendFailure(say("none")); return 0; }
        var text=deed.on(g);
        c.getSource().sendSuccess(()->text,true);
        return 1;
    }
}
