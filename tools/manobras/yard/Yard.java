package com.toin.piratesableseas.navigation;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import org.joml.Vector3d;

/** Navios como um jogador faria: casco de tábuas de um bloco, conveses, cabine, mastros e tralha. A proa olha para o norte. */
public final class Yard {
    private Yard() {}

    /** Blocos, a altura do topo do convés a partir do fundo e o que mais a prova precisa saber. */
    public static final class Plan {
        public final String name;
        public final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        public final int length,beam,depth;
        Plan(String name,int length,int beam,int depth) { this.name=name; this.length=length; this.beam=beam; this.depth=depth; }
        public void put(int x,int y,int z,Block b) { put(x,y,z,b.defaultBlockState()); }
        public void put(int x,int y,int z,BlockState s) { blocks.put(new BlockPos(x,y,z),s); }
        public void clear(int x,int y,int z) { blocks.remove(new BlockPos(x,y,z)); }
        public boolean has(int x,int y,int z) { return blocks.containsKey(new BlockPos(x,y,z)); }
        /** O mesmo navio com a proa virada. */
        public Map<BlockPos,BlockState> turned(Rotation r) {
            var map=new LinkedHashMap<BlockPos,BlockState>();
            for(var e:blocks.entrySet()) map.put(e.getKey().rotate(r),e.getValue().rotate(r));
            return map;
        }
        int bow() { return -length/2; }
        int stern() { return bow()+length-1; }
        /** Meia boca: proa em curva, meio cheio, popa mais fina, fundo mais estreito. */
        int half(int y,int z) {
            double t=(z-bow())/(double)(length-1);
            double plan=t<.32?Math.pow(t/.32,.55):t<.85?1:1-.35*(t-.85)/.15;
            double section=beam<5?1:y==0?.55:y==1?.78:y==2?.92:1;
            return Math.max(0,(int)Math.round(beam/2*plan*section));
        }
        boolean hull(int x,int y,int z) { return y>=0 && y<depth && z>=bow() && z<=stern() && Math.abs(x)<=half(y,z); }
        boolean shell(int x,int y,int z) {
            return hull(x,y,z) && !(hull(x+1,y,z) && hull(x-1,y,z) && hull(x,y,z+1) && hull(x,y,z-1) && hull(x,y-1,z));
        }
    }

