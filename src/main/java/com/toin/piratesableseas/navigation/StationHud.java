package com.toin.piratesableseas.navigation;

import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;

/** The ship from above, the wind, the sail in hand and the keys that work it. */
public final class StationHud {
    private static final int INK=0x1b120c,CREAM=0xffedc5,GOLD=0xe9b552,GREEN=0x8fce6b,RED=0xe0694c,SEA=0x2b4a5e;
    private StationHud() {}
    public static boolean stands(Level l,BlockPos pos) { return l.hasChunkAt(pos) && l.getBlockState(pos).getBlock() instanceof RigBlock; }
    /** Kind and size of a cut sail, for its tooltip. Null when nobody has cut it to a pattern yet. */
    public static String describe(net.minecraft.world.item.ItemStack stack) {
        var t=stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        if(!t.contains("Width")) return null;
        int cut=t.getInt("Cut");
        return RigEntity.title(cut)+" • "+t.getInt("Width")+" × "+t.getInt("Height")+(ForeAft.is(cut)?ForeAft.of(cut).stay?" • vai num estai":" • vai num aro de mastro":cut==SailingMath.STUD?" • vai nas pontas de uma verga com vela":" • vai numa verga");
    }
    private static int fade(int rgb,double a) { return (int)(Math.clamp(a,0,1)*255)<<24|rgb; }

    /** What the sail makes of the wind, from 0 to 1. */
    static double grade(RigEntity r,Vector3d wind) {
        if(r.set()<0) {
            double speed=Math.hypot(wind.x,wind.z);
            return speed<.001?0:(.17+.21*(.5-.5*wind.z/speed))/.38;
        }
        if(r.foreAft()) { double b=ForeAft.bearing(wind.z,wind.x); return r.auto?ForeAft.AUTO:ForeAft.trimmed(b,r.angle); }
        return SailingMath.braced(wind.z,-wind.x,Math.toRadians(r.angle));
    }
    /** Angle that would fill the sail best, for the green mark. */
    static double advice(RigEntity r,Vector3d wind) {
        if(r.foreAft()) return (Math.abs(wind.x)<1e-6?r.angle<0?-1:1:Math.signum(wind.x))*ForeAft.best(ForeAft.bearing(wind.z,wind.x));
        double a=Math.toDegrees(Math.atan2(-wind.x,wind.z));
        if(a>90) a-=180; else if(a<-90) a+=180;
        return Math.clamp(a,-75,75);
    }
    static String course(Vector3d wind) {
        double b=ForeAft.bearing(wind.z,wind.x);
        return b<35?"vento de proa":b<70?"vento de bolina":b<115?"vento de través":b<155?"vento de alheta":"vento de popa";
    }

