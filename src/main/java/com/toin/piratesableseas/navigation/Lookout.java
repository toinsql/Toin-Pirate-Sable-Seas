package com.toin.piratesableseas.navigation;

import com.toin.piratesableseas.compat.aeronautics.SableSubLevelHandler;
import com.toin.piratesableseas.giants.Giants;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** What the lookout calls down from the top: ships, monsters and sailors around, with bearing and distance. */
final class Lookout {
    private record Contact(Object key,String name,double x,double z,int color) {}
    private static List<Contact> seen=List.of();
    private static final Map<Object,Double> before=new WeakHashMap<>(),closing=new WeakHashMap<>();
    private static long looked=Long.MIN_VALUE;
    private Lookout() {}

    private static void look(Minecraft mc,RigEntity nest) {
        long now=mc.level.getGameTime();
        if(now>=looked && now-looked<10) return;
        looked=now;
        var found=new ArrayList<Contact>();
        var own=Sable.HELPER.getContaining(mc.level,nest.getBlockPos());
        for(var o:SableSubLevelHandler.getClientSubLevels(mc.level)) if(o instanceof SubLevel s && s!=own && !s.isRemoved()) {
            var b=s.boundingBox();
            double size=Math.max(b.maxX()-b.minX(),b.maxZ()-b.minZ());
            if(size<4) continue;
            String title=s.getName();
            found.add(new Contact(s,title!=null && !title.isBlank()?title:size<14?"Barco":size<34?"Navio":"Navio grande",(b.minX()+b.maxX())/2,(b.minZ()+b.maxZ())/2,0xffd98a));
        }
        for(var g:Giants.in(mc.level)) if(!g.isRemoved()) found.add(new Contact(g,g.getDisplayName().getString(),g.getX(),g.getZ(),g.carcass()?0xb0a898:g.kind.monster()?0xff7a5c:0x9fe0b0));
        for(var p:mc.level.players()) if(p!=mc.player && !p.isInvisible() && (own==null || Sable.HELPER.getTrackingOrVehicleSubLevel(p)!=own))
            found.add(new Contact(p,p.getName().getString(),p.getX(),p.getZ(),0xcfe3ff));
        for(var c:found) {
            double far=distance(mc,c);
            var old=before.put(c.key,far);
            if(old!=null) closing.put(c.key,.6*closing.getOrDefault(c.key,0.)+.4*(old-far)*2);
        }
        found.sort(Comparator.comparingDouble(c->distance(mc,c)));
        seen=found.size()>9?List.copyOf(found.subList(0,9)):found;
    }
    private static double distance(Minecraft mc,Contact c) { return Math.hypot(c.x-mc.player.getX(),c.z-mc.player.getZ()); }
    static String summary() { return seen.isEmpty()?"Nada à vista":seen.size()==1?"1 à vista":seen.size()+" à vista"; }

    /** A strip of the horizon at the top of the screen. */
    static void draw(GuiGraphics g,Minecraft mc,RigEntity nest,float a) {
        look(mc,nest);
        var font=mc.font;
        int cx=g.guiWidth()/2,y=g.guiHeight()/9+4,half=Math.min(170,g.guiWidth()/2-24);
        // As much of the horizon as the view shows, and a little more on each side.
        double wide=62;
        int alpha=(int)(255*Math.clamp(a,0,1))<<24;
        g.fill(cx-half,y+9,cx+half,y+10,alpha|0xffedc5);
        double yaw=Mth.positiveModulo(mc.player.getYRot()+180,360);
        for(int d=0;d<360;d+=15) {
            double off=Mth.wrapDegrees(d-yaw);
            if(Math.abs(off)>wide) continue;
            int x=cx+(int)Math.round(off/wide*half);
            boolean main=d%45==0;
            g.fill(x,y+(main?5:7),x+1,y+9,alpha|0xffedc5);
            if(main) g.drawCenteredString(font,new String[]{"N","NE","L","SE","S","SO","O","NO"}[d/45],x,y-5,alpha|(d==0?0xe0694c:0xe9b552));
        }
        g.fill(cx-1,y+8,cx+1,y+13,alpha|0xe9b552);
        int left=0,right=0;
        var rows=new int[4];
        Arrays.fill(rows,Integer.MIN_VALUE);
        var shown=new ArrayList<>(seen);
        shown.sort(Comparator.comparingDouble(c->Mth.wrapDegrees(bearing(mc,c)-yaw)));
        for(var c:shown) {
            double off=Mth.wrapDegrees(bearing(mc,c)-yaw);
            if(Math.abs(off)>wide) { if(off<0) left++; else right++; continue; }
            int x=cx+(int)Math.round(off/wide*half);
            double way=closing.getOrDefault(c.key,0.);
            String text=c.name+" "+Math.round(distance(mc,c))+" m"+(way>.6?" ▲":way<-.6?" ▼":"");
            int w=font.width(text),row=0;
            while(row<rows.length-1 && x-w/2<rows[row]+4) row++;
            rows[row]=x+w/2;
            g.fill(x,y+10,x+1,y+14+row*11,alpha|c.color);
            g.fill(x-w/2-2,y+13+row*11,x+w/2+3,y+23+row*11,(int)(150*Math.clamp(a,0,1))<<24|0x1b120c);
            g.drawString(font,text,x-w/2,y+14+row*11,alpha|c.color,false);
        }
        if(left>0) g.drawString(font,"◀ "+left,cx-half-2-font.width("◀ "+left),y+5,alpha|0xffedc5,true);
        if(right>0) g.drawString(font,right+" ▶",cx+half+4,y+5,alpha|0xffedc5,true);
    }
    private static double bearing(Minecraft mc,Contact c) { return Math.toDegrees(Math.atan2(c.x-mc.player.getX(),-(c.z-mc.player.getZ()))); }
}
