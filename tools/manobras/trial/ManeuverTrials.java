package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.crew.Basin;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.NavalPhysics;
import com.toin.piratesableseas.ocean.OceanCurrents;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;

@GameTestHolder("sableseas_manobras")
@PrefixGameTestTemplate(false)
public final class ManeuverTrials {
    static void say(String f,Object... a) { System.out.println("MANOBRA "+(a.length==0?f:String.format(Locale.ROOT,f,a))); }
    private static boolean skip(GameTestHelper test,String name) {
        var chosen=System.getProperty("sableseas.maneuvers","");
        if(chosen.isEmpty() || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    private static void run(GameTestHelper test,int length,IntConsumer step) {
        for(int t=0;t<=length;t++) { int now=t; test.runAfterDelay(40+t,()->step.accept(now)); }
    }

    /** Quanto do casco fica embaixo d'água, dos navios prontos e dos que um jogador faria. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra1",timeoutTicks=4600)
    public static void calado(GameTestHelper test) {
        if(skip(test,"calado")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        final class Row { String name; int depth,blocks; ServerSubLevel ship; double sum,least=99; int n; double tilt; double early=-1; }
        var rows=new ArrayList<Row>();
        run(test,4200,t->{
            if(t==0) {
                int i=0;
                for(var kind:List.of("casco_vazio","barquinho","chalupa","brigue","brigue_canhoes","brigue_pedra","brigue_portinholas","brigue_macico","brigue_furado","brigue_cobre","galeao")) {
                    var p=Yard.plan(kind);
                    var r=new Row();
                    r.name=kind; r.depth=p.depth; r.blocks=p.blocks.size();
                    r.ship=Yard.launch(l,new BlockPos(130+(i%4)*55,63,46+(i/4)*64),p.blocks);
                    rows.add(r); i++;
                }
                i=0;
                for(var id:List.of("corsair","merchant","ghost")) {
                    var r=new Row();
                    r.name="pronto "+id; r.depth=9; r.blocks=1307;
                    r.ship=Basin.ready(l,"sableseas:"+id,150+i++*70,262,0);
                    rows.add(r);
                }
            }
            if(t<400) return;
            if(t%5==0) for(var r:rows) if(!r.ship.isRemoved()) {
                var p=r.ship.logicalPose().position();
                double w=Yard.waterline(r.ship,Basin.height(l,p.x(),p.z()));
                r.sum+=w; r.n++; r.least=Math.min(r.least,r.depth-w);
                r.tilt=Math.max(r.tilt,Math.toDegrees(Math.acos(Math.clamp(r.ship.logicalPose().transformNormal(new Vector3d(0,1,0)).y,-1,1))));
                if(t==1000) { r.early=r.sum/r.n; }
            }
            if(t<4200) return;
            for(var r:rows) {
                if(r.ship.isRemoved()) { say("calado %s AFUNDOU",r.name); continue; }
                double w=r.sum/r.n,mass=r.ship.getMassTracker().getMass();
                double water=ShipFloodManager.load(l,r.ship.getUniqueId().toString())[0];
                say("calado %s: %d blocos, massa %.0f, casco de %d, agua ate %.2f (no comeco %.2f) = %.0f%% do casco, convés a %.2f da agua, no pior momento %.2f, inclina ate %.0f, agua no porao %.1f",r.name,r.blocks,mass,r.depth,w,r.early,100*w/r.depth,r.depth-w,r.least,r.tilt,water);
                say("calado   medidor: %s",NavalPhysics.report(l,r.ship,false).replace('\n',' '));
                Basin.drop(r.ship);
            }
            OceanCurrents.setEnabled(true);
            test.succeed();
        });
    }
}