    public static void draw(GuiGraphics g,Minecraft mc,WinchControl w,float a) {
        var level=mc.level;
        var font=mc.font;
        if(!(level.getBlockEntity(w.sail()) instanceof RigEntity r)) return;
        if(w.duty()==WinchControl.LOOKOUT) { Lookout.draw(g,mc,r,a); }
        List<String> lines=new ArrayList<>(),keys=new ArrayList<>();
        String key=mc.options.keyJump.getTranslatedKeyMessage().getString();
        String up=label(mc.options.keyUp),down=label(mc.options.keyDown),left=label(mc.options.keyLeft),right=label(mc.options.keyRight),off=mc.options.keyShift.getTranslatedKeyMessage().getString();
        var wind=RigFit.wind(level,r);
        double share=grade(r,wind),speed=Math.hypot(wind.x,wind.z);
        boolean dial=true;
        int tone=CREAM;
        switch(w.duty()) {
            case WinchControl.REEF,WinchControl.HAND,WinchControl.BRACE,WinchControl.HEADS -> {
                lines.add((w.duty()==WinchControl.HEADS?"Velas de proa":RigEntity.title(r.cut))+" • "+Math.round(r.opening/.6f)+"%");
                lines.add((r.set()<0?"Ré • força ":r.aback>0?"Virando o pano • ":"Rende ")+Math.round(100*share)+"%");
                tone=r.aback>0?RED:share>.88?GREEN:share>.7?GOLD:RED;
                lines.add(Math.round(speed*10)/10.+" m/s • "+course(wind));
                if(r.blocked) { lines.set(1,"Presa: tire o bloco do caminho"); tone=RED; }
                if(r.stud>0) lines.add(r.studOpen>0?"Cutelos abertos":"Cutelos esperam vento de popa");
                if(r.foreAft()) lines.add(r.auto?"Escota automática":"Escota na mão "+Math.abs(r.angle)+"°");
                if(w.duty()!=WinchControl.BRACE) { keys.add(up); keys.add("recolher"); keys.add(down); keys.add("abrir"); }
                if(w.duty()!=WinchControl.REEF) { keys.add(left+" "+right); keys.add(r.foreAft()?"escota":"girar"); }
                if(w.duty()==WinchControl.BRACE) { keys.add(down); keys.add("ré"); keys.add(up); keys.add("avante"); }
                else { keys.add(key); keys.add(r.backing?"avante":"ré"); }
                if(r.foreAft() && !r.auto) { keys.add("Clique"); keys.add("automática"); }
            }
            case WinchControl.CLEW -> {
                int trim=level.getBlockEntity(w.pos()) instanceof RigEntity c?c.rigging.trim:0;
                lines.add("Escota "+trim*25+"%");
                lines.add("Segura o canto da vela");
                keys.add(up); keys.add("caçar"); keys.add(down); keys.add("folgar");
            }
            case WinchControl.SHROUD -> {
                double load=level.getBlockEntity(w.pos()) instanceof RigEntity c?c.rigging.line.tension/1.55:0;
                lines.add("Carga do cabo "+Math.round(100*load)+"%");
                lines.add("Apoios do mastro "+Integer.bitCount(r.supportMask)+" de 4");
                tone=load>.8?RED:GREEN;
                keys.add(up); keys.add("reapertar");
                dial=false;
            }
            case WinchControl.OAR -> {
                lines.add(r.stroke==0?"Remo parado":r.stroke>0?"Remando avante":"Remando para trás");
                lines.add("Todos os remos acompanham");
                keys.add(up); keys.add("avante"); keys.add(down); keys.add("ré"); keys.add(left+" "+right); keys.add("girar");
                dial=false;
            }
            case WinchControl.PUMP -> {
                int wet=Math.round(100*r.gauge);
                lines.add(wet>0?"Porão com "+wet+"% de água":"Porão seco");
                lines.add(wet<=0?"Nada para bombear":r.stroke!=0?"Bombeando para fora":"Bomba parada");
                tone=wet>40?RED:wet>0?GOLD:GREEN;
                keys.add(up+" "+down); keys.add("bombear");
                dial=false;
            }
            case WinchControl.MOOR -> {
                var lead=Moorings.lead(r);
                double far=lead==null?0:lead.length();
                lines.add("Cabo "+Math.round(r.slack*10)/10.+" m");
                lines.add(far>r.slack+.3?"Esticado":"Folgado");
                tone=far>r.slack+3?RED:CREAM;
                keys.add(up); keys.add("puxar"); keys.add(down); keys.add("dar cabo");
                dial=false;
            }
            case WinchControl.LOOKOUT -> {
                lines.add(Lookout.summary());
                keys.add(up+" "+down); keys.add("luneta");
                dial=false;
            }
            case WinchControl.HELM -> {
                lines.add("Leme "+Math.abs(r.angle)+"° "+(r.angle==0?"a meio":r.angle>0?"direita":"esquerda"));
                keys.add(left+" "+right); keys.add("girar");
                dial=false;
            }
            case WinchControl.WEATHER -> {
                lines.add("Vento "+Math.round(speed*10)/10.+" m/s");
                lines.add(level.isThundering()?"Temporal: recolha pano":level.isRaining()?"Vento de chuva, mais forte":"Tempo firme");
                dial=false;
            }
            default -> { return; }
        }
        keys.add(off); keys.add("sair");
        int text=0;
        for(var s:lines) text=Math.max(text,font.width(s));
        int width=(dial?58:8)+text+10,height=Math.max(dial?54:14,12+lines.size()*11);
        int x=(g.guiWidth()-width)/2,y=g.guiHeight()-72-height;
        g.fill(x,y,x+width,y+height,fade(INK,.62*a));
        g.fill(x,y,x+width,y+1,fade(GOLD,.8*a));
        if(dial) dial(g,x+30,y+height/2,r,wind,a);
        int at=y+(height-lines.size()*11)/2+1;
        for(int i=0;i<lines.size();i++) g.drawString(font,lines.get(i),x+(dial?58:8),at+i*11,fade(i==(lines.size()>1 && w.duty()!=WinchControl.CLEW && w.duty()!=WinchControl.WEATHER && w.duty()!=WinchControl.SHROUD?1:0)?tone:CREAM,a),true);
        keys(g,font,keys,g.guiWidth()/2,g.guiHeight()-48,a);
    }
    public static void wheel(GuiGraphics g,Minecraft mc,float a) {
        keys(g,mc.font,List.of(label(mc.options.keyLeft)+" "+label(mc.options.keyRight),"timão",label(mc.options.keyDown),"ré",
                label(mc.options.keyUp),"avante",mc.options.keyShift.getTranslatedKeyMessage().getString(),"sair"),g.guiWidth()/2,g.guiHeight()-48,a);
    }
    public static void capstan(GuiGraphics g,Minecraft mc,float a) {
        keys(g,mc.font,List.of(label(mc.options.keyUp),"içar a âncora",mc.options.keyShift.getTranslatedKeyMessage().getString(),"soltar"),g.guiWidth()/2,g.guiHeight()-48,a);
    }
    private static String label(net.minecraft.client.KeyMapping k) { return k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT); }
    private static void keys(GuiGraphics g,Font font,List<String> keys,int cx,int y,float a) {
        int width=-6;
        for(int i=0;i<keys.size();i+=2) width+=font.width(keys.get(i))+6+4+font.width(keys.get(i+1))+10;
        int x=cx-width/2;
        for(int i=0;i<keys.size();i+=2) {
            int w=font.width(keys.get(i))+6;
            g.fill(x,y,x+w,y+12,fade(CREAM,.92*a));
            g.fill(x,y+11,x+w,y+12,fade(0x9a7a4a,a));
            g.drawString(font,keys.get(i),x+3,y+2,fade(INK,Math.max(.05,a)),false);
            x+=w+4;
            g.drawString(font,keys.get(i+1),x,y+2,fade(CREAM,Math.max(.05,a)),true);
            x+=font.width(keys.get(i+1))+10;
        }
    }
    /** Bow up. The canvas is drawn where it is, the green mark where it would pull best. */
    private static void dial(GuiGraphics g,int cx,int cy,RigEntity r,Vector3d wind,float a) {
        disc(g,cx,cy,23,fade(SEA,.85*a));
        var pose=g.pose();
        pose.pushPose();
        pose.translate(cx,cy,0);
        // Hull.
        for(int i=-13;i<=13;i++) {
            double t=(i+13)/26.;
            int half=(int)Math.round(5.5*Math.min(1,Math.pow(t/.42,.6))*(t>.8?1-.8*(t-.8):1));
            g.fill(-half,i,half+1,i+1,fade(0x8a5a34,a));
        }
        double speed=Math.hypot(wind.x,wind.z);
        double best=advice(r,wind);
        // Best angle.
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees((float)best));
        if(r.foreAft()) g.fill(-1,17,1,22,fade(GREEN,a));
        else { g.fill(-22,-1,-17,1,fade(GREEN,a)); g.fill(17,-1,22,1,fade(GREEN,a)); }
        pose.popPose();
        // Canvas.
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(r.angle));
        int color=fade(r.set()<0?RED:CREAM,a);
        if(r.foreAft()) {
            for(int i=0;i<16;i++) {
                int belly=(int)Math.round(3*Math.sin(Math.PI*i/16.)*(wind.x*Math.cos(Math.toRadians(r.angle))+wind.z*Math.sin(Math.toRadians(r.angle))>0?-1:1));
                g.fill(belly-1,i,belly+1,i+1,color);
            }
        } else {
            for(int i=-14;i<=14;i++) {
                int belly=(int)Math.round((r.set()<0?3:-3)*(1-i*i/196.));
                g.fill(i,belly-1,i+1,belly+1,color);
            }
        }
        g.fill(-1,-1,2,2,fade(0x3a2415,a));
        pose.popPose();
        // Wind, blowing toward the point of the arrow.
        if(speed>.05) {
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(Math.atan2(wind.x,-wind.z))));
            pose.translate(0,-23,0);
            for(int i=0;i<6;i++) g.fill(-3+i/2,i-2,4-i/2,i-1,fade(0xffffff,a));
            pose.popPose();
        }
        pose.popPose();
    }
    private static void disc(GuiGraphics g,int cx,int cy,int r,int color) {
        for(int i=-r;i<r;i++) {
            int half=(int)Math.round(Math.sqrt(r*r-(i+.5)*(i+.5)));
            g.fill(cx-half,cy+i,cx+half,cy+i+1,color);
        }
    }
}
