package com.toin.piratesableseas.client;

import com.toin.piratesableseas.hull.HullReading;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class HullPanel extends Screen {
    private final HullReading data;
    private boolean section;
    private HullPanel(HullReading data){super(Component.translatable("item.sableseas.hull_gauge"));this.data=data;}
    public static void open(HullReading data){Minecraft.getInstance().setScreen(new HullPanel(data));}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("naval.switch"),
                b->section=!section).bounds(width/2-80,height/2+75,160,18).build());
    }
    // Drawn with the background. Screen.render blurs everything painted before it.
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        super.renderBackground(g,mx,my,delta);
        int x=width/2-144,y=height/2-100;
        g.fill(x-2,y-2,x+290,y+202,0xffb69557);
        g.fill(x,y,x+288,y+200,0xff122b37);
        g.drawCenteredString(font,title,width/2,y+10,0xffffd283);
        if(section){
            int left=x+21,base=y+149,water=base-Math.round(data.line()*5);
            int tint=data.lava()?0xfffc832b:0xff48c5e0;
            g.fill(left,water,left+245,base,0xff204959);
            for(int i=0;i<data.section().length;i++){
                int v=data.section()[i];
                if(v==0)continue;
                int u=left+(i%49)*5,h=base-(i/49)*5;
                int color=switch(v){
                    case 1->0xffd4ac73;
                    case 2->0xff9284c8;
                    case 3->0xff11232a;
                    case 4->0xffed5442;
                    default->tint;
                };
                g.fill(u,h-5,u+4,h-1,color);
            }
            g.fill(left,water,left+245,water+1,tint);
            marker(g,left,base,data.gx(),data.gy(),"G",0xffffe194);
            if(data.line()>0)marker(g,left,base,data.bx(),data.by(),"B",0xff7df2fa);
            g.drawCenteredString(font,Component.translatable("naval.legend"),width/2,y+157,0xffe2e7d4);
        }else{
            int row=y+31;
            for(String line:data.summary().split("\n")){
                for(var part:font.split(Component.literal(line),258)){
                    g.drawString(font,part,x+15,row,0xffeef5ee,false);
                    row+=11;
                }
                row+=5;
            }
        }
    }
    private void marker(GuiGraphics g,int x,int y,float u,float v,String label,int color){
        x+=Math.round(u*5);y-=Math.round(v*5);
        g.fill(x-2,y-2,x+3,y+3,color);
        g.drawString(font,label,x+(label.equals("G")?5:-10),y-4,color);
    }
}
