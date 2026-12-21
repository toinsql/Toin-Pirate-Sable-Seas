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
    private byte[] art,reverse,profile;
    private int tab,ink=0x812b23,reef=60;
    private boolean back,symmetry=true,corners;
    private int handle=-1;
    private String message="Arraste PNG ou JPEG aqui";
    private static final String[] SHAPES={"Retangular","Triangular","Buja","Trapézio","Livre"};
    private static final String[] FABRICS={"Algodão","Lona","Lona reforçada"};
    private final RigRenderer previewRenderer=new RigRenderer(null);
    private final RigEntity preview;

    public static void open(RigEntity rig) { Minecraft.getInstance().setScreen(new LoftScreen(rig)); }
    private LoftScreen(RigEntity rig) {
        super(Component.literal("Bancada de velaria"));
        source=rig;
        cut=rig.cut;
        w=rig.width;
        h=rig.height;
        fabric=rig.material;
        art=rig.art.clone();
        reverse=rig.reverse.clone();
        profile=rig.profile.clone();
        symmetry=profile.length==17;
        corners=profile.length==4;
        preview=new RigEntity(rig.getBlockPos(),Rig.YARD.block.get().defaultBlockState());
        preview.setLevel(Minecraft.getInstance().level);
        preview.hasSail=true;
    }
    private void button(int dx,int dy,int length,String label,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label),b -> action.run()).bounds(x+dx,y+dy,length,17).build());
    }
    void page(int next) {
        tab=next;
        clearWidgets();
        init();
    }
    @Override protected void init() {
        x=width/2-148;
        y=height/2-100;
        button(149,7,40,"Corte",()->page(0));
        button(191,7,61,"Estampa",()->page(1));
        button(254,7,32,"3D",()->page(2));
        if (tab==0) {
            button(154,30,130,"Trocar molde",() -> {cut=(cut+1)%5; page(0); });
            button(154,51,62,"Largura",() -> w=w==12?2:w+1);
            button(222,51,62,"Altura",() -> h=h==12?2:h+1);
            button(154,72,130,"Trocar tecido",() -> fabric=(fabric+1)%3);
            button(154,93,130,corners?"Quatro cantos":symmetry?"Corte simétrico":"Bordas livres",() -> {
                if (!corners && symmetry) {
                    corners=true;
                    symmetry=false;
                    profile=new byte[]{profile[0],profile[16],profile[0],profile[16]};
                    cut=4;
                    page(0);
                    return;
                }
                if (corners) {
                    profile=SailingMath.expandCorners(profile);
                    corners=false;
                }
                else {
                    symmetry=true;
                    profile=java.util.Arrays.copyOf(profile,17);
                }
                page(0);
            });
        } else {
            button(154,30,130,back?"Face de trás":"Face da frente",()->{back=!back;page(tab);});
            if (tab==1) {
                button(154,51,130,"Copiar bandeira",this::banner);
                button(154,72,62,"Girar",()->transform(true));
                button(222,72,62,"Espelhar",()->transform(false));
                button(154,93,130,"Limpar esta face",()->setArt(new byte[0]));
                for(var dye:net.minecraft.world.item.DyeColor.values()) {
                    int i=dye.getId();
                    button(154+(i%8)*16,118+(i/8)*19,16,"",()->ink=dye.getTextureDiffuseColor()&0xffffff);
                }
            } else {
                button(154,51,130,"Rizar / abrir",()->reef=reef==0?60:reef-20);
            }
        }
        button(154,172,130,"Salvar molde",() -> {
            PacketDistributor.sendToServer(new LoftEdit(source.getBlockPos(),cut,w,h,fabric,art,profile,reverse));
            onClose();
        });
    }
    private byte[] current() { return back && reverse.length>0 ? reverse : art; }
    private void setArt(byte[] pixels) {
        if (back) reverse=pixels;
        else art=pixels;
    }
    private static void put(byte[] pixels,int x,int y,int color) {
        int i=(y*32+x)*3;
        pixels[i]=(byte)(color>>16);
        pixels[i+1]=(byte)(color>>8);
        pixels[i+2]=(byte)color;
    }
    private static byte[] fill(int color) {
        byte[] pixels=new byte[3072];
        for(int j=0;j<32;j++) for(int i=0;i<32;i++) put(pixels,i,j,color);
        return pixels;
    }
    private void transform(boolean rotate) {
        var src=current();
        if(src.length==0) return;
        byte[] pixels=new byte[3072];
        for(int j=0;j<32;j++) for(int i=0;i<32;i++)
            System.arraycopy(src,(j*32+i)*3,pixels,((rotate?i:j)*32+31-(rotate?j:i))*3,3);
        setArt(pixels);
    }
    private void banner() {
        var stack=minecraft.player.getOffhandItem();
        if (!(stack.getItem() instanceof net.minecraft.world.item.BannerItem flag)) {
            message="Bandeira na outra mão";
            return;
        }
        var pixels=fill(flag.getColor().getTextureDiffuseColor());
        var layers=stack.getOrDefault(net.minecraft.core.component.DataComponents.BANNER_PATTERNS,
                net.minecraft.world.level.block.entity.BannerPatternLayers.EMPTY);
        for(var layer:layers.layers()) {
            var id=layer.pattern().value().assetId().withPath(path->"textures/entity/banner/"+path+".png");
            try(var stream=minecraft.getResourceManager().open(id);
                var mask=com.mojang.blaze3d.platform.NativeImage.read(stream)) {
                for(int j=0;j<32;j++) for(int i=0;i<32;i++) {
                    int px=(int)((1+(i+.5)*20/32)*mask.getWidth()/64);
                    int py=(int)((1+(j+.5)*40/32)*mask.getHeight()/64);
                    if((mask.getPixelRGBA(px,py)>>>24)>127) put(pixels,i,j,layer.color().getTextureDiffuseColor());
                }
            } catch(java.io.IOException ex) { message="Padrão indisponível"; return; }
        }
        setArt(pixels);
        message="Bandeira copiada";
    }
    private void showSail(GuiGraphics g,float tick) {
        preview.cut=cut;
        preview.profile=profile;
        preview.width=w;
        preview.height=h;
        preview.material=fabric;
        preview.opening=reef;
        preview.color=source.color;
        preview.art=art.clone();
        preview.reverse=reverse.clone();
        var pose=g.pose();
        g.flush();
        g.enableScissor(x+10,y+29,x+142,y+161);
        pose.pushPose();
        pose.translate(x+76,y+40,140);
        float scale=108f/Math.max(w,h);
        pose.scale(scale,-scale,scale);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((back?0:180)+
                (float)Math.sin(minecraft.level.getGameTime()*.033)*26));
        pose.translate(-.5,-.5,-.5);
        previewRenderer.render(preview,tick,pose,g.bufferSource(),0xf000f0,0);
        pose.popPose();
        g.flush();
        g.disableScissor();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        super.renderBackground(g,mx,my,tick);
        g.fill(x,y,x+296,y+200,0xff30241e);
        g.fill(x+3,y+3,x+293,y+197,0xff1c383e);
        g.drawString(font,title,x+12,y+10,0xffffce82);
        g.fill(x+10,y+29,x+142,y+161,0xff10252b);
        if(tab==2) showSail(g,tick);
        else for(int j=0;j<32;j++) for(int i=0;i<32;i++) {
            double v=(j+.5)/32;
            double span=SailingMath.span(cut,v,profile);
            double u=(i+.5)/32;
            if(tab==0 && Math.abs(u-.5-SailingMath.offset(cut,v,profile))>span*.5) continue;
            int index=3*(j*32+i);
            byte[] image=current();
            int color=image.length==0 ? source.color : (image[index]&255)<<16 | (image[index+1]&255)<<8 | (image[index+2]&255);
            int px=x+12+i*4, py=y+31+j*4;
            g.fill(px,py,px+4,py+4,0xff000000|color);
        }
        if(tab==0 && corners && cut==4) for(int k:new int[]{0,1,2,3}) {
            int a=x+76+(k<2?-4:4)*profile[k], b=y+31+128*(k%2);
            g.fill(a-4,b-4,a+4,b+4,0xff251811);
            g.fill(a-3,b-3,a+3,b+3,0xffffcb6a);
        }
        if(tab!=1) {
            g.drawString(font,SHAPES[cut]+" • "+w+" × "+h,x+156,y+121,0xffffe8ba);
            g.drawString(font,FABRICS[fabric],x+156,y+134,0xffffe8ba);
            g.drawString(font,"Lã × "+SailingMath.cost(w,h,cut,profile,fabric),x+156,y+147,0xffb1e4c4);
        }
        g.drawString(font,tab==0 && corners && cut==4?"Arraste os cantos":message,x+10,y+165,0xffe9d4ac);
        g.drawString(font,tab==0?(corners?"Bordas retas":"Desenhe o contorno"):tab==1?"Direito apaga":"Vela "+Math.round(reef*100/60f)+"%",x+10,y+179,0xffb1e4c4);
        super.render(g,mx,my,tick);
        if(tab==1) for(var dye:net.minecraft.world.item.DyeColor.values()) {
            int i=dye.getId(), a=x+157+i%8*16,b=y+121+i/8*19;
            int rgb=dye.getTextureDiffuseColor()&0xffffff;
            if (ink==rgb) g.fill(a-2,b-2,a+12,b+13,0xffffcb6a);
            g.fill(a,b,a+10,b+11,0xff000000|rgb);
        }
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick) {}
    private boolean draw(double mx,double my,int button) {
        double u=(mx-x-12)/128,v=(my-y-31)/128;
        if (tab==0 && corners && handle>=0) {
            cut=4;
            SailingMath.moveCorner(profile,handle,u);
            return true;
        }
        if(u<0 || u>=1 || v<0 || v>=1 || tab==2) return false;
        if (tab==1) {
            byte[] pixels=current();
            if(pixels.length==0) pixels=fill(source.color);
            if(back && reverse.length==0) pixels=pixels.clone();
            put(pixels,(int)(u*32),(int)(v*32),button==1?source.color:ink);
            setArt(pixels);
        } else {
            if(corners) return false;
            cut=4;
            int edge=!symmetry && u>.5 ? 17 : 0;
            profile[edge+(int)Math.round(v*16)]=(byte)Math.clamp(Math.round(Math.abs(u-.5)*32),1,16);
        }
        return true;
    }
    @Override public boolean mouseClicked(double mx,double my,int b) {
        handle=-1;
        if(tab==0 && corners && mx>=x+6 && mx<=x+146 && my>=y+25 && my<=y+164)
            handle=(mx<x+76?0:2)+(my<y+95?0:1);
        return draw(mx,my,b) || super.mouseClicked(mx,my,b);
    }
    @Override public boolean mouseDragged(double mx,double my,int b,double dx,double dy) {
        return draw(mx,my,b) || super.mouseDragged(mx,my,b,dx,dy);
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
                    setArt(data);
                    message="Estampa aplicada";
                } finally { reader.dispose(); }
            }
        } catch (java.io.IOException | RuntimeException ignored) { message="Erro de leitura"; }
    }
    @Override public boolean isPauseScreen() { return false; }
}
