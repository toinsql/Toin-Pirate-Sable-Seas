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
                var level=server.overworld();
                level.setDayTime(4000);
                var p=server.getPlayerList().getPlayers().getFirst();
                BlockPos origin=new BlockPos(p.getBlockX(),205,p.getBlockZ());
                for (var pos:BlockPos.betweenClosed(origin.offset(-5,-1,-10),origin.offset(5,-1,4)))
                    level.setBlockAndUpdate(pos,Blocks.SPRUCE_PLANKS.defaultBlockState());
                for(int i=0;i<8;i++) level.setBlockAndUpdate(origin.above(i),Rig.MAST.block.get().defaultBlockState());
                var top=origin.above(7);
                level.setBlockAndUpdate(top,Rig.YARD.block.get().defaultBlockState());
                var yard=(RigEntity)level.getBlockEntity(top);
                yard.hasSail=true;
                yard.width=7;
                yard.height=5;
                yard.target=60;
                yard.sync();
                level.setBlockAndUpdate(top.above(),Rig.WIND_CHICKEN.block.get().defaultBlockState());
                level.setBlockAndUpdate(origin.offset(-3,0,-1),Rig.HELM.block.get().defaultBlockState());
                var winch=origin.offset(3,0,-2);
                level.setBlockAndUpdate(winch,Rig.SAIL_WINCH.block.get().defaultBlockState());
                var w=(RigEntity)level.getBlockEntity(winch);
                w.offset=top.subtract(winch);
                w.sync();
                p.teleportTo(level,origin.getX()+.5,205,origin.getZ()-8,0,-16);
            });
        }
        if (frames==200) Screenshot.grab(mc.gameDirectory,"canvas.png",mc.getMainRenderTarget(),c -> {});
        if (frames==210) {
            var loft=new RigEntity(mc.player.blockPosition(),Rig.SAIL_LOFT.block.get().defaultBlockState());
            loft.cut=3;
            LoftScreen.open(loft);
        }
        if (frames==240) Screenshot.grab(mc.gameDirectory,"loft.png",mc.getMainRenderTarget(),c -> {});
        if (frames==260) mc.stop();
    }
}
