package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

/** Cenas das velas novas, dos postos do convés e da ré, num oceano de verdade. */
@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class ManeuverGallery {
    private static final String SCENE=System.getProperty("sableseas.maneuverScene","");
    private static final long BORN=System.nanoTime();
    private static final ForeAft[] FLEET=ForeAft.values();
    private static final int[] DYES={0xf4e7c8,0x9c2f2a,0xd9c07a,0x2f4f7f,0xb5562c,0xf4e7c8,0x7a2f4a,0x3d6b4f,0xe8d9b0};
    private static boolean entered,built,person;
    private static volatile String wanted;
    private static volatile Consumer<Minecraft> client;
    private static long begun=-1,done=Long.MAX_VALUE;
    private static BlockPos sea;
    private static final List<ServerSubLevel> ships=new ArrayList<>();
    private static final List<Yard.Plan> plans=new ArrayList<>();
    private static int subject;
    private static Rotation turn=Rotation.NONE;
    private static Vec3 eye=Vec3.ZERO,aim=Vec3.ZERO;
    private static boolean filming;
    private static Vec3 tripod;
    private static final TreeMap<Long,List<Consumer<ServerLevel>>> script=new TreeMap<>();
    static void say(String text) { System.out.println("MANOBRA "+text); }
    private static void at(long tick,Consumer<ServerLevel> act) { script.computeIfAbsent(tick,k->new ArrayList<>()).add(act); }
    private static void shot(long tick,String name) { at(tick,l->wanted=name); }
    private static void on(long tick,Consumer<Minecraft> act) { at(tick,l->client=act); }
    /** Câmera em metros a partir do navio: boreste, altura sobre o mar, para a proa. */
    private static void look(long tick,int ship,double ex,double ey,double ez,double ax,double ay,double az) {
        at(tick,l->{ subject=ship; eye=new Vec3(ex,ey,ez); aim=new Vec3(ax,ay,az); filming=true; tripod=null; });
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        if(SCENE.isEmpty()) return;
        var mc=Minecraft.getInstance();
        if(System.nanoTime()-BORN>1_900_000_000_000L) { say("tempo esgotado"); mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        if(!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            mc.createWorldOpenFlows().createFreshLevel("Manobras-"+System.currentTimeMillis(),
                    new LevelSettings("Manobras",GameType.CREATIVE,false,Difficulty.NORMAL,true,new GameRules(),WorldDataConfiguration.DEFAULT),
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if(mc.player==null) return;
        if(!person) mc.options.hideGui=true;
        var act=client;
        if(act!=null) { client=null; act.accept(mc); }
        if(lessons>=0) lessons(mc);
        var name=wanted;
        if(name!=null) {
            wanted=null;
            Screenshot.grab(mc.gameDirectory,SCENE+"-"+name+".png",mc.getMainRenderTarget(),c->say("foto "+name+" fps "+mc.getFps()));
        }
        if(done==0 && lessons<0) {
            // Fechar com chunk ainda nascendo às vezes prende o próprio Minecraft num laço. As fotos já estão no disco.
            var end=new Thread(()->{ try { Thread.sleep(40_000); } catch(InterruptedException stop) { return; } say("saiu sem esperar o mundo fechar"); Runtime.getRuntime().halt(0); },"fim da cena");
            end.setDaemon(true); end.start();
            mc.stop();
        }
    }
    @SubscribeEvent public static void server(ServerTickEvent.Post event) {
        if(SCENE.isEmpty()) return;
        var level=event.getServer().overworld();
        var players=event.getServer().getPlayerList().getPlayers();
        if(players.isEmpty()) return;
        var player=players.getFirst();
        if(!built) {
            built=true;
            for(var rule:List.of(GameRules.RULE_DOMOBSPAWNING,GameRules.RULE_WEATHER_CYCLE,GameRules.RULE_DAYLIGHT)) level.getGameRules().getRule(rule).set(false,event.getServer());
            level.setDayTime(2800);
            var found=level.findClosestBiome3d(x->x.is(BiomeTags.IS_DEEP_OCEAN),new BlockPos(1866,60,3),6000,64,64);
            sea=found==null?new BlockPos(1866,63,3):found.getFirst().atY(63);
            say("mar em "+sea);
            level.getServer().tickRateManager().setTickRate(Float.parseFloat(System.getProperty("sableseas.rate","20")));
            player.setGameMode(GameType.SPECTATOR);
            player.teleportTo(level,sea.getX(),84,sea.getZ(),0,20);
            begun=level.getGameTime();
            scene();
            return;
        }
        long t=level.getGameTime()-begun;
        while(!script.isEmpty() && script.firstKey()<=t) for(var act:script.pollFirstEntry().getValue()) {
            try { act.accept(level); } catch(RuntimeException broken) { say("cena falhou "+broken); broken.printStackTrace(); done=0; }
        }
        if(filming && subject<ships.size() && !ships.get(subject).isRemoved()) film(level,player);
        if(script.isEmpty()) done=0;
    }
    private static Vec3 around(ServerSubLevel ship,Vec3 off) {
        var bow=turn.rotate(Direction.NORTH);
        var f=ship.logicalPose().transformNormal(new Vector3d(bow.getStepX(),0,bow.getStepZ()));
        double k=Math.max(.01,Math.hypot(f.x,f.z)),fx=f.x/k,fz=f.z/k;
        var p=ship.logicalPose().position();
        return new Vec3(p.x()+fx*off.z-fz*off.x,63+off.y,p.z()+fz*off.z+fx*off.x);
    }
    /** Câmera parada no lugar em que estava em relação ao navio neste tick, seguindo o navio só com o olhar. */
    private static void still(long tick,double ex,double ey,double ez,double ax,double ay,double az) {
        at(tick,l->{ subject=0; eye=new Vec3(ex,ey,ez); aim=new Vec3(ax,ay,az); filming=true; tripod=around(ships.get(0),eye); });
    }
    private static void film(ServerLevel level,ServerPlayer player) {
        var from=tripod!=null?tripod:around(ships.get(subject),eye);
        var d=around(ships.get(subject),aim).subtract(from);
        player.teleportTo(level,from.x,from.y-player.getEyeHeight(),from.z,(float)Math.toDegrees(Math.atan2(-d.x,d.z)),(float)-Math.toDegrees(Math.atan2(d.y,Math.hypot(d.x,d.z))));
    }
    private static int put(ServerLevel l,Yard.Plan p,double dx,double dz) {
        ships.add(Yard.launch(l,sea.offset((int)dx,0,(int)dz),p.blocks));
        plans.add(p);
        return ships.size()-1;
    }
    private static RigEntity rig(ServerLevel l,int ship,int x,int y,int z) { return Yard.rig(l,ships.get(ship),plans.get(ship),Rotation.NONE,x,y,z); }
    private static BlockPos find(int ship,int x,int y,int z) { return Yard.find(ships.get(ship),plans.get(ship),Rotation.NONE,x,y,z); }

    private static void scene() {
        switch(SCENE) {
            case "frota" -> fleet();
            case "re" -> astern();
            case "postos" -> stations();
            case "filme" -> movie();
            case "molde" -> loft();
            case "cutelo" -> studs();
            default -> say("cena desconhecida "+SCENE);
        }
    }
    /** Um barco com cada vela, lado a lado, e um retrato de cada um. */
    private static void fleet() {
        at(160,l->{ for(int i=0;i<FLEET.length;i++) put(l,Yard.boat(),(i%5-2)*30+(i/5)*15,(i/5)*34); });
        at(180,l->{ for(int i=0;i<FLEET.length;i++) {
            var k=FLEET[i];
            Yard.dress(l,ships.get(i),plans.get(i),Rotation.NONE,k.stay?ForeAft.GAFF:k,DYES[i]);
            if(k==ForeAft.STAYSAIL) Yard.hang(rig(l,i,0,5,plans.get(i).bow()-3),k.cut(),7,8,DYES[i],Direction.NORTH);
        } });
        look(181,2,-70,34,34,8,3,-14);
        shot(330,"todos");
        look(340,2,10,20,62,0,5,-14);
        shot(380,"todos2");
        for(int i=0;i<FLEET.length;i++) {
            look(400+i*70,i,-15,8,-7,0,8,0);
            shot(455+i*70,"vela-"+FLEET[i].name().toLowerCase(Locale.ROOT));
        }
        at(1040,l->{ for(int i=0;i<FLEET.length;i++) for(var r:Arrays.asList(rig(l,i,0,13,-1),rig(l,i,0,5,plans.get(i).bow()-3))) if(r!=null) { r.target=r.opening=i%2==0?0:28; r.sync(); } });
        look(1041,2,-50,24,30,4,4,-12);
        shot(1120,"recolhidas");
        look(1130,2,-14,8,-6,0,8,0); shot(1190,"latina-recolhida");
        look(1200,0,-14,8,-6,0,8,0); shot(1260,"carangueja-recolhida");
        at(1270,l->{});
    }
    /** Brigue de vento em popa: os cutelos abrem sozinhos nas pontas das vergas. */
    private static void studs() {
        at(160,l->{
            // A proa que fica mais a favor do vento desta hora.
            var w=Navigation.wind(l,sea);
            for(var r:Rotation.values()) if(tail(w,r)>tail(w,turn)) turn=r;
            say("proa "+turn.rotate(Direction.NORTH)+", vento "+w);
            ships.add(Yard.launch(l,sea,Yard.rigged().turned(turn))); plans.add(Yard.rigged());
        });
        at(180,l->Yard.square(l,ships.getFirst(),plans.getFirst(),turn,0xf4e7c8));
        look(181,0,15,13,25,0,13,0);
        for(int i=0;i<5;i++) shot(200+i*12,"abrindo"+i);
        shot(330,"proa");
        look(340,0,-18,15,-24,0,13,0);
        shot(400,"popa");
        at(404,l->{ for(int z:Yard.MASTS) { var r=Yard.rig(l,ships.getFirst(),plans.getFirst(),turn,0,15,z-1); say(String.format(Locale.ROOT,"cutelo aberto %d de %d, area %.0f",r.studOpen,RigEntity.STUD_TIME,r.area())); } });
        at(410,l->{});
    }
    private static double tail(SailingMath.Wind w,Rotation r) { var d=r.rotate(Direction.NORTH); return w.x()*d.getStepX()+w.z()*d.getStepZ(); }
    private static void astern() {
        at(160,l->put(l,Yard.rigged(),0,0));
        at(180,l->Yard.square(l,ships.getFirst(),plans.getFirst(),Rotation.NONE,0xf4e7c8));
        look(181,0,24,13,24,0,13,0);
        shot(420,"avante");
        at(430,l->say("ouviram "+Navigation.order(l,find(0,0,11,13),true)));
        for(int i=0;i<4;i++) shot(440+i*10,"virando"+i);
        shot(520,"re1");
        look(530,0,22,16,-24,0,13,-2);
        shot(620,"re2");
        look(640,0,-7,30,-22,0,14,-6);
        shot(700,"re3");
        at(710,l->{});
    }
    // ------------------------------------------------------------ primeira pessoa
    private static ServerPlayer hero(ServerLevel l) { return l.getServer().getPlayerList().getPlayers().getFirst(); }
    private static void hold(Minecraft mc,KeyMapping key,boolean down) { key.setDown(down); }
    /** O jogador de pé num bloco do convés, com a tela dele. */
    private static void stand(ServerLevel l,int ship,int x,int y,int z) {
        filming=false;
        var p=hero(l);
        p.setGameMode(GameType.CREATIVE);
        var at=ships.get(ship).logicalPose().transformPosition(Vector3dOf(find(ship,x,y,z)));
        p.getAbilities().flying=false; p.onUpdateAbilities();
        p.teleportTo(l,at.x,at.y+.5,at.z,0,0);
    }
    private static Vector3d Vector3dOf(BlockPos p) { return new Vector3d(p.getX()+.5,p.getY(),p.getZ()+.5); }
    private static void show(boolean on) { person=on; client=mc->{ mc.options.hideGui=!on; mc.options.setCameraType(CameraType.FIRST_PERSON); }; }
    private static void stations() {
        at(160,l->{ put(l,Yard.boat(),-40,0); put(l,Yard.rigged(),20,0); });
        at(180,l->{ Yard.dress(l,ships.get(0),plans.get(0),Rotation.NONE,ForeAft.GAFF,0xf4e7c8); Yard.square(l,ships.get(1),plans.get(1),Rotation.NONE,0xf4e7c8); });
        look(181,0,-24,14,14,0,6,0);
        shot(230,"barco");
        // Mastro da carangueja.
        at(240,l->{ stand(l,0,1,4,3); show(true); });
        at(243,l->say("mastro "+WinchControl.board(hero(l),find(0,0,5,-1),rig(l,0,0,13,-1),rig(l,0,0,13,-1),WinchControl.HAND)));
        shot(249,"mastro-andando");
        shot(300,"mastro");
        on(302,mc->hold(mc,mc.options.keyRight,true)); shot(326,"mastro-escota"); on(328,mc->hold(mc,mc.options.keyRight,false));
        on(332,mc->hold(mc,mc.options.keyUp,true)); shot(343,"mastro-recolhendo"); on(345,mc->hold(mc,mc.options.keyUp,false));
        on(346,mc->hold(mc,mc.options.keyDown,true)); on(366,mc->hold(mc,mc.options.keyDown,false));
        on(352,mc->hold(mc,mc.options.keyJump,true)); on(356,mc->hold(mc,mc.options.keyJump,false)); shot(402,"mastro-re");
        on(404,mc->hold(mc,mc.options.keyShift,true)); on(410,mc->hold(mc,mc.options.keyShift,false));
        // Cunho do brigue: gira as vergas.
        at(420,l->stand(l,1,-3,7,-3));
        at(422,l->{ var c=rig(l,1,-3,7,-6); say("cunho "+WinchControl.board(hero(l),c,SheetTool.endpoint(c),WinchControl.BRACE)); });
        shot(480,"cunho");
        on(482,mc->hold(mc,mc.options.keyRight,true)); shot(504,"cunho-girando"); on(510,mc->hold(mc,mc.options.keyRight,false)); shot(530,"cunho-girado");
        on(532,mc->hold(mc,mc.options.keyDown,true)); shot(556,"cunho-re"); on(560,mc->hold(mc,mc.options.keyDown,false)); shot(600,"cunho-re2");
        on(602,mc->hold(mc,mc.options.keyShift,true)); on(608,mc->hold(mc,mc.options.keyShift,false));
        // Guincho.
        at(620,l->stand(l,1,3,7,-3));
        at(622,l->{ var c=rig(l,1,3,7,-7); WinchControl.board(hero(l),c,SheetTool.endpoint(c)); });
        shot(680,"guincho");
        on(684,mc->hold(mc,mc.options.keyShift,true)); on(690,mc->hold(mc,mc.options.keyShift,false));
        // Timão de convés: S manda dar ré.
        at(700,l->stand(l,0,0,4,6));
        at(712,l->l.getBlockState(find(0,0,4,5)).useWithoutItem(l,hero(l),new net.minecraft.world.phys.BlockHitResult(find(0,0,4,5).getCenter(),Direction.UP,find(0,0,4,5),false)));
        shot(770,"timao");
        at(774,l->{ if(l.getBlockEntity(find(0,0,4,5)) instanceof DeckWheel.Drive d) d.input(hero(l),WheelControl.command(0,WheelControl.ASTERN)); });
        shot(830,"timao-re");
        on(834,mc->hold(mc,mc.options.keyShift,true)); on(840,mc->hold(mc,mc.options.keyShift,false));
        // Vento.
        at(850,l->stand(l,0,1,4,2));
        at(853,l->WinchControl.board(hero(l),rig(l,0,0,15,-1),null,WinchControl.WEATHER));
        shot(900,"vento");
        on(904,mc->hold(mc,mc.options.keyShift,true)); on(910,mc->hold(mc,mc.options.keyShift,false));
        // Remo longo, com a vela recolhida.
        at(916,l->{ for(var r:List.of(rig(l,0,0,13,-1),rig(l,0,0,5,plans.get(0).bow()-3))) { r.target=0; r.sync(); } stand(l,0,1,4,0); });
        at(919,l->say("remo "+WinchControl.board(hero(l),rig(l,0,3,4,0),null,WinchControl.OAR)));
        shot(960,"remo");
        on(962,mc->hold(mc,mc.options.keyUp,true)); shot(990,"remo-avante"); shot(1006,"remo-avante2"); on(1008,mc->hold(mc,mc.options.keyUp,false));
        on(1012,mc->hold(mc,mc.options.keyShift,true)); on(1018,mc->hold(mc,mc.options.keyShift,false));
        at(1024,l->{});
    }
    /** A bancada com as velas de lado. */
    private static void loft() {
        at(160,l->{ hero(l).teleportTo(l,sea.getX(),100,sea.getZ(),0,20); for(int x=-3;x<=3;x++) for(int z=-3;z<=3;z++) l.setBlock(sea.offset(x,34,z),Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
            l.setBlock(sea.offset(0,35,2),Rig.SAIL_LOFT.block.get().defaultBlockState(),2); });
        at(170,l->{ var r=(RigEntity)l.getBlockEntity(sea.offset(0,35,2)); r.cut=ForeAft.GAFF.cut(); r.width=7; r.height=9; r.color=0xf4e7c8; r.sync(); });
        at(175,l->{ hero(l).setGameMode(GameType.CREATIVE); hero(l).teleportTo(l,sea.getX()+.5,98,sea.getZ()-.5,0,20); show(true); });
        at(200,l->{ var pos=sea.offset(0,35,2); l.getBlockState(pos).useWithoutItem(l,hero(l),new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),Direction.NORTH,pos,false)); });
        shot(260,"carangueja");
        for(int i=0;i<FLEET.length;i++) {
            int k=i;
            on(270+i*12,mc->click(mc,40,31+k*19+8));
            shot(278+i*12,"molde-"+FLEET[i].name().toLowerCase(Locale.ROOT));
        }
        on(400,mc->click(mc,30+92,16)); shot(420,"3d");
        on(430,mc->click(mc,30+46,16)); shot(446,"pintar");
        // Molde do cutelo e os tutoriais novos do Ponder.
        on(450,mc->click(mc,30,16)); on(454,mc->click(mc,40,214)); on(458,mc->click(mc,40,35+5*18+8)); shot(464,"cutelo");
        // O tutorial pausa o mundo, então daqui em diante quem conta é o relógio do cliente.
        on(470,mc->{ lessons=0; ponder(mc,"mast_hoop"); });
        at(480,l->{});
    }
    private static int lessons=-1;
    private static void lessons(Minecraft mc) {
        lessons++;
        switch(lessons) {
            case 190 -> wanted="ponder-vela";
            case 260 -> wanted="ponder-escota";
            case 400 -> wanted="ponder-estai";
            case 500 -> wanted="ponder-re";
            case 530 -> ponder(mc,"sweep");
            case 700 -> wanted="ponder-remo";
            case 790 -> wanted="ponder-remo-girando";
            case 800 -> { lessons=-1; mc.setScreen(null); }
        }
    }
    private static void ponder(Minecraft mc,String item) {
        var ui=net.createmod.ponder.foundation.ui.PonderUI.of(net.minecraft.resources.ResourceLocation.parse("sableseas:"+item));
        if(ui==null) { say("sem ponder "+item); return; }
        mc.setScreen(ui);
    }
    private static void click(Minecraft mc,double x,double y) {
        if(mc.screen==null) { say("sem tela"); return; }
        double scale=Math.min(1.4f,Math.min((mc.screen.width-6)/420f,(mc.screen.height-6)/230f));
        int left=(int)(mc.screen.width-420*scale)/2,top=(int)(mc.screen.height-230*scale)/2;
        mc.screen.mouseClicked(left+x*scale,top+y*scale,0);
        mc.screen.mouseReleased(left+x*scale,top+y*scale,0);
    }
    /** Quadros para o vídeo. */
    private static void movie() {
        // Um cais do outro lado, para dar para ver o navio andando para trás.
        at(60,l->{ for(int z=-70;z<=30;z++) for(int x=-21;x<=-18;x++) {
            boolean pile=z%7==0 && (x==-21 || x==-18);
            if(pile) for(int y=-16;y<=4;y++) l.setBlock(sea.offset(x,y,z),Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState(),2);
            l.setBlock(sea.offset(x,3,z),Blocks.SPRUCE_PLANKS.defaultBlockState(),2);
            if(pile && x==-18 && z%14==0) l.setBlock(sea.offset(x,5,z),Blocks.LANTERN.defaultBlockState(),2);
            if(x==-20 && Math.floorMod(z,11)==3) l.setBlock(sea.offset(x,4,z),Blocks.BARREL.defaultBlockState(),2);
        } });
        at(160,l->{ put(l,Yard.rigged(),0,0); put(l,Yard.boat(),46,-40); });
        at(180,l->{ Yard.square(l,ships.get(0),plans.get(0),Rotation.NONE,0xf4e7c8); Yard.dress(l,ships.get(1),plans.get(1),Rotation.NONE,ForeAft.GAFF,0xb5562c); });
        look(181,0,38,17,-24,0,11,0);
        int n=0;
        for(int t=300;t<560;t++) shot(t,String.format("q%04d",n++));
        // Câmera parada: o navio vem, freia e volta.
        still(296,24,11,-34,0,9,-4);
        at(350,l->Navigation.order(l,find(0,0,11,13),true));
        look(372,0,15,15,-21,0,14,-6);
        still(430,25,12,2,0,8,0);
        // Segunda parte: na pele de quem gira a verga.
        at(562,l->{ stand(l,0,-3,7,-3); show(true); });
        at(564,l->{ var c=rig(l,0,-3,7,-6); WinchControl.board(hero(l),c,SheetTool.endpoint(c),WinchControl.BRACE); });
        for(int t=566;t<720;t++) shot(t,String.format("q%04d",n++));
        on(630,mc->hold(mc,mc.options.keyUp,true)); on(650,mc->hold(mc,mc.options.keyUp,false));
        on(656,mc->hold(mc,mc.options.keyRight,true)); on(700,mc->hold(mc,mc.options.keyRight,false));
        on(722,mc->hold(mc,mc.options.keyShift,true)); on(728,mc->hold(mc,mc.options.keyShift,false));
        // Terceira: a carangueja do barco, do mastro.
        at(740,l->stand(l,1,1,4,3));
        at(742,l->WinchControl.board(hero(l),find(1,0,5,-1),rig(l,1,0,13,-1),rig(l,1,0,13,-1),WinchControl.HAND));
        for(int t=744;t<920;t++) shot(t,String.format("q%04d",n++));
        on(800,mc->hold(mc,mc.options.keyRight,true)); on(826,mc->hold(mc,mc.options.keyRight,false));
        on(836,mc->hold(mc,mc.options.keyUp,true)); on(852,mc->hold(mc,mc.options.keyUp,false));
        on(858,mc->hold(mc,mc.options.keyDown,true)); on(884,mc->hold(mc,mc.options.keyDown,false));
        on(922,mc->hold(mc,mc.options.keyShift,true)); on(928,mc->hold(mc,mc.options.keyShift,false));
        // Quarta: sem pano, no remo.
        at(932,l->{ for(var r:List.of(rig(l,1,0,13,-1),rig(l,1,0,5,plans.get(1).bow()-3))) { r.target=r.opening=0; r.sync(); } hero(l).setGameMode(GameType.SPECTATOR); show(false); });
        look(934,1,11,6,9,0,2,-2);
        for(int t=940;t<1080;t++) at(t,l->Oars.row(l,rig(l,1,3,4,0),1,0));
        for(int t=975;t<1080;t++) shot(t,String.format("q%04d",n++));
        at(1084,l->{});
    }
}