    static Plan hull(String name,int length,int beam,int depth,int... decks) {
        var p=new Plan(name,length,beam,depth);
        for(int y=0;y<depth;y++) for(int z=p.bow();z<=p.stern();z++) for(int x=-beam/2;x<=beam/2;x++) {
            if(!p.hull(x,y,z)) continue;
            int level=y;
            boolean deck=y==depth-1 || Arrays.stream(decks).anyMatch(d->d==level);
            if(p.shell(x,y,z)) p.put(x,y,z,y==0?Blocks.DARK_OAK_PLANKS:y==depth-1?Blocks.STRIPPED_SPRUCE_LOG:Blocks.SPRUCE_PLANKS);
            else if(deck) p.put(x,y,z,Blocks.OAK_PLANKS);
        }
        return p;
    }
    /** Borda falsa de tábua com cerca em cima, e a escotilha com escada. */
    static void fittings(Plan p,boolean fence) {
        int d=p.depth;
        for(int z=p.bow();z<=p.stern();z++) for(int x=-p.beam/2;x<=p.beam/2;x++) {
            if(!p.hull(x,d-1,z)) continue;
            boolean edge=!p.hull(x+1,d-1,z) || !p.hull(x-1,d-1,z) || !p.hull(x,d-1,z+1) || !p.hull(x,d-1,z-1);
            if(!edge) continue;
            p.put(x,d,z,Blocks.DARK_OAK_PLANKS);
            if(fence) p.put(x,d+1,z,Blocks.DARK_OAK_FENCE);
        }
        if(d<5) return;
        for(int y=1;y<d;y++) { p.put(0,y,2,Blocks.STRIPPED_SPRUCE_LOG); p.put(0,y,1,Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.NORTH)); }
    }
    static void cabin(Plan p,int from,int floors) {
        int d=p.depth;
        for(int f=0;f<floors;f++) for(int z=from+f*3;z<=p.stern();z++) for(int x=-p.beam/2;x<=p.beam/2;x++) {
            if(!p.hull(x,d-1,z)) continue;
            boolean edge=!p.hull(x+1,d-1,z) || !p.hull(x-1,d-1,z) || z==from+f*3 || z==p.stern();
            int y=d+f*4;
            if(edge) for(int i=0;i<3;i++) p.put(x,y+i,z,i==1 && (x+z)%3==0?Blocks.GLASS_PANE:Blocks.SPRUCE_PLANKS);
            p.put(x,y+3,z,Blocks.OAK_PLANKS);
            if(edge && f==floors-1) p.put(x,y+4,z,Blocks.DARK_OAK_FENCE);
        }
        p.clear(0,d,from); p.clear(0,d+1,from);
    }
    /** Mastro de toras com pano de lã, do jeito que quem não usa o aparelho do mod faz. */
    static void woolMast(Plan p,int z,int high,int width,int height) {
        for(int y=p.depth;y<p.depth+high;y++) p.put(0,y,z,Blocks.STRIPPED_OAK_LOG);
        int top=p.depth+high-2;
        for(int x=-width/2;x<=width/2;x++) {
            p.put(x,top,z-1,Blocks.OAK_FENCE);
            for(int i=1;i<=height;i++) p.put(x,top-i,z-1,Blocks.WHITE_WOOL);
        }
    }
    static void clutter(Plan p) {
        int d=p.depth;
        for(int i=0;i<3;i++) { p.put(-1,1,i*2-4,Blocks.CHEST); p.put(1,1,i*2-4,Blocks.BARREL); }
        p.put(-1,1,6,Blocks.CRAFTING_TABLE); p.put(1,1,6,Blocks.FURNACE); p.put(1,1,7,Blocks.ANVIL); p.put(-1,1,7,Blocks.GRINDSTONE);
        for(int z=p.bow()+4;z<p.stern();z+=6) for(int s=-1;s<=1;s+=2) if(p.has(s*p.half(d-1,z),d+1,z)) p.put(s*p.half(d-1,z),d+2,z,Blocks.LANTERN);
    }
    static Block mod(String id) { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); }
    static void guns(Plan p,int y,int from,int to) {
        for(int z=from;z<=to;z+=4) for(int s=-1;s<=1;s+=2) {
            int edge=p.half(p.depth-1,z);
            for(int i=0;i<4;i++) {
                var b=mod("createbigcannons:cast_iron_cannon_"+(i==3?"end":i==2?"chamber":"barrel"));
                p.put(s*(edge-i),y+1,z,b==Blocks.AIR?Blocks.IRON_BLOCK:b);
            }
            p.put(s*(edge-2),y,z,Blocks.STRIPPED_DARK_OAK_LOG);
        }
    }

    public static Plan sloop() {
        var p=hull("chalupa",17,7,4);
        fittings(p,true);
        cabin(p,4,1);
        woolMast(p,-2,12,7,7);
        return p;
    }
    /** Barco pequeno de toras, 10 x 7 x 4 de casco, mastro de 14 com vergas de 5 e de 13: as medidas de um navio de jogador de verdade. */
    public static Plan cutter() {
        var p=new Plan("barquinho",10,7,4);
        int[][] layers={{8,1},{9,2},{10,3},{10,3}};
        for(int y=0;y<4;y++) for(int z=0;z<layers[y][0];z++) for(int x=-layers[y][1];x<=layers[y][1];x++) {
            int l=layers[y][0],w=layers[y][1];
            if((z==0 || z==l-1) && Math.abs(x)==w && w>1) continue;
            boolean edge=y==0 || y==3 || z==0 || z==l-1 || Math.abs(x)==w || (z==1 || z==l-2) && Math.abs(x)==w-1;
            if(edge) p.put(x,y,z-5,Blocks.OAK_LOG);
        }
        for(int z=0;z<10;z++) for(int s=-1;s<=1;s+=2) p.put(s*(z==0 || z==9?2:3),4,z-5,Blocks.OAK_WOOD);
        for(int x=-1;x<=1;x++) p.put(x,4,4,Blocks.OAK_WOOD);
        for(int i=0;i<5;i++) p.put(0,4,-5-i,Blocks.OAK_LOG);
        for(int y=4;y<18;y++) p.put(0,y,-1,Rig.MAST.block.get());
        for(int x=-2;x<=2;x++) p.put(x,10,-2,Rig.YARD.block.get());
        for(int x=-6;x<=6;x++) p.put(x,17,-2,Rig.YARD.block.get());
        p.put(-1,4,-1,Rig.SAIL_WINCH.block.get()); p.put(1,4,-1,Rig.SAIL_WINCH.block.get());
        p.put(0,4,2,Rig.WHEEL.get()); p.put(2,4,3,Rig.SAIL_LOFT.block.get());
        return p;
    }
    public static Plan brig(String name) {
        var p=hull(name,33,11,7,3);
        fittings(p,true);
        cabin(p,8,2);
        woolMast(p,-8,16,9,9);
        woolMast(p,2,19,11,11);
        clutter(p);
        return p;
    }
    public static Plan galleon() {
        var p=hull("galeao",45,15,9,3,6);
        fittings(p,true);
        cabin(p,11,3);
        woolMast(p,-13,18,11,10);
        woolMast(p,-1,23,15,13);
        woolMast(p,10,17,11,9);
        clutter(p);
        guns(p,9,-10,6);
        return p;
    }
    public static Plan plan(String kind) {
        return switch(kind) {
            case "casco_vazio" -> hull(kind,33,11,7);
            case "chalupa" -> sloop();
            case "barquinho" -> cutter();
            case "brigue" -> brig(kind);
            case "brigue_canhoes" -> { var p=brig(kind); guns(p,7,-10,4); yield p; }
            case "brigue_pedra" -> { var p=brig(kind); for(int z=p.bow();z<=p.stern();z++) for(int x=-5;x<=5;x++) if(p.shell(x,0,z) || p.hull(x,1,z) && !p.shell(x,1,z) && !p.has(x,1,z)) p.put(x,p.shell(x,0,z)?0:1,z,Blocks.COBBLESTONE); yield p; }
            // Portinholas abertas na coberta de baixo, sem canhão tapando.
            case "brigue_portinholas" -> { var p=brig(kind); for(int z=-10;z<=6;z+=4) for(int s=-1;s<=1;s+=2) p.clear(s*p.half(4,z),4,z); yield p; }
            // Cheio por dentro, como quem faz uma estátua de navio.
            case "brigue_macico" -> { var p=brig(kind); for(int y=0;y<p.depth;y++) for(int z=p.bow();z<=p.stern();z++) for(int x=-5;x<=5;x++) if(p.hull(x,y,z) && !p.has(x,y,z)) p.put(x,y,z,Blocks.SPRUCE_PLANKS); yield p; }
            case "brigue_furado" -> { var p=brig(kind); p.clear(2,0,3); yield p; }
            case "brigue_cobre" -> { var p=brig(kind); for(var e:p.blocks.entrySet()) if(e.getKey().getY()<3 && e.getValue().is(Blocks.SPRUCE_PLANKS)) e.setValue(Blocks.WAXED_CUT_COPPER.defaultBlockState()); yield p; }
            case "galeao" -> galleon();
            default -> throw new IllegalArgumentException(kind);
        };
    }

    /** Barco de um mastro com aro e estai, sem velas ainda. O casco tem as medidas do navio do Toin, com proa e popa. */
    public static Plan boat() {
        var p=hull("barco",15,7,4);
        for(int z=p.bow();z<=p.stern();z++) for(int x=-3;x<=3;x++) {
            if(!p.hull(x,3,z)) continue;
            boolean edge=!p.hull(x+1,3,z) || !p.hull(x-1,3,z) || !p.hull(x,3,z+1) || !p.hull(x,3,z-1);
            if(edge) p.put(x,4,z,Blocks.DARK_OAK_SLAB);
        }
        for(int i=1;i<=4;i++) p.put(0,4,p.bow()-i+1,Blocks.STRIPPED_SPRUCE_LOG);
        p.put(0,5,p.bow()-3,Rig.STAY.block.get());
        for(int y=4;y<=14;y++) p.put(0,y,-1,Rig.MAST.block.get());
        p.put(0,13,-1,Rig.MAST_HOOP.block.get());
        p.put(0,15,-1,Rig.WIND_CHICKEN.block.get());
        p.put(0,4,5,Rig.WHEEL.get());
        p.put(-2,4,1,Rig.CLEAT.block.get());
        p.put(2,4,1,Rig.SAIL_WINCH.block.get());
        for(int z=-4;z<=4;z++) p.put(0,-1,z,Rig.KEEL.block.get());
        p.put(-2,4,-3,Blocks.LANTERN); p.put(2,4,-3,Blocks.LANTERN);
        for(int z:new int[]{0,3}) for(int s=-1;s<=1;s+=2)
            p.put(s*3,4,z,Rig.SWEEP.block.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,s>0?Direction.EAST:Direction.WEST));
        return p;
    }
    static final int[] MASTS={-8,4};
    /** Brigue com o aparelho do mod: dois mastros, duas vergas em cada um, guincho e cunho no convés. */
    public static Plan rigged() {
        var p=hull("brigue_de_verga",33,11,7,3);
        fittings(p,true);
        cabin(p,10,1);
        for(int z:MASTS) {
            for(int y=7;y<=26;y++) p.put(0,y,z,Rig.MAST.block.get());
            for(int y:new int[]{15,23}) for(int x=-5;x<=5;x++) p.put(x,y,z-1,Rig.YARD.block.get());
            p.put(-3,7,z+2,Rig.CLEAT.block.get()); p.put(3,7,z+2,Rig.CLEAT.block.get());
            p.put(-3,7,z+1,Rig.SAIL_WINCH.block.get()); p.put(3,7,z+1,Rig.SAIL_WINCH.block.get());
        }
        p.put(0,27,4,Rig.WIND_CHICKEN.block.get());
        p.put(0,11,13,Rig.WHEEL.get());
        for(int z=-12;z<=12;z++) p.put(0,-1,z,Rig.KEEL.block.get());
        return p;
    }
    static BlockState part(Rig kind,Direction facing) { return kind.block.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,facing); }
    /** O brigue com todas as peças de proa e de convés no lugar. */
    public static Plan fitted() {
        var p=rigged();
        var n=Direction.NORTH;
        int bow=p.bow();
        for(int z=bow+1;z>=bow-4;z--) p.put(0,7,z,part(Rig.BOWSPRIT,n).setValue(Fittings.ON,z==bow-4));
        p.clear(0,8,bow); p.clear(0,8,bow+1);
        for(int s=-1;s<=1;s+=2) {
            var side=s>0?Direction.EAST:Direction.WEST;
            // Passagem do convés para o beque.
            p.clear(s,7,bow+1); p.clear(s,8,bow+1);
            p.put(s,6,bow,part(Rig.BEAKHEAD,n)); p.put(s,6,bow-1,part(Rig.BEAKHEAD,n));
            p.put(s*3,5,bow+4,com.toin.piratesableseas.registry.ModBlocks.HAWSEHOLE.get().defaultBlockState().setValue(BlockStateProperties.AXIS,Direction.Axis.X));
            for(int z:new int[]{-5,1,7}) p.put(s*5,7,z,part(Rig.SCUPPER,side));
            for(int z:new int[]{-6,-1,5}) p.put(s*6,5,z,part(Rig.FENDER,side));
            p.put(s*4,7,-3,part(Rig.BOLLARD,n)); p.put(s*4,7,8,part(Rig.BOLLARD,n));
            p.put(s*5,8,2,part(Rig.DAVIT,side));
            p.put(s*5,9,-2,part(Rig.SHIP_LANTERN,side).setValue(Fittings.STYLE,s>0?2:1));
        }
        for(int y=0;y<=3;y++) p.put(0,y,bow-1,part(Rig.CUTWATER,n));
        p.put(0,6,bow-1,part(Rig.FIGUREHEAD,n)); p.put(0,5,bow-1,Blocks.DARK_OAK_PLANKS); p.put(0,4,bow-1,part(Rig.CUTWATER,n));
        p.put(-4,7,0,part(Rig.BILGE_PUMP,Direction.WEST));
        p.put(2,7,9,part(Rig.SHIP_BELL,n));
        p.put(0,27,MASTS[0],Rig.CROWS_NEST.block.get());
        p.put(0,11,13,Rig.WHEEL.get().defaultBlockState().setValue(DeckWheel.FACING,Direction.SOUTH));
        p.put(1,11,12,part(Rig.BINNACLE,n));
        p.put(0,12,p.stern(),part(Rig.SHIP_LANTERN,Direction.SOUTH).setValue(Fittings.STYLE,3));
        return p;
    }
    /** As velas do brigue e a bujarrona na ponta do gurupés. */
    static List<RigEntity> dress(ServerLevel l,ServerSubLevel ship,Plan p,int color) {
        var all=square(l,ship,p,Rotation.NONE,color);
        var jib=rig(l,ship,p,Rotation.NONE,0,7,p.bow()-4);
        hang(jib,ForeAft.JIB.cut(),7,9,color,Direction.NORTH);
        all.add(jib);
        for(int s=-1;s<=1;s+=2) { var d=rig(l,ship,p,Rotation.NONE,s*5,8,2); d.stowed=(s>0?net.minecraft.world.item.Items.OAK_BOAT:net.minecraft.world.item.Items.SPRUCE_CHEST_BOAT).getDefaultInstance(); d.sync(); }
        return all;
    }
    /** O bloco do plano depois de montado no navio. */
    public static BlockPos find(ServerSubLevel ship,Plan p,Rotation r,int x,int y,int z) {
        int mx=99,my=99,mz=99;
        for(var q:p.blocks.keySet()) { var t=q.rotate(r); mx=Math.min(mx,t.getX()); my=Math.min(my,t.getY()); mz=Math.min(mz,t.getZ()); }
        return corner(ship).offset(new BlockPos(x,y,z).rotate(r)).offset(-mx,-my,-mz);
    }
    static RigEntity rig(ServerLevel l,ServerSubLevel ship,Plan p,Rotation r,int x,int y,int z) { return (RigEntity)l.getBlockEntity(find(ship,p,r,x,y,z)); }
    /** Vela já no lugar e aberta, como o jogador deixaria. */
    static void hang(RigEntity r,int cut,int w,int h,int color,Direction bow) {
        r.cut=cut; r.width=w; r.height=h; r.color=color; r.material=1;
        r.hungAt=r.getLevel().getGameTime(); r.hasSail=true; r.auto=true; r.damage=0;
        r.opening=r.target=60; r.angle=r.trimTarget=0;
        if(ForeAft.is(cut)) {
            r.getLevel().setBlock(r.getBlockPos(),r.getBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,bow),2);
            r.reverseMount=false; r.measured=false;
            var stay=ForeAft.of(cut).stay?RigFit.stay(r.getLevel(),r.getBlockPos(),bow.getOpposite()):null;
            r.rake=stay==null?0:stay.rake();
        } else { r.reverseMount=r.supportFacing()!=bow; r.measured=true; r.blocked=false; }
        r.sync();
    }
    static void line(RigEntity deck,RigEntity sail,int arm) { deck.offset=sail.getBlockPos().subtract(deck.getBlockPos()); deck.rigging.arm=arm; deck.sync(); }
    /** Velas do barco: a grande, do tipo pedido, e a bujarrona. */
    static void dress(ServerLevel l,ServerSubLevel ship,Plan p,Rotation r,ForeAft main,int color) {
        var bow=r.rotate(Direction.NORTH);
        int h=main==ForeAft.LATEEN || main==ForeAft.CLAW?8:8,w=main==ForeAft.LATEEN?7:main==ForeAft.CLAW?7:main==ForeAft.BERMUDA?7:6;
        var hoop=rig(l,ship,p,r,0,13,-1);
        hang(hoop,main.cut(),w,h,color,bow);
        hang(rig(l,ship,p,r,0,5,p.bow()-3),ForeAft.JIB.cut(),6,7,color,bow);
        line(rig(l,ship,p,r,-2,4,1),hoop,1);
        line(rig(l,ship,p,r,2,4,1),hoop,1);
    }
    static List<RigEntity> square(ServerLevel l,ServerSubLevel ship,Plan p,Rotation r,int color) {
        var bow=r.rotate(Direction.NORTH);
        var all=new ArrayList<RigEntity>();
        for(int z:MASTS) for(int y:new int[]{15,23}) {
            var yard=rig(l,ship,p,r,0,y,z-1);
            hang(yard,y==15?0:3,y==15?11:9,6,color,bow);
            line(rig(l,ship,p,r,y==15?-3:3,7,z+2),yard,y==15?1:-1);
            line(rig(l,ship,p,r,y==15?-3:3,7,z+1),yard,1);
            if(y==15) yard.stud=3;
            all.add(yard);
        }
        return all;
    }

    /** o fica no fundo do casco. Montar dentro da água deixa um buraco no mar, então use a altura da superfície. */
    public static ServerSubLevel launch(ServerLevel l,BlockPos o,Map<BlockPos,BlockState> blocks) {
        int[] a={99,99,99,-99,-99,-99};
        for(var p:blocks.keySet()) {
            a[0]=Math.min(a[0],p.getX()); a[1]=Math.min(a[1],p.getY()); a[2]=Math.min(a[2],p.getZ());
            a[3]=Math.max(a[3],p.getX()); a[4]=Math.max(a[4],p.getY()); a[5]=Math.max(a[5],p.getZ());
        }
        var base=o.above(-a[1]);
        for(var e:blocks.entrySet()) l.setBlock(base.offset(e.getKey()),e.getValue(),2|16);
        var list=blocks.keySet().stream().map(base::offset).toList();
        return (ServerSubLevel)SubLevelAssemblyHelper.assembleBlocks(l,list.getFirst(),list,new BoundingBox3i(base.offset(a[0],a[1],a[2]),base.offset(a[3],a[4],a[5])));
    }
    /** Canto mínimo do casco no plot, para achar um bloco do plano depois de montado. */
    public static BlockPos corner(ServerSubLevel ship) { var b=ship.getPlot().getBoundingBox(); return new BlockPos(b.minX(),b.minY(),b.minZ()); }
    /** Altura do mar no casco, em blocos acima do fundo dele. */
    public static double waterline(ServerSubLevel ship,double sea) {
        var p=ship.logicalPose().position();
        return ship.logicalPose().transformPositionInverse(new Vector3d(p.x(),sea,p.z())).y-ship.getPlot().getBoundingBox().minY();
    }
}
