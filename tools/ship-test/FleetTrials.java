package com.toin.piratesableseas.crew;

import com.toin.piratesableseas.api.crew.*;
import com.toin.piratesableseas.hull.NavalPhysics;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;
import static com.toin.piratesableseas.crew.ShipTrials.*;

/** A frota de navios pequenos: casco, comportamento de cada tipo, roubo e o que outros mods podem trocar. */
@GameTestHolder("sableseas_ships")
@PrefixGameTestTemplate(false)
public final class FleetTrials {
    static final List<String> SHIPS=List.of("canoe","skiff","fisher","thief","courier","trader","cutter","healer","gunboat","fireship","hunter","bards","noel","smuggler");

    private static double number(String text,String name) {
        var m=Pattern.compile(name+" (-?[0-9.]+)").matcher(text);
        return m.find()?Double.parseDouble(m.group(1)):Double.NaN;
    }
    /** Every hull alone on the water: nobody aboard, a hard roll, and she has to come back up and float where her file says. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="frota1",timeoutTicks=1100)
    public static void cascos(GameTestHelper test) {
        if(skip(test,"cascos")) return;
        var level=test.getLevel();
        sea(level);
        var fleet=new LinkedHashMap<String,CrewShip>();
        var least=new HashMap<String,Double>();
        int i=0;
        for(var id:SHIPS) {
            var s=launch(test,id,34+(i%7)*47,50+(i/7)*92,0);
            CrewFleet.command(s,null);
            s.course(0,0,false);
            fleet.put(id,s);
            i++;
        }
        test.runAfterDelay(80,()->fleet.forEach((id,s)->{
            say("frota "+id+" "+state(s)+" postos "+s.stations.stream().map(x->x.kind()+(x.worker!=null?"+":"-")).toList());
            for(var man:List.copyOf(s.sailors)) man.mob.discard();
            s.disband();
        }));
        test.runAfterDelay(260,()->fleet.forEach((id,s)->{
            say("frota "+id+" prumo "+upright(s)+" "+NavalPhysics.report(level,s.ship,false).replace('\n',' '));
            var bow=s.ship.logicalPose().transformNormal(new Vector3d(0,0,-1));
            RigidBodyHandle.of(s.ship).addLinearAndAngularVelocity(new Vector3d(),bow.mul(.5));
        }));
        for(int t=262;t<=900;t+=2) test.runAfterDelay(t,()->fleet.forEach((id,s)->least.merge(id,upright(s),Math::min)));
        test.runAfterDelay(910,()->{
            var wrong=new ArrayList<String>();
            fleet.forEach((id,s)->{
                var report=NavalPhysics.report(level,s.ship,false).replace('\n',' ');
                double water=s.def.model().waterline().orElse(0.),draft=number(report,"calado"),gm=number(report,"GM"),trim=number(report,"trim"),list=number(report,"banda");
                say(String.format(Locale.ROOT,"frota %s pior prumo %.3f agora %.3f GM %.2f calado %.2f arquivo %.2f banda %.1f trim %.1f",id,least.get(id),upright(s),gm,draft,water,list,trim));
                if(!(least.get(id)>.55) || upright(s)<.97) wrong.add(id+" adernou "+least.get(id)+" "+upright(s));
                if(!(gm>.35)) wrong.add(id+" GM "+gm);
                if(!(Math.abs(draft-water)<.8)) wrong.add(id+" calado "+draft+" contra "+water);
                s.ship.markRemoved();
            });
            test.assertTrue(wrong.isEmpty(),String.join("; ",wrong));
            test.succeed();
        });
    }
}
