package com.toin.piratesableseas.navigation;

import java.nio.file.*;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static com.toin.piratesableseas.navigation.SailArt.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LoftScreen extends Screen {
    private final RigEntity source;
    private int cut,w,h,fabric;
    private byte[] art,reverse,profile,uploaded;
    private net.minecraft.client.renderer.texture.DynamicTexture paintTexture;
    private net.minecraft.resources.ResourceLocation paintId;
    private int tab,ink=0x812b23,reef=60;
    private boolean back,symmetry=true,corners;
    private int handle=-1;
    private String message="Arraste PNG ou JPEG aqui";
    private static final String[] SHAPES={"Retangular","Triangular","Buja","Trapézio","Livre","Cutelo"};
    private static final String[] FABRICS={"Algodão","Lona","Lona reforçada"};
    private final RigRenderer previewRenderer=new RigRenderer(null);
    private final RigEntity preview,previewAlong;
    /** The page of sails that lie along the ship. */
    private boolean along;

    public static void open(RigEntity rig) { Minecraft.getInstance().setScreen(new LoftScreen(rig)); }
    private LoftScreen(RigEntity rig) {
        super(Component.literal("Bancada de velaria"));
        source=rig;
        cut=rig.cut;
        w=rig.width;
        h=rig.height;
        fabric=rig.material;
        art=SailArt.editable(rig.art);
        reverse=SailArt.editable(rig.reverse);
        profile=rig.profile.clone();
        symmetry=profile.length==17;
        corners=profile.length==4;
        preview=new RigEntity(rig.getBlockPos(),Rig.YARD.block.get().defaultBlockState());
        preview.setLevel(Minecraft.getInstance().level);
        preview.hasSail=true;
        previewAlong=new RigEntity(rig.getBlockPos(),Rig.MAST_HOOP.block.get().defaultBlockState());
        previewAlong.setLevel(Minecraft.getInstance().level);
        previewAlong.hasSail=true;
        previewAlong.angle=14;
        along=ForeAft.is(cut);
    }
    private record Key(int x,int y,int w,String label,boolean active,Runnable action) {}
    private final java.util.ArrayList<Key> keys=new java.util.ArrayList<>();
    private float scale;
    private int left,top,fw,fh,fx,fy,dragW,dragH,lastX=-1,lastY;
    private double dragX,dragY;
    private boolean drawing,reading;
    private int brush=1,picker;
    private boolean bucket,typing;
    private String hex="";
    private final float[] hsv=java.awt.Color.RGBtoHSB(129,43,35,null);
    private static final int[] BRUSHES={1,3,5,9,15};
    private double zoom=1,panX,panY;
    private void key(int x,int y,int width,String label,boolean active,Runnable action) {
        keys.add(new Key(x,y,width,label,active,action));
    }
    void page(int next) {
        if(tab!=next) { zoom=1; panX=panY=0; }
        picker=0; typing=false; drawing=false;
        tab=next;
        init();
    }
    @Override protected void init() {
        scale=Math.min(1.4f,Math.min((width-6)/420f,(height-6)/230f));
        left=(int)(width-420*scale)/2;
        top=(int)(height-230*scale)/2;
        keys.clear();
        for(int i=0;i<3;i++) {
            int j=i;
            key(8+i*46,8,45,new String[]{"Molde","Pintar","3D"}[i],tab==i,()->page(j));
        }
        if(tab!=1) key(9,206,86,along?"‹ Redondas":"De lado ›",false,()->{along=!along;init();});
        if(tab!=1 && along) for(var sail:ForeAft.values())
            key(9,31+sail.ordinal()*19,86,sail==ForeAft.CLAW?"Garra":sail.title,cut==sail.cut(),()->{cut=sail.cut();init();});
        else if(tab!=1) for(int i=0;i<SHAPES.length;i++) {
            int j=i<5?i:SailingMath.STUD;
            key(9,35+i*18,86,SHAPES[i],cut==j,()->{
                cut=j;
                if(j==SailingMath.STUD) w=Math.min(w,4);
                if(j==4 && !corners) {profile=new byte[]{16,16,16,16};corners=true;}
                page(0);
            });
        }
        if(tab==0 && along) {
            for(int i=0;i<3;i++) {
                int j=i;
                key(319,45+i*20,92,FABRICS[i],fabric==i,()->{fabric=j;init();});
            }
        } else if(tab==0) {
            key(9,146,86,"Quatro cantos",corners && cut==4,()->{
                if(!corners) profile=new byte[]{profile[0],profile[16],profile[profile.length-17],profile[profile.length-1]};
                cut=4; corners=true; init();
            });
            key(9,166,86,"Borda livre",cut==4 && !corners && !symmetry,()->{
                if(corners) profile=SailingMath.expandCorners(profile);
                if(profile.length==17) {
                    profile=java.util.Arrays.copyOf(profile,34);
                    System.arraycopy(profile,0,profile,17,17);
                }
                cut=4; corners=symmetry=false;init();
            });
            key(9,186,86,"Simétrico",cut==4 && !corners && symmetry,()->{
                if(corners) profile=SailingMath.expandCorners(profile);
                profile=java.util.Arrays.copyOf(profile,17);cut=4;corners=false;symmetry=true;init();
            });
            for(int i=0;i<3;i++) {
                int j=i;
                key(319,45+i*20,92,FABRICS[i],fabric==i,()->{fabric=j;init();});
            }
        } else {
            key(319,34,92,back?"Verso":"Frente",true,()->{back=!back;init();});
            if(tab==1) {
                key(319,54,92,"Escolher foto",false,this::choose);
                key(319,74,92,"Bandeira",false,this::banner);
                key(319,94,44,"Girar",false,()->transform(true));
                key(365,94,46,"Virar",false,()->transform(false));
                key(319,114,92,"Limpar face",false,()->setArt(new byte[0]));
                key(9,34,43,"Pincel",!bucket,()->{bucket=false;init();});
                key(54,34,41,"Balde",bucket,()->{bucket=true;init();});
                for(int i=0;i<BRUSHES.length;i++) {
                    int size=BRUSHES[i];
                    key(9+i*17,54,16,""+size,!bucket&&brush==size,()->{brush=size;bucket=false;init();});
                }
            } else key(319,55,92,"Rizar / abrir",false,()->reef=reef==0?60:reef-20);
        }
        key(319,204,92,"Salvar molde",true,()->{
            if(reading) return;
            int id=java.util.concurrent.ThreadLocalRandom.current().nextInt();
            for(int i=0;i<PARTS;i++)
                PacketDistributor.sendToServer(new LoftEdit(source.getBlockPos(),cut,w,h,fabric,
                        slice(art,i),profile,slice(reverse,i),id,i));
            onClose();
        });
    }

    private byte[] current() { return back && reverse.length>0 ? reverse : art; }
    @Override public void removed() {
        if(paintId!=null) minecraft.getTextureManager().release(paintId);
        paintTexture=null;
        paintId=null;
        uploaded=null;
        super.removed();
    }
    // A single quad per row follows the changing width of the cut. Upload only on edits.
    private void paintImage(GuiGraphics g,byte[] pixels) {
        if(paintTexture==null) {
            paintTexture=new net.minecraft.client.renderer.texture.DynamicTexture(SIZE,SIZE,false);
            paintId=minecraft.getTextureManager().register("sableseas_paint",paintTexture);
        }
        if(uploaded!=pixels) {
            var image=paintTexture.getPixels();
            for(int j=0;j<SIZE;j++) for(int i=0;i<SIZE;i++) {
                int color=rgb(pixels,j*SIZE+i);
                image.setPixelRGBA(i,j,0xff000000|(color&255)<<16|(color&0xff00)|color>>16);
            }
            paintTexture.upload();
            uploaded=pixels;
        }
        g.flush();
        var vc=g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.text(paintId));
        var mat=g.pose().last().pose();
        int light=net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
        for(int j=0;j<SIZE;j++) {
            float v=j/(float)SIZE,next=(j+1)/(float)SIZE;
            float y0=fy+v*fh,y1=fy+next*fh;
            if(y1<31 || y0>=200) continue;
            vc.addVertex(mat,edge(false,v),y0,0).setColor(-1).setUv(0,v).setLight(light);
            vc.addVertex(mat,edge(false,next),y1,0).setColor(-1).setUv(0,next).setLight(light);
            vc.addVertex(mat,edge(true,next),y1,0).setColor(-1).setUv(1,next).setLight(light);
            vc.addVertex(mat,edge(true,v),y0,0).setColor(-1).setUv(1,v).setLight(light);
        }
        g.flush();
    }
    private void setArt(byte[] pixels) {
        uploaded=null;
        if (back) reverse=pixels;
        else art=pixels;
    }
    private static byte[] fill(int color) {
        byte[] pixels=new byte[SailArt.BYTES];
        for(int j=0;j<SIZE;j++) for(int i=0;i<SIZE;i++) put(pixels,i,j,color);
        return pixels;
    }
    private void transform(boolean rotate) {
        var src=current();
        if(src.length==0) return;
        byte[] pixels=new byte[SailArt.BYTES];
        for(int j=0;j<SIZE;j++) for(int i=0;i<SIZE;i++)
            System.arraycopy(src,(j*SIZE+i)*3,pixels,((rotate?i:j)*SIZE+SIZE-1-(rotate?j:i))*3,3);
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
                for(int j=0;j<SIZE;j++) for(int i=0;i<SIZE;i++) {
                    int px=(int)((1+(i+.5)*20/SIZE)*mask.getWidth()/64);
                    int py=(int)((1+(j+.5)*40/SIZE)*mask.getHeight()/64);
                    if((mask.getPixelRGBA(px,py)>>>24)>127) put(pixels,i,j,layer.color().getTextureDiffuseColor());
                }
            } catch(java.io.IOException ex) { message="Padrão indisponível"; return; }
        }
        setArt(pixels);
        message="Bandeira copiada";
    }
    /** The scissor of the game knows nothing of the scale that this window is drawn at. */
    private void clip(GuiGraphics g,int x0,int y0,int x1,int y1) {
        g.enableScissor(left+Math.round(x0*scale),top+Math.round(y0*scale),left+Math.round(x1*scale),top+Math.round(y1*scale));
    }
    private double[] outline() {
        var sail=ForeAft.of(cut);
        var p=new org.joml.Vector3d();
        double s0=0,s1=.5,y0=-.5,y1=.5;
        for(int j=0;j<=8;j++) for(int i=0;i<=8;i++) {
            sail.point(w,h,sail.stay?.6:0,0,1,i/8.,j/8.,p);
            s0=Math.min(s0,-p.z);s1=Math.max(s1,-p.z);y0=Math.min(y0,p.y);y1=Math.max(y1,p.y);
        }
        double unit=Math.min(186/(s1-s0),140/(y1-y0));
        return new double[]{207-unit*(s0+s1)/2,120+unit*(y0+y1)/2,unit};
    }
    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer vc,org.joml.Matrix4f mat,int color,double... c) {
        for(int i=0;i<8;i+=2) vc.addVertex(mat,(float)c[i],(float)c[i+1],0).setColor(color);
    }
    /** The sail seen from the side of the ship, bow to the left. */
    private void showAlong(GuiGraphics g) {
        var sail=ForeAft.of(cut);
        double rake=sail.stay?.6:0;
        var o=outline();
        double ox=o[0],oy=o[1],k=o[2];
        g.flush();
        var vc=g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
        var mat=g.pose().last().pose();
        double top=sail.stay?h+.4:Math.max(.6,.25*w),low=sail.stay?0:-h-.4,run=rake;
        // Leave the line of text above the drawing free.
        top=Math.min(top,(oy-44)/k);
        quad(vc,mat,0xff7a4a2b,ox+k*(run*top-.1),oy-k*top,ox+k*(run*low-.1),oy-k*low,ox+k*(run*low+.1),oy-k*low,ox+k*(run*top+.1),oy-k*top);
        final int n=16;
        var p=new org.joml.Vector3d[(n+1)*(n+1)];
        for(int j=0;j<=n;j++) for(int i=0;i<=n;i++) p[j*(n+1)+i]=sail.point(w,h,rake,0,1,i/(double)n,j/(double)n,new org.joml.Vector3d());
        var pixels=current();
        for(int j=0;j<n;j++) for(int i=0;i<n;i++) {
            var a=p[j*(n+1)+i];var b=p[(j+1)*(n+1)+i];var c=p[(j+1)*(n+1)+i+1];var d=p[j*(n+1)+i+1];
            int color=pixels.length==0?source.color:rgb(pixels,(j*2+1)*SIZE/(2*n)*SIZE+(i*2+1)*SIZE/(2*n));
            double shade=i%2==0?1:.93;
            int tone=0xff000000|(int)((color>>16&255)*shade)<<16|(int)((color>>8&255)*shade)<<8|(int)((color&255)*shade);
            quad(vc,mat,tone,ox-k*a.z,oy-k*a.y,ox-k*b.z,oy-k*b.y,ox-k*c.z,oy-k*c.y,ox-k*d.z,oy-k*d.y);
        }
        for(int q=0;q<2;q++) {
            var s=sail.spar(q,w,h,rake,1);
            if(s==null) continue;
            double dx=s[2]-s[0],dy=s[3]-s[1],len=Math.hypot(dx,dy),ex=-dy/len*.1,ey=dx/len*.1;
            quad(vc,mat,0xff5a3218,ox+k*(s[0]+ex),oy-k*(s[1]+ey),ox+k*(s[0]-ex),oy-k*(s[1]-ey),ox+k*(s[2]-ex),oy-k*(s[3]-ey),ox+k*(s[2]+ex),oy-k*(s[3]+ey));
        }
        g.flush();
    }
    private static String use(ForeAft sail) {
        return switch(sail) {
            case GAFF -> "Força de sobra com vento de lado";
            case BERMUDA -> "A que mais sobe contra o vento";
            case LATEEN -> "Rápida com vento fraco";
            case LUG -> "Simples, boa em qualquer rumo";
            case JUNK -> "Talas de bambu, difícil de rasgar";
            case SPRIT -> "Pra bote, recolhe rente ao mastro";
            case CLAW -> "A mais rápida com vento de través";
            case JIB -> "Na proa, ajuda a subir no vento";
            case STAYSAIL -> "Entre mastros, com retranca";
        };
    }
    private void showSail(GuiGraphics g,float tick) {
        var preview=ForeAft.is(cut)?previewAlong:this.preview;
        preview.cut=cut;
        preview.profile=profile;
        preview.width=w;
        preview.height=h;
        preview.material=fabric;
        preview.opening=reef;
        preview.color=source.color;
        if(!java.util.Arrays.equals(preview.art,art)) preview.art=art.clone();
        if(!java.util.Arrays.equals(preview.reverse,reverse)) preview.reverse=reverse.clone();
        var pose=g.pose();
        g.flush();
        clip(g,104,31,310,200);
        pose.pushPose();
        boolean side=ForeAft.is(cut);
        preview.rake=.6f;
        float scale=137f/Math.max(w,h);
        if(side) {
            var o=outline();
            scale=(float)o[2]*.92f;
            pose.translate(207+(back?-1:1)*(o[0]-207)*.92,120+(o[1]-120)*.92,140);
        } else pose.translate(207,48,140);
        pose.scale(scale,-scale,scale);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees((side?back?270:90:back?0:180)+
                (float)Math.sin(minecraft.level.getGameTime()*.033)*26));
        pose.translate(-.5,-.5,-.5);
        com.mojang.blaze3d.platform.Lighting.setupForFlatItems();
        previewRenderer.render(preview,tick,pose,g.bufferSource(),0xf000f0,0);
        pose.popPose();
        g.flush();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
        g.disableScissor();
    }
    private void box(GuiGraphics g,int x,int y,int w,int h,int color) {
        g.fill(x,y,x+w,y+h,0xff61452d);
        g.fill(x+1,y+1,x+w-1,y+h-1,0xffffedc5);
        g.fill(x+2,y+2,x+w-1,y+h-1,color);
    }
    private void selectColor(int rgb) {
        ink=rgb&0xffffff;
        java.awt.Color.RGBtoHSB(ink>>16,ink>>8&255,ink&255,hsv);
    }
    private void pick(double x,double y) {
        if(picker==1) {
            hsv[1]=(float)Math.clamp((x-11)/81,0,1);
            hsv[2]=(float)Math.clamp((135-y)/58,0,1);
        } else hsv[0]=(float)Math.clamp((x-11)/81,0,1);
        ink=java.awt.Color.HSBtoRGB(hsv[0],hsv[1],hsv[2])&0xffffff;
    }
    private void colorPanel(GuiGraphics g) {
        box(g,9,75,86,63,0xff241408);
        for(int i=0;i<82;i++) {
            g.fill(11+i,77,12+i,136,java.awt.Color.HSBtoRGB(hsv[0],i/81f,1));
            g.fill(11+i,141,12+i,149,java.awt.Color.HSBtoRGB(i/81f,1,1));
        }
        g.fillGradient(11,77,93,136,0x00000000,0xff000000);
        int x=11+Math.round(hsv[1]*81),y=135-Math.round(hsv[2]*58);
        g.renderOutline(x-2,y-2,5,5,0xff000000);
        g.renderOutline(x-1,y-1,3,3,0xffffffff);
        g.renderOutline(10+Math.round(hsv[0]*81),140,3,10,0xffffffff);
        box(g,9,153,21,16,0xff000000|ink);
        box(g,31,153,64,16,typing?0xffffedbf:0xffd6be98);
        text(g,"#"+(typing?hex+"_":String.format("%06X",ink)),36,157);
    }
    private void acceptHex(String value) {
        if(value.matches("[0-9a-fA-F]{6}")) {
            selectColor(Integer.parseInt(value,16));
            typing=false;
        } else message="Use 6 dígitos de 0 a F";
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(!typing) return super.keyPressed(key,scan,mods);
        if(key==256) typing=false;
        else if(key==259 && !hex.isEmpty()) hex=hex.substring(0,hex.length()-1);
        else if(key==257 || key==335) acceptHex(hex);
        else if(isPaste(key)) acceptHex(minecraft.keyboardHandler.getClipboard().trim().replaceFirst("^#",""));
        return true;
    }
    @Override public boolean charTyped(char c,int mods) {
        if(!typing) return super.charTyped(c,mods);
        if(Character.digit(c,16)>=0 && hex.length()<6) hex+=Character.toUpperCase(c);
        if(hex.length()==6) acceptHex(hex);
        return true;
    }
    private void text(GuiGraphics g,String s,int x,int y) {g.drawString(font,s,x,y,0xff422c21,false);}
    private void bounds() {
        float unit=Math.min(182f/w,143f/h);
        fw=(int)Math.round(unit*w*zoom);
        fh=(int)Math.round(unit*h*zoom);
        panX=Math.clamp(panX,-fw/2.,fw/2.);
        panY=Math.clamp(panY,-fh/2.,fh/2.);
        fx=207-fw/2+(int)Math.round(panX);
        fy=115-fh/2+(int)Math.round(panY);
    }
    private int edge(boolean right,double v) {
        return fx+(int)Math.round(fw*(.5+SailingMath.offset(cut,v,profile)+(right?.5:-.5)*SailingMath.span(cut,v,profile)));
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        g.fill(0,0,width,height,0x970c0a08);
        int px=(int)((mx-left)/scale),py=(int)((my-top)/scale);
        g.pose().pushPose();g.pose().translate(left,top,0);g.pose().scale(scale,scale,1);
        box(g,0,0,420,230,0xff795837);
        box(g,5,5,410,220,0xffe6d1ac);
        box(g,101,29,212,173,0xffc6a476);
        for(int i=104;i<312;i+=8)g.fill(i,31,i+1,201,0x57fff4ce);
        for(int j=32;j<201;j+=8)g.fill(103,j,312,j+1,0x57fff4ce);
        for(int x:new int[]{1,412}) for(int y:new int[]{1,222}) box(g,x,y,7,7,0xffdda245);
        text(g,tab==0?ForeAft.is(cut)?"Vela de lado, vista de bombordo":"Arraste os cantos para ajustar a vela":tab==1?"Esq pinta • Dir apaga • Alt + clique pega cor":"Prévia da vela",153,13);
        for(var k:keys) {
            boolean hover=px>=k.x && px<k.x+k.w && py>=k.y && py<k.y+17;
            box(g,k.x,k.y,k.w,17,hover?0xffffcc70:k.active?0xffdaa24a:0xffd6be98);
            text(g,k.label,k.x+(k.w-font.width(k.label))/2,k.y+5);
        }
        bounds();
        if(tab==2) showSail(g,tick);
        else {
            clip(g,103,31,311,200);
            var image=current();
            boolean flat=tab==0 && ForeAft.is(cut);
            if(flat) showAlong(g);
            else if(image.length!=0) paintImage(g,image);
            if(!flat && (image.length==0 || tab==0)) for(int j=0;j<SIZE;j++) {
                double v=(j+.5)/SIZE;
                int x0=edge(false,v),x1=edge(true,v),y0=fy+j*fh/SIZE,y1=fy+(j+1)*fh/SIZE;
                if(y1<31 || y0>=200 || y1<=y0) continue;
                if(image.length==0) g.fill(x0,y0,x1,y1,0xff000000|source.color);
                if(tab==0) for(int i=0;i<=w;i++) {
                    int x=x0+i*(x1-x0)/w;g.fill(x,y0,x+1,y1,0x30482c10);
                }
            }
            g.disableScissor();
            if(flat) {
                text(g,use(ForeAft.of(cut)),111,33);
                text(g,(ForeAft.of(cut).stay?"Vai num estai":"Vai num aro de mastro")+" • arraste o pano",104,209);
                text(g,"Tecido",320,33);
            } else if(tab==0) {
                box(g,fx-1,fy-3,fw+2,6,0xff946132);
                for(int i=0;i<4;i++) box(g,edge(i>=2,i%2)-4,fy+fh*(i%2)-4,9,9,0xffefae37);
                text(g,w+" m",199,fy+fh+6);
                text(g,h+" m",105,115);
                text(g,"Tecido",320,33);
                text(g,cut==SailingMath.STUD?"Par para as pontas da verga, até 4 m":"Direito nos cantos muda o tamanho",104,209);
            } else {
                for(var dye:net.minecraft.world.item.DyeColor.values()) {
                    int i=dye.getId(),x=318+i%8*12,y=139+i/8*13,rgb=dye.getTextureDiffuseColor()&0xffffff;
                    if(ink==rgb)g.fill(x-1,y-1,x+12,y+12,0xff100900);
                    box(g,x,y,11,11,0xff000000|rgb);
                }
                colorPanel(g);
                text(g,typing?"Digite ou cole uma cor #RRGGBB":message,104,209);
                text(g,SIZE+" × "+SIZE+" px",12,174);
                text(g,"Roda • zoom",12,189);
                text(g,"Meio • mover",12,204);
            }
        }
        if(tab!=1) {
            text(g,"Largura  "+w+" m",321,123);
            text(g,"Altura    "+h+" m",321,137);
            text(g,FABRICS[fabric],321,151);
        }
        text(g,"Área  "+Math.round(w*h*SailingMath.area(cut,profile)*10)/10.+" m²",320,172);
        text(g,"Lã necessária  "+SailingMath.cost(w,h,cut,profile,fabric),320,187);
        g.pose().popPose();
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick) {}
    private boolean inCanvas(double x,double y) { return x>=103 && x<311 && y>=31 && y<200; }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        double mx=(x-left)/scale,my=(y-top)/scale;
        if(tab!=1 || !inCanvas(mx,my)) return false;
        double before=zoom;
        zoom=Math.clamp(zoom*Math.pow(1.3,dy),1,12);
        panX=zoom==1?0:mx-207-(mx-207-panX)*zoom/before;
        panY=zoom==1?0:my-115-(my-115-panY)*zoom/before;
        lastX=-1;
        bounds();
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int b) {
        double mx=(x-left)/scale,my=(y-top)/scale;
        handle=lastX=-1;drawing=false;typing=false;picker=0;
        if(tab==1 && b==0 && mx>=9 && mx<95) {
            if(my>=75 && my<138) picker=1;
            if(my>=139 && my<151) picker=2;
            if(picker!=0) {pick(mx,my);return true;}
            if(my>=153 && my<169) {typing=true;hex="";return true;}
        }
        if(b==0) for(var k:keys) if(mx>=k.x && mx<k.x+k.w && my>=k.y && my<k.y+17) {
            k.action.run();return true;
        }
        if(tab==1 && mx>=318 && mx<414 && my>=139 && my<165) {
            selectColor(net.minecraft.world.item.DyeColor.byId((int)(mx-318)/12+(int)(my-139)/13*8).getTextureDiffuseColor());
            return true;
        }
        bounds();
        if(tab==0 && ForeAft.is(cut) && inCanvas(mx,my)) {
            handle=3;dragX=mx;dragY=my;dragW=w;dragH=h;return true;
        }
        if(tab==0) for(int i=0;i<4;i++) if(Math.abs(mx-edge(i>=2,i%2))<=6 && Math.abs(my-fy-fh*(i%2))<=6) {
            handle=i;dragX=mx;dragY=my;dragW=w;dragH=h;return true;
        }
        if(b==2 && tab==1 && inCanvas(mx,my)) return true;
        if(tab==1 && b==0 && hasAltDown() && inCanvas(mx,my)) {
            double v=(my-fy)/fh;
            if(v<0 || v>=1) return false;
            int a=edge(false,v),z=edge(true,v);
            if(mx<a || mx>=z) return false;
            int pixel=(int)(v*SIZE)*SIZE+(int)((mx-a)*SIZE/(z-a));
            selectColor(current().length==0?source.color:rgb(current(),pixel));
            message="Cor copiada da vela";
            return true;
        }
        boolean applied=draw(mx,my,b);
        drawing=applied && !(tab==1 && bucket);
        return applied;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy) {
        double mx=(x-left)/scale,my=(y-top)/scale;
        if(picker!=0) {pick(mx,my);return true;}
        if(b==2 && tab==1) {
            panX+=dx/scale;panY+=dy/scale;
            bounds();return true;
        }
        if(handle>=0) {
            if(b==0 && corners && cut==4) SailingMath.moveCorner(profile,handle,(mx-fx)/fw);
            else w=Math.clamp(Math.round(dragW+(mx-dragX)*(handle<2?-1:1)/9),2,cut==SailingMath.STUD?4:12);
            h=Math.clamp(Math.round(dragH+(my-dragY)*(handle%2==0?-1:1)/9),2,12);
            return true;
        }
        return drawing && draw(mx,my,b);
    }
    @Override public boolean mouseReleased(double x,double y,int b) {
        handle=lastX=-1;drawing=false;picker=0;return true;
    }
    private boolean draw(double x,double y,int b) {
        if(!inCanvas(x,y) || b>1) return false;
        double v=(y-fy)/fh;
        if(v<0 || v>=1 || x<fx || x>=fx+fw || tab==2 || reading) return false;
        if(tab==0) {
            if(corners || cut!=4) return false;
            double u=(x-fx)/fw;
            profile[(!symmetry && u>.5?17:0)+(int)Math.round(v*16)]=(byte)Math.clamp(Math.round(Math.abs(u-.5)*32),1,16);
            return true;
        }
        int a=edge(false,v),z=edge(true,v);
        if(x<a || x>=z) return false;
        int ix=(int)((x-a)*SIZE/(z-a)),iy=(int)(v*SIZE);
        var data=current();
        if(data.length==0)data=fill(source.color);
        if(back && reverse.length==0)data=data.clone();
        if(bucket) {
            SailArt.bucket(data,ix,iy,b==1?source.color:ink);
            setArt(data);
            return true;
        }
        if(lastX<0){lastX=ix;lastY=iy;}
        int steps=Math.max(1,Math.max(Math.abs(ix-lastX),Math.abs(iy-lastY)));
        for(int k=1;k<=steps;k++){
            int cx=lastX+(ix-lastX)*k/steps,cy=lastY+(iy-lastY)*k/steps;
            for(int j=Math.max(0,cy-brush/2);j<=Math.min(SIZE-1,cy+brush/2);j++)
                for(int i=Math.max(0,cx-brush/2);i<=Math.min(SIZE-1,cx+brush/2);i++)
                    if((i-cx)*(i-cx)+(j-cy)*(j-cy)<=brush*brush/4) put(data,i,j,b==1?source.color:ink);
        }
        lastX=ix;lastY=iy;setArt(data);return true;
    }
    private void choose() {
        if(reading) return;
        try(var stack=org.lwjgl.system.MemoryStack.stackPush()) {
            var filters=stack.pointers(stack.UTF8("*.png"),stack.UTF8("*.jpg"),stack.UTF8("*.jpeg"));
            String path=org.lwjgl.util.tinyfd.TinyFileDialogs.tinyfd_openFileDialog("Escolher estampa", "",filters,"PNG / JPEG",false);
            if(path!=null)onFilesDrop(List.of(Path.of(path)));
        } catch(RuntimeException | LinkageError ex) {message="Arraste o arquivo para a tela";}
    }
    @Override public void onFilesDrop(List<Path> paths) {
        if (paths.size()!=1 || reading) return;
        page(1);reading=true;message="Lendo foto…";
        boolean face=back;
        java.util.concurrent.CompletableFuture.supplyAsync(()->SailArt.readPhoto(paths.getFirst(),source.color),net.minecraft.Util.backgroundExecutor())
            .whenCompleteAsync((data,error)->{
                reading=false;
                if(error!=null) {message="PNG/JPEG até 16 MB e 8192 px";return;}
                if(face) reverse=data; else art=data;
                back=face;message="Foto aplicada • salve o molde";init();
            },minecraft);
    }
    @Override public boolean isPauseScreen() { return false; }
}
