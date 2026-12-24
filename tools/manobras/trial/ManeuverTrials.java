package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.crew.Basin;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.NavalPhysics;
import com.toin.piratesableseas.ocean.OceanCurrents;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Rotation;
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

    private static double ahead(ServerSubLevel ship,Rotation r) {
        var bow=r.rotate(Direction.NORTH);
        var f=ship.logicalPose().transformNormal(new Vector3d(bow.getStepX(),0,bow.getStepZ()));
        var v=ship.latestLinearVelocity;
        return (v.x()*f.x+v.z()*f.z)/Math.max(.01,Math.hypot(f.x,f.z));
    }
    private static double tilt(ServerSubLevel ship) { return Math.toDegrees(Math.acos(Math.clamp(ship.logicalPose().transformNormal(new Vector3d(0,1,0)).y,-1,1))); }
    /** Os navios prontos sozinhos no mar, longe uns dos outros: a ajuda aos cascos dos jogadores não pode mexer neles. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra6",timeoutTicks=3200)
    public static void prontos(GameTestHelper test) {
        if(skip(test,"prontos")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        final class Row { String name; ServerSubLevel ship; double tilt,sum; int n,when; String place=""; }
        var rows=new ArrayList<Row>();
        var ids=List.of("corsair","merchant","ghost");
        run(test,3000,t->{
            if(t==0) for(int i=0;i<6;i++) {
                var r=new Row();
                r.name=ids.get(i%3)+(i<3?"":" de lado");
                r.ship=Basin.ready(l,"sableseas:"+ids.get(i%3),130+(i%3)*150,70+(i/3)*150,i<3?0:90);
                rows.add(r);
            }
            if(t<100) return;
            for(var r:rows) if(!r.ship.isRemoved()) {
                var p=r.ship.logicalPose().position();
                double a=tilt(r.ship);
                if(a>r.tilt) {
                    r.tilt=a; r.when=t;
                    double near=999;
                    for(var o:rows) if(o!=r && !o.ship.isRemoved()) near=Math.min(near,o.ship.logicalPose().position().distance(p));
                    r.place=String.format(Locale.ROOT,"em %.0f %.0f, vizinho a %.0f, %.1f m/s",p.x(),p.z(),near,Math.hypot(r.ship.latestLinearVelocity.x(),r.ship.latestLinearVelocity.z()));
                }
                if(t%5==0) { r.sum+=Yard.waterline(r.ship,Basin.height(l,p.x(),p.z())); r.n++; }
            }
            if(t<3000) return;
            var bad=new ArrayList<String>();
            for(var r:rows) {
                if(r.ship.isRemoved()) { bad.add(r.name+" afundou"); continue; }
                String gauge=NavalPhysics.report(l,r.ship,false).replace('\n',' ');
                say("prontos %s: agua ate %.2f de 9, inclina ate %.0f no tick %d %s, porao %.1f",r.name,r.sum/r.n,r.tilt,r.when,r.place,
                        ShipFloodManager.load(l,r.ship.getUniqueId().toString())[0]);
                if(gauge.contains("Ajuda do mar")) bad.add(r.name+" recebeu ajuda: "+gauge);
                if(r.sum/r.n>6.6) bad.add(r.name+" ficou fundo");
                Basin.drop(r.ship);
            }
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"prontos: "+bad);
            test.succeed();
        });
    }
    private static final class Run {
        String name; ServerSubLevel ship; Yard.Plan plan; Rotation turn; List<RigEntity> sails=new ArrayList<>();
        double full,back,tilt,bearing; int n,m,stopped=-1,stud; Vector3d from;
        boolean broken() { return ship.isRemoved(); }
        double bearing() { var w=RigFit.wind(ship.getLevel(),sails.getFirst()); return ForeAft.bearing(w.z,w.x); }
    }
    /** Pano por davante: todo navio de vela para e anda para trás, venha o vento de onde vier. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra2",timeoutTicks=2600)
    public static void re(GameTestHelper test) {
        if(skip(test,"re")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var runs=new ArrayList<Run>();
        run(test,2000,t->{
            if(t==0) for(int k=0;k<2;k++) for(var turn:Rotation.values()) {
                var r=new Run();
                r.plan=k==0?Yard.boat():Yard.rigged(); r.turn=turn; r.name=(k==0?"barco":"brigue")+" proa "+turn.rotate(Direction.NORTH);
                int[][] berth={{100,120,170,60,140,40,330,100},{380,290,450,110,420,170,580,60}};
                r.ship=Yard.launch(l,new BlockPos(berth[k][2*turn.ordinal()],63,berth[k][2*turn.ordinal()+1]),r.plan.turned(turn));
                runs.add(r);
            }
            if(t==20) for(var r:runs) {
                if(r.plan.name.equals("barco")) {
                    Yard.dress(l,r.ship,r.plan,r.turn,ForeAft.GAFF,0xfff1d5);
                    r.sails.add(Yard.rig(l,r.ship,r.plan,r.turn,0,13,-1)); r.sails.add(Yard.rig(l,r.ship,r.plan,r.turn,0,5,r.plan.bow()-3));
                } else r.sails.addAll(Yard.square(l,r.ship,r.plan,r.turn,0xfff1d5));
            }
            for(var r:runs) {
                if(r.broken() || t<30) continue;
                r.tilt=Math.max(r.tilt,tilt(r.ship));
                double v=ahead(r.ship,r.turn);
                if(t>500 && t<=600) { r.full+=v; r.n++; r.bearing+=r.bearing(); }
                r.stud=Math.max(r.stud,r.sails.getFirst().studOpen);
                if(t==600) {
                    int heard=Navigation.order(l,r.sails.getFirst().getBlockPos(),true);
                    if(heard!=r.sails.size()) say("re %s: %d velas ouviram de %d",r.name,heard,r.sails.size());
                }
                if(t>600 && r.stopped<0 && v<=0) r.stopped=t-600;
                if(t>1100 && t<=1300) { r.back+=v; r.m++; }
                if(t==1300) say("re %s: vento a %.0f graus, avante %.2f, parou em %.1f s, para tras %.2f, inclina ate %.0f, pano %d de %d, cutelos %d",r.name,r.bearing/r.n,r.full/r.n,r.stopped/20.,r.back/r.m,r.tilt,r.sails.getFirst().aback,RigEntity.ABACK,r.stud);
                if(t==1301) Navigation.order(l,r.sails.getFirst().getBlockPos(),false);
                if(t==1900) say("re %s: de volta avante a %.2f",r.name,v);
            }
            if(t<2000) return;
            var bad=new ArrayList<String>();
            for(var r:runs) {
                if(r.broken()) { bad.add(r.name+" sumiu"); continue; }
                if(r.back/r.m>-.6) bad.add(r.name+" nao deu re: "+r.back/r.m);
                if(r.stopped<0 || r.stopped>400) bad.add(r.name+" demorou a parar: "+r.stopped);
                if(r.tilt>50) bad.add(r.name+" virou "+r.tilt);
                Basin.drop(r.ship);
            }
            // De vento em popa os cutelos abrem; contra o vento ficam guardados.
            for(var r:runs) if(!r.plan.name.equals("barco")) {
                if(r.bearing/r.n>135 && r.stud<RigEntity.STUD_TIME) bad.add(r.name+" nao abriu os cutelos");
                if(r.bearing/r.n<90 && r.stud>0) bad.add(r.name+" abriu os cutelos contra o vento");
            }
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"re: "+bad);
            test.succeed();
        });
    }
    /** Cada vela de lado em quatro rumos, contra o mesmo casco com pano redondo. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra3",timeoutTicks=1600)
    public static void velas(GameTestHelper test) {
        if(skip(test,"velas")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var runs=new ArrayList<Run>();
        var mains=List.of(ForeAft.GAFF,ForeAft.BERMUDA,ForeAft.LATEEN,ForeAft.JUNK,ForeAft.CLAW);
        run(test,500,t->{
            if(t==0) for(int k=0;k<mains.size();k++) for(var turn:Rotation.values()) {
                var r=new Run();
                r.plan=Yard.boat(); r.turn=turn; r.name=mains.get(k).name()+" proa "+turn.rotate(Direction.NORTH);
                int[] lane={295,40,130,80};
                r.ship=Yard.launch(l,new BlockPos(110+k*82+(turn==Rotation.CLOCKWISE_180?41:0),63,lane[turn.ordinal()]),r.plan.turned(turn));
                runs.add(r);
            }
            if(t==20) for(int i=0;i<runs.size();i++) {
                var r=runs.get(i);
                Yard.dress(l,r.ship,r.plan,r.turn,mains.get(i/4),0xfff1d5);
                r.sails.add(Yard.rig(l,r.ship,r.plan,r.turn,0,13,-1));
            }
            for(var r:runs) {
                if(r.broken() || t<40) continue;
                r.tilt=Math.max(r.tilt,tilt(r.ship));
                if(t>330 && t<=430) { r.full+=ahead(r.ship,r.turn); r.n++; r.bearing+=r.bearing(); }
                if(t==431) say("velas %s: vento a %.0f graus, %.2f m/s, retranca %d, inclina ate %.0f, pressao %.1f",r.name,r.bearing/r.n,r.full/r.n,r.sails.getFirst().angle,r.tilt,r.sails.getFirst().pressure);
            }
            if(t<500) return;
            // Custo de todas as velas juntas, no fim, quando mais um empurrão não estraga medida nenhuma.
            double[] cost=new double[200];
            for(int i=0;i<cost.length;i++) { long a=System.nanoTime(); Navigation.tick(l); cost[i]=(System.nanoTime()-a)/1e6; }
            Arrays.sort(cost);
            say("velas custo: %d navios com 2 velas, mediana %.3f ms por tick, p95 %.3f",runs.size(),cost[100],cost[190]);
            var bad=new ArrayList<String>();
            for(var r:runs) {
                if(r.broken()) { bad.add(r.name+" sumiu"); continue; }
                if(r.full/r.n<1) bad.add(r.name+" nao andou: "+r.full/r.n);
                if(r.tilt>50) bad.add(r.name+" virou: "+r.tilt);
                Basin.drop(r.ship);
            }
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"velas: "+bad);
            test.succeed();
        });
    }
    /** Remos longos sem vela nem vento: avante, ré e giro parado. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra5",timeoutTicks=1500)
    public static void remos(GameTestHelper test) {
        if(skip(test,"remos")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var ship=new ServerSubLevel[1];
        var plan=Yard.boat();
        double[] sum=new double[4];
        run(test,1200,t->{
            if(t==0) ship[0]=Yard.launch(l,new BlockPos(260,63,160),plan.blocks);
            if(t<100) return;
            var oar=Yard.rig(l,ship[0],plan,Rotation.NONE,3,4,0);
            double v=ahead(ship[0],Rotation.NONE);
            // Sem vela e sem leme, a proa é a convenção do bloco. O sentido do primeiro empurrão diz qual é.
            if(t<400) { Oars.row(l,oar,1,0); if(t>=300) sum[0]+=v/100; }
            else if(t<800) { Oars.row(l,oar,-1,0); if(t>=700) sum[1]+=v/100; }
            else if(t<1100) { Oars.row(l,oar,0,1); if(t>=1000) sum[2]+=ship[0].latestAngularVelocity.y()/100; }
            if(t<1200) return;
            say("remos: avante %.2f, re %.2f, giro %.1f graus por segundo, parados depois %d",sum[0],sum[1],Math.toDegrees(sum[2]),oar.stroke);
            Basin.drop(ship[0]);
            OceanCurrents.setEnabled(true);
            test.assertTrue(Math.abs(sum[0])>.7 && sum[0]*sum[1]<0 && Math.abs(sum[1])>.7,"os remos nao empurram");
            test.assertTrue(Math.abs(Math.toDegrees(sum[2]))>2,"os remos nao giram");
            test.assertTrue(oar.stroke==0,"o remo nao parou");
            test.succeed();
        });
    }
    private static net.neoforged.neoforge.common.util.FakePlayer sailor(net.minecraft.server.level.ServerLevel l,String name) {
        var p=new net.neoforged.neoforge.common.util.FakePlayer(l,new com.mojang.authlib.GameProfile(UUID.randomUUID(),name));
        p.setNoGravity(true);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        return p;
    }
    private static net.minecraft.world.phys.BlockHitResult face(BlockPos pos,Direction side) {
        return new net.minecraft.world.phys.BlockHitResult(pos.getCenter().relative(side,.3),side,pos,false);
    }
    /** Instalar pelo clique, comandar do mastro, do cunho, do guincho e do timão, tudo com as teclas. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra4",timeoutTicks=700)
    public static void postos(GameTestHelper test) {
        if(skip(test,"postos")) return;
        var l=test.getLevel();
        Basin.sea(l);
        // Em terra firme, longe do mar: o bloco não precisa de navio para obedecer.
        var o=new BlockPos(40,150,40);
        for(int x=-12;x<=12;x++) for(int z=-12;z<=12;z++) { l.setBlock(o.offset(x,-1,z),net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState(),2); }
        for(int y=0;y<12;y++) l.setBlock(o.above(y),(y==10?Rig.MAST_HOOP:Rig.MAST).block.get().defaultBlockState(),2);
        l.setBlock(o.offset(0,1,-9),Rig.STAY.block.get().defaultBlockState(),2);
        var cleat=o.offset(4,0,3);
        l.setBlock(cleat,Rig.CLEAT.block.get().defaultBlockState(),2);
        l.setBlock(o.offset(-5,0,3),Rig.HELM.block.get().defaultBlockState(),2);
        var p=sailor(l,"Marujo");
        var q=sailor(l,"Gajeiro");
        p.setPos(o.getX()+.5,o.getY(),o.getZ()+3.5);
        q.setPos(cleat.getX()+.5,cleat.getY(),cleat.getZ()+2.5);
        var hoop=(RigEntity)l.getBlockEntity(o.above(10));
        var stay=(RigEntity)l.getBlockEntity(o.offset(0,1,-9));
        var c=(RigEntity)l.getBlockEntity(cleat);
        var helm=(RigEntity)l.getBlockEntity(o.offset(-5,0,3));
        java.util.function.BiFunction<ForeAft,int[],net.minecraft.world.item.ItemStack> cloth=(k,size)->{
            var s=Rig.SAIL.get().getDefaultInstance();
            var t=new net.minecraft.nbt.CompoundTag();
            t.putInt("Cut",k.cut()); t.putInt("Width",size[0]); t.putInt("Height",size[1]);
            s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(t));
            return s;
        };
        int[] seen=new int[6];
        run(test,400,t->{
            if(t==0) {
                hoop.interact(p,cloth.apply(ForeAft.JIB,new int[]{5,6}),face(hoop.getBlockPos(),Direction.SOUTH));
                test.assertTrue(!hoop.hasSail,"bujarrona entrou no aro do mastro");
                hoop.interact(p,cloth.apply(ForeAft.GAFF,new int[]{6,12}),face(hoop.getBlockPos(),Direction.SOUTH));
                test.assertTrue(!hoop.hasSail,"vela mais alta que o mastro entrou");
                l.setBlock(o.offset(0,4,3),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
                hoop.interact(p,cloth.apply(ForeAft.GAFF,new int[]{6,8}),face(hoop.getBlockPos(),Direction.SOUTH));
                test.assertTrue(!hoop.hasSail,"vela atravessou a pedra");
                l.removeBlock(o.offset(0,4,3),false);
                hoop.interact(p,cloth.apply(ForeAft.GAFF,new int[]{6,8}),face(hoop.getBlockPos(),Direction.SOUTH));
                test.assertTrue(hoop.foreAft() && hoop.facing()==Direction.NORTH && hoop.width==6 && hoop.height==8,"carangueja nao subiu: "+hoop.facing());
                stay.interact(p,cloth.apply(ForeAft.JIB,new int[]{6,8}),face(stay.getBlockPos(),Direction.UP));
                test.assertTrue(stay.foreAft() && stay.facing()==Direction.NORTH && Math.abs(stay.rake-.9)<.02,"bujarrona: "+stay.facing()+" "+stay.rake);
                Yard.line(c,hoop,1);
                test.assertTrue(RigFit.above(l,o.above(1))==hoop,"o mastro nao achou a vela");
                test.assertTrue(WinchControl.board(p,o.above(1),hoop,hoop,WinchControl.HAND),"sem lugar no mastro");
            }
            // Pelo mastro: vela para baixo, depois escota na mão.
            if(t>0 && t<40) WinchControl.input(p,o.above(1),0,0);
            if(t>=40 && t<60) WinchControl.input(p,o.above(1),-1,0);
            if(t==60) { seen[0]=hoop.opening; test.assertTrue(hoop.opening<50,"W nao recolheu: "+hoop.opening); }
            if(t>=60 && t<90) WinchControl.input(p,o.above(1),1,0);
            if(t==90) { test.assertTrue(hoop.opening>seen[0]+10,"S nao abriu: "+hoop.opening); seen[1]=Math.abs(hoop.angle); }
            if(t>=90 && t<105) WinchControl.input(p,o.above(1),0,1);
            if(t==125) {
                test.assertTrue(!hoop.auto && Math.abs(Math.abs(hoop.angle)-seen[1])>=6,"D nao mexeu na escota: "+seen[1]+" "+hoop.angle);
                WinchControl.input(p,o.above(1),WinchControl.AUTO,0);
                test.assertTrue(hoop.auto,"a escota nao voltou ao automatico");
            }
            if(t>=105 && t<150) WinchControl.input(p,o.above(1),0,0);
            if(t==140) { WinchControl.input(p,o.above(1),WinchControl.TURN_ABACK,0); test.assertTrue(hoop.backing,"Espaco nao deu re"); }
            if(t==150) WinchControl.input(p,o.above(1),WinchControl.LEAVE,0);
            if(t==155) test.assertTrue(!WinchControl.occupied(hoop),"nao largou o mastro");
            // Pelo cunho: S dá ré, W volta a encher.
            if(t==156) test.assertTrue(WinchControl.board(q,c,hoop,WinchControl.BRACE) && WinchControl.occupied(c),"sem lugar no cunho");
            if(t>=170 && t<185) WinchControl.input(q,cleat,-1,0);
            if(t==185) test.assertTrue(!hoop.backing,"W nao encheu o pano");
            if(t>=185 && t<250) WinchControl.input(q,cleat,1,0);
            if(t==250) { test.assertTrue(hoop.backing && hoop.aback==RigEntity.ABACK,"S nao virou o pano: "+hoop.aback); WinchControl.input(q,cleat,WinchControl.LEAVE,0); }
            // Timão antigo, chegando pelo lado errado: o jogador contorna o bloco.
            if(t==255) { q.setPos(helm.getBlockPos().getX()+.5,o.getY(),helm.getBlockPos().getZ()-.9); test.assertTrue(WinchControl.board(q,helm,null,WinchControl.HELM),"timao"); }
            if(t>255 && t<320) WinchControl.input(q,helm.getBlockPos(),0,t<300?0:1);
            if(t==320) { test.assertTrue(helm.angle>10,"D nao girou o timao: "+helm.angle); WinchControl.input(q,helm.getBlockPos(),WinchControl.LEAVE,0); }
            if(t<400) return;
            say("postos: tudo obedeceu, carangueja a %d graus, bujarrona a %d",hoop.angle,stay.angle);
            p.discard(); q.discard();
            test.succeed();
        });
    }
}
