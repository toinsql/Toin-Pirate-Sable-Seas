package com.toin.piratesableseas.water;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /sableseas water ... joins the mod's existing command. */
final class WaterCommand {
    private WaterCommand() {}
    static void register(RegisterCommandsEvent event) {
        var water=Commands.literal("water").requires(s->s.hasPermission(2));
        water.then(Commands.literal("splash").executes(c->splash(c,5,3))
                .then(Commands.argument("radius",DoubleArgumentType.doubleArg(1,28)).executes(c->splash(c,number(c,"radius"),number(c,"radius")*.5))
                        .then(Commands.argument("depth",DoubleArgumentType.doubleArg(.1,7)).executes(c->splash(c,number(c,"radius"),number(c,"depth"))))));
        water.then(Commands.literal("wave").executes(c->wave(c,10,3))
                .then(Commands.argument("radius",DoubleArgumentType.doubleArg(1,28)).executes(c->wave(c,number(c,"radius"),number(c,"radius")*.3))
                        .then(Commands.argument("height",DoubleArgumentType.doubleArg(.1,7)).executes(c->wave(c,number(c,"radius"),number(c,"height"))))));
        water.then(Commands.literal("info").executes(c->{
            int n=LiveWater.tiles(c.getSource().getLevel());
            c.getSource().sendSuccess(()->Component.translatable("commands.sableseas.water.info",n,n*256,Math.round(LiveWater.cost),Math.round(LiveWater.beside)),false);
            return n;
        }));
        event.getDispatcher().register(Commands.literal("sableseas").then(water));
    }
    private static double number(CommandContext<CommandSourceStack> c,String name) { return DoubleArgumentType.getDouble(c,name); }
    /** Where the one who asks looks at, a bit ahead. */
    private static double[] ahead(CommandContext<CommandSourceStack> c,double far) {
        var at=c.getSource().getPosition();
        double yaw=Math.toRadians(c.getSource().getRotation().y);
        return new double[]{at.x-Math.sin(yaw)*far,at.z+Math.cos(yaw)*far,-Math.sin(yaw),Math.cos(yaw)};
    }
    private static int splash(CommandContext<CommandSourceStack> c,double radius,double depth) {
        var p=ahead(c,12+radius);
        WaterCue.send(c.getSource().getLevel(),new WaterCue(p[0],p[1],0,0,(float)radius,(float)depth));
        c.getSource().sendSuccess(()->Component.translatable("commands.sableseas.water.done"),false);
        return 1;
    }
    private static int wave(CommandContext<CommandSourceStack> c,double radius,double height) {
        var p=ahead(c,4+radius*.5);
        WaterCue.send(c.getSource().getLevel(),new WaterCue(p[0],p[1],(float)p[2],(float)p[3],(float)radius,(float)height));
        c.getSource().sendSuccess(()->Component.translatable("commands.sableseas.water.done"),false);
        return 1;
    }
}
