package com.toin.calmaria;

import com.mojang.brigadier.context.CommandContext;
import com.toin.calmaria.api.Calmaria;
import com.toin.calmaria.rest.RestKeeper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /calmaria: quem dorme, por que não dorme, e quanto o Sable está pesando. */
final class Command {
    static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("calmaria").requires(s->s.hasPermission(2))
                .executes(Command::weight)
                .then(Commands.literal("peso").executes(Command::weight))
                .then(Commands.literal("navios").executes(Command::ships))
                .then(Commands.literal("acordar").executes(Command::wake)));
    }
    private static void say(CommandContext<CommandSourceStack> c,String line) { c.getSource().sendSuccess(()->Component.literal(line),false); }
    private static int weight(CommandContext<CommandSourceStack> c) {
        var l=c.getSource().getLevel();
        var container=SubLevelContainer.getContainer(l);
        int all=container==null?0:container.getAllSubLevels().size(),asleep=RestKeeper.of(l).resting();
        say(c,"Calmaria • "+all+" navios neste mundo, "+asleep+" dormindo");
        say(c,"Milissegundos por tick no último minuto: normal, ruim e pior");
        for(var p:List.of(Meter.Phase.SHIPS,Meter.Phase.PHYSICS,Meter.Phase.NATIVE_TICK,Meter.Phase.NATIVE_STEP,Meter.Phase.WATER,Meter.Phase.SECTIONS,Meter.Phase.TRACKING,Meter.Phase.REST,Meter.Phase.SAVE)) {
            var r=Meter.read(p,1200);
            if(r[2]>=.005) say(c,String.format(Locale.ROOT,"  %s: %.2f / %.2f / %.2f",p.label,r[0],r[1],r[2]));
        }
        return all;
    }
    private static int ships(CommandContext<CommandSourceStack> c) {
        var lines=RestKeeper.of(c.getSource().getLevel()).report();
        if(lines.isEmpty()) say(c,"Nenhum navio carregado neste mundo");
        for(var line:lines) say(c,line);
        return lines.size();
    }
    private static int wake(CommandContext<CommandSourceStack> c) {
        var container=SubLevelContainer.getContainer(c.getSource().getLevel());
        if(container==null) return 0;
        for(var ship:List.copyOf(container.getAllSubLevels())) Calmaria.keepAwake(ship,1200);
        say(c,"Todos os navios deste mundo ficam acordados por um minuto");
        return container.getAllSubLevels().size();
    }
    private Command() {}
}
