package com.toin.piratesableseas.navigation;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="sableseas",value=Dist.CLIENT)
public final class NavigationGallery {
    static int frames;
    static boolean entered;
    static long start;
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("sableseas.gallery")) return;
        Minecraft mc=Minecraft.getInstance();
        if (start==0) start=System.nanoTime();
        if (System.nanoTime()-start>180_000_000_000L) { mc.stop(); return; }
        mc.options.pauseOnLostFocus=false;
        if (!entered && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            entered=true;
            var settings=new LevelSettings("Gallery",GameType.CREATIVE,false,Difficulty.PEACEFUL,true,
                    new GameRules(),WorldDataConfiguration.DEFAULT);
            mc.createWorldOpenFlows().createFreshLevel("Rig-"+System.currentTimeMillis(),settings,
                    new WorldOptions(771L,false,false),WorldPresets::createNormalWorldDimensions,mc.screen);
            return;
        }
        if (mc.player==null || mc.level==null || mc.getSingleplayerServer()==null) return;
        var server=mc.getSingleplayerServer();
        if (++frames==20) {
            mc.options.hideGui=true;
            server.execute(() -> {
                var l=server.overworld();
                l.setDayTime(3000);
                var p=server.getPlayerList().getPlayers().getFirst();
                origin=anchorage(l,p.blockPosition());
                for(int z=-10;z<=10;z++) {
                    int half=Math.min(4,11-Math.abs(z));
                    for(int x=-half;x<=half;x++) {
                        int edge=Math.abs(x)==half ? 1 : 0;
                        l.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.SPRUCE_PLANKS.defaultBlockState());
                        if(edge>0) l.setBlockAndUpdate(origin.offset(x,0,z),Blocks.DARK_OAK_SLAB.defaultBlockState());
                        if(Math.abs(x)==half) for(int i=1;i<=3;i++)
                            l.setBlockAndUpdate(origin.offset(x,-i,z),(i==2?Blocks.STRIPPED_OAK_LOG:Blocks.DARK_OAK_PLANKS).defaultBlockState());
                        l.setBlockAndUpdate(origin.offset(x,-4,z),Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    }
                }
                mast(l,3,12,9,6,7,4);
                mast(l,-5,9,7,4,5,3);
                place(l,-2,0,7,Rig.HELM);
                place(l,2,0,7,Rig.SAIL_LOFT);
                p.setGameMode(GameType.SPECTATOR);
                p.getAbilities().flying=true;
                p.onUpdateAbilities();
                p.teleportTo(l,origin.getX()+15,origin.getY()+7,origin.getZ()-18,40,5);
            });
        }
        if (frames==100) server.execute(()->server.getPlayerList().getPlayers().getFirst()
                .teleportTo(server.overworld(),origin.getX()+15,origin.getY()+7,origin.getZ()-18,40,5));
        if (frames==150) capture(mc,"fleet");
        if (frames==160) server.execute(()-> {
            var p=server.getPlayerList().getPlayers().getFirst();
            p.teleportTo(server.overworld(),origin.getX()+7,origin.getY()+4,origin.getZ()-12,43,-4);
        });
        if (frames==200) capture(mc,"reach");
        if (frames==210) server.execute(()->{
            var yard=(RigEntity)server.overworld().getBlockEntity(origin.offset(0,5,-6));
            yard.target=0;
            yard.sync();
        });
        if (frames==242) capture(mc,"reef");
        if (frames==285) capture(mc,"furled");
        if (frames==300) {
            var loft=new RigEntity(mc.player.blockPosition(),Rig.SAIL_LOFT.block.get().defaultBlockState());
            loft.cut=3;
            LoftScreen.open(loft);
        }
        if (frames==335) capture(mc,"loft");
        if (frames==345 && mc.screen instanceof LoftScreen editor) editor.page(1);
        if (frames==352 && mc.screen instanceof LoftScreen editor) editor.mouseClicked(editor.width/2-72,editor.height/2-5,0);
        if (frames==360) capture(mc,"paint");
        if (frames==365 && mc.screen instanceof LoftScreen editor) editor.page(2);
        if (frames==395) capture(mc,"preview");
        if (frames==410) mc.stop();
    }

    private static BlockPos anchorage(net.minecraft.server.level.ServerLevel l,BlockPos spawn) {
        var source=l.getChunkSource();
        var generator=source.getGenerator();
        for(int i=1;i<120;i++) {
            int x=spawn.getX()+i*48,z=spawn.getZ();
            int depth=generator.getBaseHeight(x,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                    l,source.randomState());
            if (depth<46 && depth>0) {
                System.out.println("Trial anchorage "+x+" "+z);
                return new BlockPos(x,65,z);
            }
        }
        return new BlockPos(spawn.getX(),205,spawn.getZ());
    }

    static BlockPos origin;

    static void capture(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),c -> {});
    }

    static RigEntity place(net.minecraft.server.level.ServerLevel level,int x,int y,int z,Rig rig) {
        var pos=origin.offset(x,y,z);
        level.setBlockAndUpdate(pos,rig.block.get().defaultBlockState());
        return (RigEntity)level.getBlockEntity(pos);
    }

    static void mast(net.minecraft.server.level.ServerLevel l,int z,int high,int width,int depth,int topWidth,int topDepth) {
        int lower=depth+1;
        for(int y=0;y<=high;y++) place(l,0,y,z,y==0?Rig.MAST_BASE:y==lower||y==high?Rig.MAST_BAND:Rig.MAST);
        place(l,0,high+1,z,Rig.WIND_CHICKEN);
        for(int y:new int[]{lower,high}) {
            int w=y==lower?width:topWidth;
            for(int x=-w/2;x<=w/2;x++) place(l,x,y,z-1,Rig.YARD);
            var yard=(RigEntity)l.getBlockEntity(origin.offset(0,y,z-1));
            yard.hasSail=true;
            yard.measured=true;
            yard.width=w;
            yard.height=y==lower?depth:topDepth;
            yard.target=60;
            yard.color=0xfff3d9;
            yard.sync();
            int sign=y==lower?1:-1;
            var winch=place(l,sign*2,0,z+1,Rig.SAIL_WINCH);
            place(l,sign,y,z,Rig.PULLEY);
            winch.rigging.guides=new BlockPos[]{new BlockPos(-sign,y,-1)};
            winch.offset=yard.getBlockPos().subtract(winch.getBlockPos());
            winch.sync();
            for(int side:new int[]{-1,1}) {
                var cleat=place(l,side*3,0,z+(y==lower?2:3),Rig.CLEAT);
                cleat.offset=yard.getBlockPos().subtract(cleat.getBlockPos());
                cleat.rigging.arm=-side;
                cleat.sync();
                var sheet=place(l,side*3,0,z+(y==lower?-1:1),Rig.CLEAT);
                sheet.offset=yard.getBlockPos().subtract(sheet.getBlockPos());
                sheet.rigging.arm=-side;
                sheet.rigging.sheet=true;
                if (y==high) {
                    var fairlead=place(l,side*(width/2+1),lower,z-1,Rig.PULLEY);
                    sheet.rigging.guides=new BlockPos[]{fairlead.getBlockPos().subtract(sheet.getBlockPos())};
                }
                sheet.sync();
            }
        }
        for(int side:new int[]{-1,1}) {
            var shroud=place(l,side*3,0,z,Rig.CLEAT);
            shroud.offset=new BlockPos(-side*3,lower,0);
            shroud.sync();
        }
        int lead=z<0?4:6;
        var stay=place(l,0,0,z+lead,Rig.CLEAT);
        stay.offset=new BlockPos(0,high,-lead);
        stay.sync();
    }
}
