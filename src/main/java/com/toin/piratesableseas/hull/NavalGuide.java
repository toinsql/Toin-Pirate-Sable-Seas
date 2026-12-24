package com.toin.piratesableseas.hull;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;

public final class NavalGuide extends Item {
    private final boolean manual;
    NavalGuide(boolean manual){super(new Properties().stacksTo(1));this.manual=manual;}
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand){
        if(manual && l.isClientSide) Pages.open();
        if(!manual)p.displayClientMessage(Component.translatable("naval.gauge.aim"),true);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),l.isClientSide);
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        if(manual)return InteractionResult.PASS;
        if(ctx.getPlayer() instanceof ServerPlayer p && !p.getCooldowns().isOnCooldown(this)){
            var level=p.serverLevel();var pos=ctx.getClickedPos();
            if(!level.hasChunkAt(pos))return InteractionResult.FAIL;
            var projected=dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,pos.getCenter());
            if(p.getEyePosition().distanceTo(projected)>p.blockInteractionRange()+1)return InteractionResult.FAIL;
            var ship=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos);
            if(ship instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel body){
                var result=NavalPhysics.reading(level,body,p.isShiftKeyDown());
                if(result==null)p.displayClientMessage(Component.literal("Casco em análise • tente novamente"),true);
                else net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,result);
            }
            else p.displayClientMessage(Component.translatable("naval.gauge.aim"),true);
            p.getCooldowns().addCooldown(this,12);
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
    private static final class Pages extends net.minecraft.client.gui.screens.Screen {
        private static final int PAGES=8;
        int page;
        Pages(){super(Component.translatable("item.sableseas.naval_manual"));}
        static void open(){net.minecraft.client.Minecraft.getInstance().setScreen(new Pages());}
        @Override protected void init(){
            for(int step:new int[]{-1,1})
                addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.literal(step<0?"<":">"),
                    b->page=Math.floorMod(page+step,PAGES)).bounds(width/2+step*108-12,height/2+76,24,18).build());
        }
        // Drawn with the background. Screen.render blurs everything painted before it.
        @Override public void renderBackground(net.minecraft.client.gui.GuiGraphics g,int mx,int my,float dt){
            super.renderBackground(g,mx,my,dt);
            int x=width/2-135,y=height/2-100;
            g.fill(x-3,y-3,x+273,y+203,0xff553320);
            g.fill(x,y,x+270,y+200,0xffedd9ae);
            g.drawCenteredString(font,Component.translatable("naval.title."+page),width/2,y+10,0xffac7331);
            int i=0;
            for(var line:font.split(Component.translatable("naval.page."+page),244))
                g.drawString(font,line,x+13,y+30+11*i++,0xff382519,false);
            String[] section=switch(page){
                case 6,7->new String[]{""};
                case 1->new String[]{"#.....#","#.....#","#.....#","#######"};
                case 2->new String[]{"##...##","-#...#-","-##.##-","--###--"};
                case 3->new String[]{"#.#---#.#","#.#---#.#","#.#---#.#","###---###"};
                case 4->new String[]{"#.........#","#.........#","#.........#","#.........#","#.........#","###########"};
                default->new String[]{"#.....#","#.....#","#..X..#","#######"};
            };
            int left=width/2-section[0].length()*5;
            for(int r=0;r<section.length;r++)for(int c=0;c<section[r].length();c++){
                int u=left+c*10,v=y+166-(section.length-r)*10;
                char ch=section[r].charAt(c);
                int color=ch=='#'?(page==4?0xff39294e:0xff814827):ch=='X'?0xff303434:ch=='-'?0xff5891a1:0xffdfc492;
                g.fill(u,v,u+9,v+9,color);
            }
            g.drawString(font,(page+1)+" / "+PAGES,width/2-12,y+181,0xff553320,false);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
