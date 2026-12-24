package com.toin.piratesableseas.crew;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.api.crew.CrewedShip.Role;
import com.toin.piratesableseas.api.crew.CrewedShipEvent.Spawning.Reason;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /sableseas ship ... joins the mod's existing command. */
final class ShipCommand {
    private ShipCommand() {}

    static void register(RegisterCommandsEvent event) {
        var ship=Commands.literal("ship").requires(s->s.hasPermission(2));
        ship.then(Commands.literal("spawn").then(Commands.argument("id",ResourceLocationArgument.id())
                .suggests((c,b)->SharedSuggestionProvider.suggestResource(ShipDefinitions.all().keySet(),b))
                .executes(c->spawn(c,70,Float.NaN))
                .then(Commands.argument("distance",DoubleArgumentType.doubleArg(0,300)).executes(c->spawn(c,DoubleArgumentType.getDouble(c,"distance"),Float.NaN))
                        .then(Commands.argument("heading",FloatArgumentType.floatArg(-180,180)).executes(c->
                                spawn(c,DoubleArgumentType.getDouble(c,"distance"),FloatArgumentType.getFloat(c,"heading")))))));
        ship.then(Commands.literal("info").executes(ShipCommand::info));
        ship.then(Commands.literal("strike").executes(c->near(c,s->{ s.strike(); return "strike"; })));
        ship.then(Commands.literal("disband").executes(c->near(c,s->{ s.disband(); return "disband"; })));
        ship.then(Commands.literal("hire").executes(ShipCommand::hire));
        event.getDispatcher().register(Commands.literal("sableseas").then(ship));
    }
    private static Component say(String key,Object... args) { return Component.translatable("commands.sableseas.ship."+key,args); }

    private static int spawn(CommandContext<CommandSourceStack> c,double distance,float heading) {
        var source=c.getSource();
        var id=ResourceLocationArgument.getId(c,"id");
        var def=ShipDefinitions.get(id).orElse(null);
        if(def==null) { source.sendFailure(say("unknown",id.toString())); return 0; }
        var fleet=CrewFleet.of(source.getLevel());
        float look=source.getRotation().y;
        // The point looked at first, then a sweep to both sides until there is room for the hull.
        for(int i=0;i<24;i++) {
            double angle=look+(i%2==0?1:-1)*(i+1)/2*15;
            var at=source.getPosition().add(Seamanship.x(angle)*distance,0,Seamanship.z(angle)*distance);
            if(!ShipTraffic.deep(fleet,at.x,at.z,def.handling().draft())) continue;
            var ship=ShipLauncher.convoy(source.getLevel(),id,at,Float.isNaN(heading)?(float)Seamanship.wrap(angle+90):heading,Reason.COMMAND);
            if(ship.isEmpty()) break;
            source.sendSuccess(()->say("spawned",def.name(),ship.get().sailors.size(),(int)Math.round(distance)),true);
            return 1;
        }
        source.sendFailure(say("no_water"));
        return 0;
    }
    private static CrewShip nearest(CommandSourceStack source) {
        var at=source.getPosition();
        return CrewFleet.of(source.getLevel()).ships().stream().min(Comparator.comparingDouble(s->s.position().distanceToSqr(at))).orElse(null);
    }
    private static int near(CommandContext<CommandSourceStack> c,java.util.function.Function<CrewShip,String> act) {
        var ship=nearest(c.getSource());
        if(ship==null) { c.getSource().sendFailure(say("none")); return 0; }
        var name=ship.name();
        var key=act.apply(ship);
        c.getSource().sendSuccess(()->say(key,name),true);
        return 1;
    }
    private static int info(CommandContext<CommandSourceStack> c) {
        var ships=CrewFleet.of(c.getSource().getLevel()).ships();
        if(ships.isEmpty()) { c.getSource().sendFailure(say("none")); return 0; }
        for(var s:ships) {
            long real=s.stations.stream().filter(x->!x.simulated()).count();
            c.getSource().sendSuccess(()->say("info",s.name(),s.mood().name(),s.sailors.size(),
                    String.format(Locale.ROOT,"%.0f %.0f",s.position().x,s.position().z),String.format(Locale.ROOT,"%.1f",s.speed()),
                    Math.round(s.flooding()*100),s.stations.size()-real,real),false);
        }
        c.getSource().sendSuccess(()->say("cost",Math.round(CrewFleet.of(c.getSource().getLevel()).cost)),false);
        return ships.size();
    }
    /** Crews the ship under the player with the mobs around, through the same calls other mods use. */
    private static int hire(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var player=c.getSource().getPlayerOrException();
        if(!(Sable.HELPER.getTrackingOrVehicleSubLevel(player) instanceof ServerSubLevel ship)) { c.getSource().sendFailure(say("aboard")); return 0; }
        var crew=SeaCrewApi.crew(ship,"players");
        var roles=new ArrayDeque<>(List.of(Role.HELMSMAN,Role.GUNNER,Role.SAILOR,Role.GUNNER,Role.SAILOR,Role.LOOKOUT));
        int hired=0;
        for(var mob:player.serverLevel().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(16))) {
            if(!crew.hire(mob,roles.isEmpty()?Role.GUNNER:roles.peek())) continue;
            roles.poll();
            hired++;
        }
        int count=hired;
        if(count==0) c.getSource().sendFailure(say("nobody")); else c.getSource().sendSuccess(()->say("hired",count),true);
        return count;
    }
}
