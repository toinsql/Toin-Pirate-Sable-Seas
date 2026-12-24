package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.crew.Basin;
import com.toin.piratesableseas.flood.ShipFloodManager;
import com.toin.piratesableseas.hull.*;
import com.toin.piratesableseas.ocean.OceanCurrents;
import com.toin.piratesableseas.registry.ShipSection;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.IntConsumer;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;
import org.joml.Vector3d;
import static com.toin.piratesableseas.navigation.ManeuverTrials.say;

/** As peças de proa e de convés, num navio de verdade no mar. */
@GameTestHolder("sableseas_manobras")
@PrefixGameTestTemplate(false)
public final class FittingTrials {
    private static boolean skip(GameTestHelper test,String name) {
        var chosen=System.getProperty("sableseas.maneuvers","");
        if(chosen.isEmpty() || List.of(chosen.split(",")).contains(name)) return false;
        test.succeed();
        return true;
    }
    private static void run(GameTestHelper test,int length,IntConsumer step) {
        for(int t=0;t<=length;t++) { int now=t; test.runAfterDelay(40+t,()->step.accept(now)); }
    }
    private static BlockState part(Rig kind,Direction facing) { return kind.block.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing); }
    private static BlockPos at(ServerSubLevel ship,Yard.Plan p,int x,int y,int z) { return Yard.find(ship,p,Rotation.NONE,x,y,z); }
    private static net.neoforged.neoforge.common.util.FakePlayer sailor(ServerLevel l,ServerSubLevel ship,BlockPos deck) {
        var p=new net.neoforged.neoforge.common.util.FakePlayer(l,new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Marujo"));
        p.setNoGravity(true);
        var v=ship.logicalPose().transformPosition(new Vector3d(deck.getX()+.5,deck.getY(),deck.getZ()+.5));
        p.setPos(v.x,v.y,v.z);
        return p;
    }
    private static double speed(ServerSubLevel s) { var v=s.latestLinearVelocity; return Math.hypot(v.x,v.z); }

    /** Talha-mar contra a mesma proa de tábua, bujarrona no gurupés, esporão e defensa. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra7",timeoutTicks=2300)
    public static void proa(GameTestHelper test) {
        if(skip(test,"proa")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var ships=new ServerSubLevel[4];
        var plans=new Yard.Plan[4];
        double[] v=new double[4];
        var wheels=new BlockPos[4];
        double[] course=new double[1];
        run(test,1900,t->{
            if(t==0) for(int i=0;i<4;i++) {
                // Dois pares iguais em tudo, menos na quina da proa.
                var p=plans[i]=steered();
                for(int y=0;y<4;y++) p.put(0,y,-8,i%2==0?Blocks.SPRUCE_PLANKS.defaultBlockState():part(Rig.CUTWATER,Direction.NORTH));
                p.put(0,5,-7,part(Rig.BOWSPRIT,Direction.NORTH)); p.put(0,5,-8,part(Rig.BOWSPRIT,Direction.NORTH)); p.put(0,5,-9,part(Rig.BOWSPRIT,Direction.NORTH));
                p.put(1,4,-7,part(Rig.BEAKHEAD,Direction.NORTH));
                p.put(-4,2,0,part(Rig.FENDER,Direction.WEST));
                ships[i]=Yard.launch(l,new BlockPos(120+i*46,63,200),p.blocks);
            }
            if(t==10) for(int i=0;i<4;i++) wheels[i]=steer(l,ships[i],plans[i]);
            if(t==20) for(int i=0;i<4;i++) {
                Yard.hang(Yard.rig(l,ships[i],plans[i],Rotation.NONE,0,13,-1),ForeAft.GAFF.cut(),6,8,0xffffff,Direction.NORTH);
                var why=ShipControls.hang(l,at(ships[i],plans[i],0,5,-9),ForeAft.JIB.cut(),5,7,0xffffff,Direction.NORTH);
                test.assertTrue(why==null,"bujarrona no gurupes: "+why);
                var sail=Yard.rig(l,ships[i],plans[i],Rotation.NONE,0,5,-9);
                test.assertTrue(sail.foreAft() && sail.facing()==Direction.NORTH && sail.rake>.5,"gurupes: "+sail.facing()+" "+sail.rake);
                test.assertTrue(Fittings.headsails(Yard.rig(l,ships[i],plans[i],Rotation.NONE,1,4,-7)).size()==1,"o beque nao achou a bujarrona");
            }
            // Todos no mesmo rumo, de través, senão um apanha mais vento que o outro.
            if(t==30) course[0]=net.minecraft.util.Mth.positiveModulo(ShipControls.windFrom(l,wheels[0])+100,360);
            if(t>30 && t<1800) for(var w:wheels) ShipControls.steer(l,w,course[0]);
            if(t>=1000 && t<1800) for(int i=0;i<4;i++) v[i]+=speed(ships[i])/800;
            if(t==1850) {
                // Uma batida a 3 m/s: tábua contra tábua não fura, esporão fura, e a defensa segura até o esporão.
                var ship=ships[0];
                var p=plans[0];
                BlockPos bare=at(ship,p,p.half(1,1),1,1),safe=at(ship,p,-p.half(1,0),1,0);
                HullDamageManager.impact(l,bare,null,3,1);
                test.assertTrue(!Planks.open(l,bare),"uma batida leve furou o casco");
                HullDamageManager.impact(l,safe,null,3,BreachMath.RAM);
                boolean held=!Planks.open(l,safe);
                HullDamageManager.impact(l,bare,null,3,BreachMath.RAM);
                say("proa esporao: abriu rombo a 3 m/s %s, a defensa segurou %s",Planks.open(l,bare),held);
                test.assertTrue(Planks.open(l,bare) && held,"esporao ou defensa sem efeito");
            }
            if(t<1900) return;
            double plain=(v[0]+v[2])/2,sharp=(v[1]+v[3])/2;
            say("proa talha-mar: %.3f e %.3f m/s com tabua, %.3f e %.3f com talha-mar, ganho %.1f%%",v[0],v[2],v[1],v[3],100*(sharp/plain-1));
            for(var s:ships) Basin.drop(s);
            OceanCurrents.setEnabled(true);
            test.assertTrue(sharp>plain*1.015,"o talha-mar nao ajuda");
            test.succeed();
        });
    }

    private static double deck(ServerLevel l,ServerSubLevel ship,Yard.Plan p,String id) {
        double sum=0;
        for(int x=-5;x<=5;x++) for(int z=-16;z<=16;z++) { var q=at(ship,p,x,7,z); if(ShipFloodManager.inside(l,id,q.getX(),q.getY(),q.getZ())) sum+=ShipFloodManager.levelAt(l,id,q.getX(),q.getY(),q.getZ()); }
        return sum;
    }
    /** Bomba, embornal e sino com água de verdade dentro do navio. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra8",timeoutTicks=1500)
    public static void porao(GameTestHelper test) {
        if(skip(test,"porao")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var plan=Yard.brig("brigue");
        int[] deck={5,7,0};
        plan.put(5,7,0,part(Rig.SCUPPER,Direction.WEST));
        plan.put(3,7,4,part(Rig.BILGE_PUMP,Direction.EAST));
        plan.put(-3,7,4,part(Rig.SHIP_BELL,Direction.NORTH));
        var ship=new ServerSubLevel[1];
        double[] seen=new double[6];
        run(test,1200,t->{
            if(t==0) ship[0]=Yard.launch(l,new BlockPos(220,63,200),plan.blocks);
            if(t<200) return;
            var id=ship[0].getUniqueId().toString();
            BlockPos drain=at(ship[0],plan,deck[0],deck[1],deck[2]),in=drain.west(),pump=at(ship[0],plan,3,7,4),bell=at(ship[0],plan,-3,7,4);
            if(t==200) {
                test.assertTrue(ShipFloodManager.hasShip(l,id),"sem mapa do porao");
                say("porao: seco, conves conta como dentro %s, embornal olha %s",ShipFloodManager.inside(l,id,in.getX(),in.getY(),in.getZ()),l.getBlockState(drain).getValue(BlockStateProperties.HORIZONTAL_FACING));
                for(int i=0;i<4;i++) for(int k=0;k<4;k++) ShipFloodManager.addWater(l,id,in.getX()-i,in.getY(),in.getZ()+k,1);
                seen[1]=deck(l,ship[0],plan,id);
            }
            if(t==400) {
                double left=deck(l,ship[0],plan,id);
                say("porao embornal: conves tinha %.1f blocos de agua, sobrou %.1f, virado para %s",seen[1],left,l.getBlockState(drain).getValue(BlockStateProperties.HORIZONTAL_FACING));
                seen[2]=left;
                for(int x=-3;x<=3;x++) for(int z=-6;z<=6;z++) { var q=at(ship[0],plan,x,1,z); ShipFloodManager.addWater(l,id,q.getX(),q.getY(),q.getZ(),1); }
                seen[3]=ShipFloodManager.share(l,id);
            }
            if(t==440) say("porao sino: agua %.3f, alarme %s, redstone %d",ShipFloodManager.share(l,id),l.getBlockState(bell).getValue(Fittings.ON),l.getBlockState(bell).getSignal(l,bell,Direction.UP));
            if(t==440) test.assertTrue(l.getBlockState(bell).getValue(Fittings.ON),"o sino nao tocou com agua");
            if(t>=450 && t<1050) seen[4]+=ShipControls.pump(l,pump);
            if(t==1050) {
                say("porao bomba: 600 tiques tiraram %.1f blocos de agua, porao de %.3f para %.3f",seen[4],seen[3],ShipFloodManager.share(l,id));
                test.assertTrue(seen[4]>35,"a bomba nao puxa: "+seen[4]);
            }
            if(t<1200) return;
            boolean quiet=!l.getBlockState(bell).getValue(Fittings.ON);
            say("porao: alarme calou depois %s, agua %.3f",quiet,ShipFloodManager.share(l,id));
            Basin.drop(ship[0]);
            OceanCurrents.setEnabled(true);
            test.assertTrue(seen[2]<seen[1]*.4,"o embornal nao escoa");
            test.assertTrue(quiet,"o sino nao calou");
            test.succeed();
        });
    }

    /** Barco com leme de verdade no rolamento. A bitácula vira para o rumo e fica nele, com vento e vela. */
    static Yard.Plan steered() {
        var p=Yard.boat();
        p.clear(0,4,5);
        p.put(1,6,8,Blocks.SPRUCE_PLANKS); p.put(1,5,8,Blocks.SPRUCE_PLANKS); p.put(1,4,8,Blocks.SPRUCE_PLANKS); p.put(1,4,7,Blocks.SPRUCE_PLANKS);
        p.put(1,7,8,part(Rig.BINNACLE,Direction.NORTH));
        return p;
    }
    static BlockPos steer(ServerLevel l,ServerSubLevel ship,Yard.Plan p) {
        var wheel=at(ship,p,0,6,8);
        for(int y=1;y<=3;y++) l.setBlockAndUpdate(at(ship,p,0,y,8),part(Rig.RUDDER,Direction.NORTH));
        l.setBlockAndUpdate(at(ship,p,0,4,8),Yard.mod("create:mechanical_bearing").defaultBlockState().setValue(BlockStateProperties.FACING,Direction.DOWN));
        ((com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity)l.getBlockEntity(at(ship,p,0,4,8)))
                .getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE)
                .setValue(com.simibubi.create.content.contraptions.IControlContraption.RotationMode.ROTATE_PLACE_RETURNED.ordinal());
        l.setBlockAndUpdate(at(ship,p,0,5,8),Yard.mod("create:shaft").defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        l.setBlockAndUpdate(wheel,Rig.WHEEL.get().defaultBlockState().setValue(DeckWheel.FACING,Direction.SOUTH).setValue(DeckWheel.ON_FLOOR,true));
        l.addFreshEntity(new com.simibubi.create.content.contraptions.glue.SuperGlueEntity(l,com.simibubi.create.content.contraptions.glue.SuperGlueEntity.span(at(ship,p,0,3,8),at(ship,p,0,1,8))));
        return wheel;
    }
    /** Ângulos com o vento. Cada barco sai de um lado do mar para ter 180 blocos pela frente e não bater em ninguém. */
    private static final int[] OFF={95,140,55,-95,180};
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra9",timeoutTicks=1500)
    public static void rumo(GameTestHelper test) {
        if(skip(test,"rumo")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var plan=steered();
        final class Run { ServerSubLevel ship; BlockPos wheel,card; double course,sum,worst,n,v; int settled=-1; double[] tr=new double[8]; }
        var all=new ArrayList<Run>();
        run(test,1100,t->{
            if(t==0) {
                double from=ShipControls.windFrom(l,new BlockPos(300,70,160));
                for(int i=0;i<OFF.length;i++) {
                    var r=new Run();
                    r.course=net.minecraft.util.Mth.positiveModulo(from+OFF[i],360);
                    double a=Math.toRadians(r.course);
                    // A proa mais perto do rumo, para não gastar o mar na primeira curva.
                    r.ship=Yard.launch(l,new BlockPos((int)(130+i*85-Math.sin(a)*60),63,(int)(160+Math.cos(a)*95)),plan.blocks);
                    all.add(r);
                }
            }
            if(t==10) for(var r:all) {
                r.wheel=steer(l,r.ship,plan); r.card=at(r.ship,plan,1,7,8);
                Yard.dress(l,r.ship,plan,Rotation.NONE,ForeAft.GAFF,0xffffff);
            }
            if(t<60) return;
            if(t==60) for(var r:all) test.assertTrue(ShipControls.hold(l,r.card,r.course),"a bitacula nao achou o timao");
            var line=new StringBuilder();
            for(var r:all) {
                double now=ShipControls.heading(l,r.wheel),off=Math.abs(net.minecraft.util.Mth.wrapDegrees(now-r.course));
                if(off>12) r.settled=-1; else if(r.settled<0) r.settled=t;
                if(t>=750) { r.sum+=off; r.n++; r.v+=speed(r.ship); r.worst=Math.max(r.worst,off); }
                var o=r.ship.logicalPose().position();
                var tr=Navigation.TRACE.remove(r.ship);
                if(tr!=null) for(int i=0;i<6;i++) r.tr[i]+=tr[i];
                if(t%100==0) {
                    var u=r.ship.logicalPose().transformNormal(new Vector3d(0,1,0)); var b=r.ship.logicalPose().transformNormal(new Vector3d(0,0,-1)); var v=r.ship.latestLinearVelocity;
                    double fwd=v.x*b.x+v.z*b.z,slip=-v.x*b.z+v.z*b.x,heel=Math.toDegrees(Math.asin(-u.x*b.z+u.z*b.x));
                    say("giro %d a %d: vela %.2f lado %.2f quilha %.2f leme %.2f agua %.2f freio %.2f; avante %.2f deriva %.2f aderna %.0f, giro %.1f g/s, vela %d bujarrona %d",OFF[all.indexOf(r)],t,r.tr[0]/100,r.tr[1]/100,r.tr[2]/100,r.tr[3]/100,r.tr[4]/100,r.tr[5]/100,fwd,slip,heel,Math.toDegrees(-r.ship.latestAngularVelocity.y()),
                            Yard.rig(l,r.ship,plan,Rotation.NONE,0,13,-1).angle,Yard.rig(l,r.ship,plan,Rotation.NONE,0,5,plan.bow()-3).angle);
                    r.tr=new double[8];
                }
                if(t%100==0) line.append(String.format(Locale.ROOT," | %.0f>%.0f leme %.0f %.1f m/s (%.0f %.0f)",now,r.course,((DeckWheel.Drive)l.getBlockEntity(r.wheel)).getAngle(),speed(r.ship),o.x(),o.z()));
            }
            if(t%100==0) say("rumo %d%s",t,line);
            if(t<1100) return;
            var bad=new ArrayList<String>();
            for(int i=0;i<OFF.length;i++) {
                var r=all.get(i);
                say("rumo a %d do vento: erro medio %.1f, maior %.1f, no rumo desde o tique %d, %.2f m/s",OFF[i],r.sum/r.n,r.worst,r.settled,r.v/r.n);
                if(r.sum/r.n>9) bad.add(OFF[i]+": "+r.sum/r.n);
                ShipControls.hold(l,r.card,Double.NaN);
                Basin.drop(r.ship);
            }
            OceanCurrents.setEnabled(true);
            test.assertTrue(bad.isEmpty(),"rumo: "+bad);
            test.succeed();
        });
    }

    /** Amarrado num cabeço em terra com o pano cheio, puxado para perto e solto. E o bote no turco. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra10",timeoutTicks=1700)
    public static void cais(GameTestHelper test) {
        if(skip(test,"cais")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var plan=Yard.boat();
        plan.put(3,4,5,part(Rig.DAVIT,Direction.EAST));
        plan.put(2,4,-4,part(Rig.BOLLARD,Direction.NORTH));
        var ship=new ServerSubLevel[1];
        var post=new BlockPos(228,66,196);
        double[] s=new double[6];
        run(test,1300,t->{
            if(t==0) {
                ship[0]=Yard.launch(l,new BlockPos(220,63,200),plan.blocks);
                for(int y=40;y<66;y++) l.setBlock(post.atY(y),Blocks.STONE_BRICKS.defaultBlockState(),2);
                l.setBlock(post,part(Rig.BOLLARD,Direction.NORTH),2);
            }
            if(t<60) return;
            BlockPos cleat=at(ship[0],plan,2,4,-4),davit=at(ship[0],plan,3,4,5);
            double far=Moorings.world(l,cleat).distance(Moorings.world(l,post));
            if(t==60) {
                Yard.dress(l,ship[0],plan,Rotation.NONE,ForeAft.GAFF,0xffffff);
                test.assertTrue(ShipControls.moor(l,cleat,post,7),"nao amarrou a "+far);
            }
            if(t>=200 && t<600) s[0]=Math.max(s[0],far);
            if(t>=600 && t<700) ShipControls.haul(l,cleat,.05);
            if(t==780) { s[1]=((RigEntity)l.getBlockEntity(cleat)).slack; s[2]=far; }
            if(t==800) {
                test.assertTrue(ShipControls.moored(l,post),"o cabo soltou sozinho");
                var p=sailor(l,ship[0],davit.west());
                var r=(RigEntity)l.getBlockEntity(davit);
                r.interact(p,Items.OAK_CHEST_BOAT.getDefaultInstance(),new BlockHitResult(davit.getCenter(),Direction.WEST,davit,false));
                test.assertTrue(r.stowed.is(Items.OAK_CHEST_BOAT),"o bote nao subiu no turco");
                boolean down=Davits.lower(l,r,p);
                var box=new AABB(p.blockPosition()).inflate(14);
                var boats=l.getEntitiesOfClass(net.minecraft.world.entity.vehicle.Boat.class,box);
                say("cais turco: desceu %s, botes na agua %d, marujo sentado %s",down,boats.size(),p.isPassenger());
                test.assertTrue(down && boats.size()==1 && r.stowed.isEmpty(),"o bote nao desceu");
                test.assertTrue(Davits.hoist(l,r,p) && r.stowed.is(Items.OAK_CHEST_BOAT) && !p.isPassenger(),"o bote nao voltou");
                p.discard();
            }
            if(t==820) ShipControls.castOff(l,cleat);
            if(t<1300) return;
            say("cais: cabo de 7, afastou no maximo %.1f; puxado para %.1f ficou a %.1f; solto, foi para %.1f",s[0],s[1],s[2],far);
            for(int y=40;y<=66;y++) l.removeBlock(post.atY(y),false);
            Basin.drop(ship[0]);
            OceanCurrents.setEnabled(true);
            test.assertTrue(s[0]<9.5,"o cabo nao segurou: "+s[0]);
            test.assertTrue(far>s[2]+4,"solto, o navio nao saiu");
            test.succeed();
        });
    }

    /** Uma tripulação sem jogador: pendura as velas, ajusta, governa, dá ré, rema, bombeia e toca o sino só por ShipControls. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra11",timeoutTicks=3100)
    public static void marujos(GameTestHelper test) {
        if(skip(test,"marujos")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        var plan=steered();
        plan.put(2,4,-2,part(Rig.BILGE_PUMP,Direction.EAST));
        plan.put(-2,4,-2,part(Rig.SHIP_BELL,Direction.NORTH));
        var brig=Yard.rigged();
        var ship=new ServerSubLevel[2];
        var wheel=new BlockPos[1];
        double[] s=new double[8];
        run(test,2700,t->{
            if(t==0) {
                ship[0]=Yard.launch(l,new BlockPos(200,63,220),plan.blocks);
                ship[1]=Yard.launch(l,new BlockPos(270,63,220),brig.blocks);
            }
            if(t==10) {
                wheel[0]=steer(l,ship[0],plan);
                var none=ShipControls.hang(l,at(ship[0],plan,0,13,-1),ForeAft.JIB.cut(),5,6,0xffffff,Direction.NORTH);
                test.assertTrue(none!=null,"bujarrona aceita no aro");
                for(var why:new String[]{ShipControls.hang(l,at(ship[0],plan,0,13,-1),ForeAft.GAFF.cut(),6,8,0xffffff,Direction.NORTH),
                        ShipControls.hang(l,at(ship[0],plan,0,5,plan.bow()-3),ForeAft.JIB.cut(),5,6,0xffffff,Direction.NORTH),
                        ShipControls.hang(l,at(ship[1],brig,0,15,Yard.MASTS[0]-1),0,11,6,0xffffff,Direction.NORTH),
                        ShipControls.hang(l,at(ship[1],brig,0,23,Yard.MASTS[0]-1),3,9,6,0xffffff,Direction.NORTH),
                        ShipControls.hang(l,at(ship[1],brig,0,15,Yard.MASTS[1]-1),0,11,6,0xffffff,Direction.NORTH),
                        ShipControls.hang(l,at(ship[1],brig,0,15,Yard.MASTS[1]-1),SailingMath.STUD,3,6,0xffffff,Direction.NORTH)}) test.assertTrue(why==null,"vela: "+why);
                say("marujos: velas do barco %s",ShipControls.sails(l,ship[0]));
                test.assertTrue(ShipControls.sails(l,ship[0]).size()==2 && ShipControls.sails(l,ship[1]).size()==3,"faltou vela");
                test.assertTrue(ShipControls.find(l,ship[0],ShipControls.PUMP).size()==1 && ShipControls.find(l,ship[0],ShipControls.SWEEP).size()==4,"nao achou as pecas");
            }
            if(t<60) return;
            if(t%20==0) { ShipControls.trimAll(l,ship[0]); ShipControls.trimAll(l,ship[1]); }
            if(t==60) {
                // De través, para o lado que estiver mais perto da proa.
                double from=ShipControls.windFrom(l,wheel[0]),now=ShipControls.heading(l,wheel[0]);
                s[1]=net.minecraft.util.Mth.positiveModulo(from+(net.minecraft.util.Mth.wrapDegrees(now-from)<0?-100:100),360);
                say("marujos: vento de %.0f, proa em %.0f, rumo %.0f",from,now,s[1]);
            }
            if(t<1500) ShipControls.steer(l,wheel[0],s[1]);
            if(t>=1200 && t<1500) { s[2]+=Math.abs(net.minecraft.util.Mth.wrapDegrees(ShipControls.heading(l,wheel[0])-s[1]))/300; s[3]+=speed(ship[0])/300; }
            if(t==1500) test.assertTrue(ShipControls.astern(l,ship[0],true)==2 && ShipControls.astern(l,ship[1],true)==3,"alguem nao ouviu");
            if(t>=1900 && t<2000) { var b=ship[0].logicalPose().transformNormal(new Vector3d(0,0,-1)); var v=ship[0].latestLinearVelocity; s[4]+=(v.x*b.x+v.z*b.z)/100; }
            if(t==2000) { ShipControls.astern(l,ship[0],false); ShipControls.canvas(l,ship[0],0); }
            if(t>=2200 && t<2500) test.assertTrue(ShipControls.row(l,ShipControls.find(l,ship[0],ShipControls.SWEEP).getFirst(),1,0)==4,"remos");
            if(t>=2400 && t<2500) s[5]+=speed(ship[0])/100;
            if(t==2500) {
                test.assertTrue(ShipControls.sails(l,ship[0]).stream().allMatch(k->k.open()==0),"a vela nao recolheu");
                ShipFloodManager.fill(l,ship[0].getUniqueId().toString(),.5f);
            }
            if(t>2500) s[6]+=ShipControls.pump(l,ShipControls.find(l,ship[0],ShipControls.PUMP).getFirst());
            if(t<2700) return;
            ShipControls.ring(l,ShipControls.find(l,ship[0],ShipControls.BELL).getFirst());
            say("marujos: rumo com erro %.1f a %.2f m/s, re %.2f m/s, remando %.2f m/s, bomba tirou %.1f de agua, alagado %.2f",s[2],s[3],s[4],s[5],s[6],ShipControls.flooded(l,ship[0]));
            for(var k:ship) Basin.drop(k);
            OceanCurrents.setEnabled(true);
            test.assertTrue(s[2]<12,"nao segurou o rumo: "+s[2]);
            test.assertTrue(s[4]<-.2,"nao deu re: "+s[4]);
            test.assertTrue(s[5]>.5,"nao remou: "+s[5]);
            test.assertTrue(s[6]>1,"nao bombeou: "+s[6]);
            test.succeed();
        });
    }

    /** Cada posto num convés que balança e aderna, com vela cheia: quem chega fica até soltar. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra13",timeoutTicks=900)
    public static void bordo(GameTestHelper test) {
        if(skip(test,"bordo")) return;
        var l=test.getLevel();
        Basin.sea(l);
        OceanCurrents.setEnabled(false);
        Yard.Plan boat=Yard.boat(),brig=Yard.fitted();
        var ship=new ServerSubLevel[2];
        record Post(String name,net.neoforged.neoforge.common.util.FakePlayer who,BlockPos at,java.util.function.BooleanSupplier held) {}
        var posts=new ArrayList<Post>();
        double[] lean=new double[2];
        run(test,560,t->{
            if(t==0) { ship[0]=Yard.launch(l,new BlockPos(180,63,250),boat.blocks); ship[1]=Yard.launch(l,new BlockPos(330,63,250),brig.blocks); }
            if(t==20) { Yard.dress(l,ship[0],boat,Rotation.NONE,ForeAft.GAFF,0xffffff); Yard.dress(l,ship[1],brig,0xffffff); }
            if(t<300) return;
            for(int i=0;i<2;i++) lean[i]=Math.max(lean[i],Math.toDegrees(Math.acos(Math.clamp(ship[i].logicalPose().transformNormal(new Vector3d(0,1,0)).y,-1,1))));
            if(t==300) {
                record Try(String name,int ship,int[] from,int[] at,int[] sail,int duty) {}
                for(var k:List.of(new Try("mastro",0,new int[]{1,4,3},new int[]{0,5,-1},new int[]{0,13,-1},WinchControl.HAND),
                        new Try("remo",0,new int[]{1,4,0},new int[]{3,4,0},null,WinchControl.OAR),
                        new Try("guincho",1,new int[]{3,7,-3},new int[]{3,7,-7},new int[]{0,23,-9},WinchControl.REEF),
                        new Try("cunho",1,new int[]{-3,7,-3},new int[]{-3,7,-6},new int[]{0,15,-9},WinchControl.BRACE),
                        new Try("bomba",1,new int[]{-3,7,1},new int[]{-4,7,0},null,WinchControl.PUMP),
                        new Try("gavea",1,new int[]{0,28,-8},new int[]{0,27,-8},null,WinchControl.LOOKOUT),
                        new Try("beque",1,new int[]{-1,7,-16},new int[]{-1,6,-16},new int[]{0,7,-20},WinchControl.HEADS))) {
                    var p=k.ship==0?boat:brig;
                    var s=ship[k.ship];
                    var who=sailor(l,s,at(s,p,k.from[0],k.from[1],k.from[2]));
                    who.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    var post=at(s,p,k.at[0],k.at[1],k.at[2]);
                    var sail=k.sail==null?null:Yard.rig(l,s,p,Rotation.NONE,k.sail[0],k.sail[1],k.sail[2]);
                    var rig=k.duty==WinchControl.HAND?sail:(RigEntity)l.getBlockEntity(post);
                    if(k.duty==WinchControl.REEF || k.duty==WinchControl.BRACE) sail=SheetTool.endpoint(rig);
                    test.assertTrue(WinchControl.board(who,post,rig,sail,k.duty),k.name+" nao aceitou");
                    posts.add(new Post(k.name,who,post,()->WinchControl.occupied(rig)));
                }
                for(int i=0;i<2;i++) {
                    var p=i==0?boat:brig;
                    var wheel=i==0?at(ship[0],p,0,4,5):at(ship[1],p,0,11,13);
                    var who=sailor(l,ship[i],i==0?at(ship[0],p,0,4,3):at(ship[1],p,0,11,15));
                    who.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    l.getBlockState(wheel).useWithoutItem(l,who,new BlockHitResult(wheel.getCenter(),Direction.UP,wheel,false));
                    posts.add(new Post(i==0?"timao":"timao do brigue",who,wheel,()->((DeckWheel.Drive)l.getBlockEntity(wheel)).manned()));
                }
            }
            for(var k:posts) if(l.getBlockEntity(k.at) instanceof DeckWheel.Drive d) d.input(k.who,0); else WinchControl.input(k.who,k.at,0,0);
            if(t<560) return;
            var lost=posts.stream().filter(k->!k.held.getAsBoolean()).map(Post::name).toList();
            say("bordo: %d postos por 13 segundos, o barco inclinou ate %.0f graus e o brigue %.0f, largaram %s",posts.size(),lean[0],lean[1],lost);
            for(var k:posts) k.who.discard();
            for(var s:ship) Basin.drop(s);
            OceanCurrents.setEnabled(true);
            test.assertTrue(lost.isEmpty(),"largaram o posto: "+lost);
            test.succeed();
        });
    }

    /** Tudo que está na estante existe, tem receita ou origem, e nome nas duas línguas. */
    @GameTest(templateNamespace="minecraft",template="igloo/top",batch="manobra12",timeoutTicks=100)
    public static void estante(GameTestHelper test) {
        if(skip(test,"estante")) return;
        var made=new HashSet<Item>();
        for(var r:test.getLevel().getRecipeManager().getRecipes()) made.add(r.value().getResultItem(test.getLevel().registryAccess()).getItem());
        var bad=new ArrayList<String>();
        for(var name:ShipSection.items()) {
            var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("sableseas:"+name));
            if(item==Items.AIR) bad.add(name+" nao existe");
            else if(!made.contains(item)) bad.add(name+" sem receita");
            if(item instanceof BlockItem b && b.getBlock().defaultBlockState().getDrops(new net.minecraft.world.level.storage.loot.LootParams.Builder(test.getLevel())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,Vec3.ZERO)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL,ItemStack.EMPTY)).isEmpty()) bad.add(name+" nao cai ao quebrar");
        }
        say("estante: %d itens, problemas %s",ShipSection.items().size(),bad);
        test.assertTrue(bad.isEmpty(),"estante: "+bad);
        test.succeed();
    }
}
