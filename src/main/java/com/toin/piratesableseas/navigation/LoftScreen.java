package com.toin.piratesableseas.navigation;

import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LoftScreen extends Screen {
    private final RigEntity source;
    private int cut,w,h,fabric,x,y;
    private byte[] art,profile;
    private String message = "Arraste PNG ou JPEG aqui";
    private static final String[] SHAPES = {"Retangular","Triangular","Buja","Trapézio","Livre"};
    private static final String[] FABRICS = {"Algodão","Lona","Lona reforçada"};

    public static void open(RigEntity rig) { Minecraft.getInstance().setScreen(new LoftScreen(rig)); }
    private LoftScreen(RigEntity rig) {
        super(Component.literal("Bancada de velaria"));
        source=rig;
        cut=rig.cut;
        w=rig.width;
        h=rig.height;
        fabric=rig.material;
        art=rig.art.clone();
        profile=rig.profile.clone();
    }
    private void button(int dx,int dy,int length,String label,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label),b -> action.run()).bounds(x+dx,y+dy,length,18).build());
    }
    @Override protected void init() {
        x=width/2-148;
        y=height/2-100;
        button(154,30,130,"Trocar molde",() -> cut=(cut+1)%5);
        button(154,52,62,"Largura",() -> w=w==12 ? 2 : w+1);
        button(222,52,62,"Altura",() -> h=h==12 ? 2 : h+1);
        button(154,74,130,"Trocar tecido",() -> fabric=(fabric+1)%3);
        button(154,96,130,"Remover estampa",() -> art=new byte[0]);
        button(154,172,130,"Salvar molde",() -> {
            PacketDistributor.sendToServer(new LoftEdit(source.getBlockPos(),cut,w,h,fabric,art,profile));
            onClose();
        });
    }

    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        super.renderBackground(g,mx,my,tick);
        g.fill(x,y,x+296,y+200,0xff30241e);
        g.fill(x+3,y+3,x+293,y+197,0xff1c383e);
        g.drawString(font,title,x+12,y+10,0xffffce82);
        g.fill(x+10,y+29,x+142,y+161,0xff10252b);
        for (int j=0;j<32;j++) for (int i=0;i<32;i++) {
            double v=(j+.5)/32;
            double span=SailingMath.span(cut,v,profile);
            double u=(i+.5)/32;
            if (cut==1 || cut==2 ? u>span : Math.abs(u-.5)>span/2) continue;
            int index=3*(j*32+i);
            int color=art.length==0 ? source.color : (art[index]&255)<<16 | (art[index+1]&255)<<8 | (art[index+2]&255);
            int px=x+12+i*4, py=y+31+j*4;
            g.fill(px,py,px+4,py+4,0xff000000|color);
        }
        g.drawString(font,SHAPES[cut]+" • "+w+" × "+h,x+156,y+121,0xffffe8ba);
        g.drawString(font,FABRICS[fabric],x+156,y+134,0xffffe8ba);
        g.drawString(font,"Lã × "+SailingMath.cost(w,h,cut,profile,fabric),x+156,y+147,0xffb1e4c4);
        g.drawString(font,message,x+10,y+165,0xffe9d4ac);
        g.drawString(font,"Desenhe o contorno",x+10,y+179,0xffb1e4c4);
        super.render(g,mx,my,tick);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick) {}
    private boolean draw(double mx,double my) {
        double u=(mx-x-12)/128, v=(my-y-31)/128;
        if (u<0 || u>1 || v<0 || v>1) return false;
        cut=4;
        profile[(int)Math.round(v*16)]=(byte)Math.clamp(Math.round(Math.abs(u-.5)*32),1,16);
        return true;
    }
    @Override public boolean mouseClicked(double mx,double my,int b) {
        return draw(mx,my) || super.mouseClicked(mx,my,b);
    }
    @Override public boolean mouseDragged(double mx,double my,int b,double dx,double dy) {
        return draw(mx,my) || super.mouseDragged(mx,my,b,dx,dy);
    }
    @Override public void onFilesDrop(List<Path> paths) {
        if (paths.size()!=1) return;
        message="Imagem inválida";
        try {
            Path path=paths.getFirst();
            if (!Files.isRegularFile(path) || Files.size(path)>1048576) return;
            try (var in=ImageIO.createImageInputStream(path.toFile())) {
                var readers=ImageIO.getImageReaders(in);
                if (!readers.hasNext()) return;
                var reader=readers.next();
                try {
                    if (!List.of("png","jpeg").contains(reader.getFormatName().toLowerCase(java.util.Locale.ROOT))) return;
                    reader.setInput(in);
                    if (reader.getWidth(0)>512 || reader.getHeight(0)>512) return;
                    var image=reader.read(0);
                    byte[] data=new byte[3072];
                    for(int j=0;j<32;j++) for(int i=0;i<32;i++) {
                        int rgb=image.getRGB(i*image.getWidth()/32,j*image.getHeight()/32);
                        if ((rgb>>>24)<128) rgb=source.color;
                        for(int c=0;c<3;c++) data[(j*32+i)*3+c]=(byte)(rgb>>(16-8*c));
                    }
                    art=data;
                    message="Estampa aplicada";
                } finally { reader.dispose(); }
            }
        } catch (java.io.IOException | RuntimeException ignored) { message="Erro de leitura"; }
    }
    @Override public boolean isPauseScreen() { return false; }
}
