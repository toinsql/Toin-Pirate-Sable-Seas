package com.toin.piratesableseas.client.giants;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.toin.piratesableseas.client.*;
import com.toin.piratesableseas.giants.*;
import com.toin.piratesableseas.giants.body.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.*;

/**
 * Draws the same mesh that is solid. Without a shader pack this happens in passes of its own around the ocean, so a body
 * far beyond the compiled chunks still shows and its soft parts blend on the right side of the water. A shader pack only
 * understands the game's entity types, so then it goes through the ordinary entity pass.
 */
public final class GiantRenderer extends EntityRenderer<Giant> {
    private static final Map<String,ResourceLocation> TEXTURES=new HashMap<>();
    private static float[] px=new float[0],py=px,pz=px,frame=new float[0];
    private static int[] stamp=new int[0];
    private static int turn;
    /** Vertices drawn and nanoseconds spent in the last frame, for the measurements. */
    public static int drawn;
    public static long spent;
    private static int drawing;
    private static long spending;

    GiantRenderer(EntityRendererProvider.Context context) { super(context); }

    static ResourceLocation texture(String name,boolean glow) {
        return TEXTURES.computeIfAbsent(glow?name+"_glow":name,n->{
            var at=GiantClient.id("textures/giants/"+n+".png");
            Minecraft.getInstance().getTextureManager().register(at,new Skin(at));
            return at;
        });
    }
    /** They come back in the new size the next time a body is drawn. */
    static void drop() { TEXTURES.values().forEach(Minecraft.getInstance().getTextureManager()::release); TEXTURES.clear(); }
    /** Pixel art up close, but with smaller copies for the distance, or a far body would crawl with noise. */
    private static final class Skin extends SimpleTexture {
        Skin(ResourceLocation at) { super(at); }
        @Override public void load(ResourceManager manager) throws java.io.IOException {
            boolean glow=location.getPath().endsWith("_glow.png");
            if(!glow && Quality.now().looks()<=1) super.load(manager);
            else try(var stream=manager.open(location)) {
                var small=CardTexture.fit(com.mojang.blaze3d.platform.NativeImage.read(stream));
                // Our additive maps store black, not transparency. E-LITE copies that
                // alpha into the scene. Keep RGB intact for the native ocean pass.
                if(glow) for(int y=0;y<small.getHeight();y++) for(int x=0;x<small.getWidth();x++) {
                    int c=small.getPixelRGBA(x,y);
                    if((c & 0xffffff)==0 && c!=0) small.setPixelRGBA(x,y,0);
                }
                Runnable send=()->{ try(small) { com.mojang.blaze3d.platform.TextureUtil.prepareImage(getId(),small.getWidth(),small.getHeight()); small.upload(0,0,0,false); } };
                if(RenderSystem.isOnRenderThreadOrInit()) send.run(); else RenderSystem.recordRenderCall(send::run);
            }
            Runnable shrink=()->{
                bind();
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL12.GL_TEXTURE_MAX_LEVEL,3);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_NEAREST_MIPMAP_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_NEAREST);
            };
            if(RenderSystem.isOnRenderThreadOrInit()) shrink.run(); else RenderSystem.recordRenderCall(shrink::run);
        }
    }
    @Override public ResourceLocation getTextureLocation(Giant g) { return texture(g.skin(),false); }
    @Override public boolean shouldRender(Giant g,Frustum frustum,double x,double y,double z) {
        return packed() && g.drawn1!=null && (IrisCompat.isShadowPass() || frustum.isVisible(g.getBoundingBox().inflate(2)));
    }
    private static boolean packed() { var l=Minecraft.getInstance().level; return l!=null && IrisCompat.isShaderPackActive(l.getGameTime()); }

    /** Shader packs: vanilla vertices, vanilla types. */
    @Override public void render(Giant g,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        if(g.drawn1==null) return;
        var skin=texture(g.skin(),false);
        var pose=stack.last();
        prepare(g,partial,0,0,0);
        if(g.ghost()>=1.99f) return;
        boolean ghost=g.ghost()>0;
        if (ghost && IrisCompat.isShadowPass()) return;
        float visibility = Mth.clamp(2 - g.ghost(), 0, 1);
        int tint = ghost ? (int)(150 * visibility) << 24 | 0x9fffe8 : 0xffffffff;
        emit(g,buffers.getBuffer(ghost?RenderType.entityTranslucent(skin):RenderType.entityCutoutNoCull(skin)),pose,false,tint,h->!h.soft());
        if(has(g,h->h.soft())) emit(g,buffers.getBuffer(RenderType.entityTranslucent(skin)),pose,false,tint,h->h.soft());
        if(!IrisCompat.isShadowPass() && g.glow()>.05f) emit(g,buffers.getBuffer(RenderType.eyes(texture(g.skin(),true))),pose,true,shade(g.glow() * visibility),h->true);
    }
    private static int shade(float k) { int v=(int)(Mth.clamp(k,0,1)*255); return 0xff000000|v<<16|v<<8|v; }

    // ------------------------------------------------------------ passes of our own
    static void stage(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        spent=spending; drawn=drawing; spending=0; drawing=0;
        if(!ready(event)) return;
        long start=System.nanoTime();
        for(var g:Giants.in(Minecraft.getInstance().level)) if(g.ghost()<=0 && seen(g,event)) pass(g,event);
        for(var g:Giants.in(Minecraft.getInstance().level)) if(has(g,Body.Hunk::soft) && seen(g,event)) soft(g,event,true);
        spending+=System.nanoTime()-start;
    }
    static void late(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || !ready(event)) return;
        for(var g:Giants.in(Minecraft.getInstance().level)) if(has(g,Body.Hunk::soft) && seen(g,event)) soft(g,event,false);
        // The sea is there by now, and shows through them.
        for(var g:Giants.in(Minecraft.getInstance().level)) if(g.ghost()>0 && g.ghost()<1.99f && seen(g,event)) pass(g,event);
    }
    private static boolean ready(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();
        return mc.level!=null && GiantClient.body!=null && !Giants.in(mc.level).isEmpty() && !packed();
    }
    private static boolean seen(Giant g,RenderLevelStageEvent event) { return g.drawn1!=null && !g.isRemoved() && event.getFrustum().isVisible(g.getBoundingBox().inflate(3)); }
    private static boolean has(Giant g,java.util.function.Predicate<Body.Hunk> which) {
        for(var h:g.body.hunks) if(which.test(h) && Shape.there(h,g.flensed(),g.gone())) return true;
        return false;
    }
    private static void uniforms(Giant g,RenderLevelStageEvent event,Vec3 cam,float partial,boolean soft) {
        var s=GiantClient.body;
        double sea=Waters.surface(g.level(),g.getX(),g.getZ());
        s.safeGetUniform("Sea").set((float)(sea-cam.y),(g.level().getGameTime()%72000+partial)/20f,(float)Mth.positiveModulo(cam.x,4096),(float)Mth.positiveModulo(cam.z,4096));
        s.safeGetUniform("Hide").set(g.shine(),g.glow()*(1+.12f*Mth.sin((g.tickCount+partial)*.13f)),soft?.8f:.12f,g.ghost());
        RenderSystem.setShaderTexture(3,texture(g.skin(),true));
    }
    private static void pass(Giant g,RenderLevelStageEvent event) {
        var cam=event.getCamera().getPosition();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        prepare(g,partial,cam.x,cam.y,cam.z);
        boolean ghost=g.ghost()>0;
        if(ghost) {
            // Depth alone first, so that only the nearest side of it is seen through.
            var first=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);
            emit(g,first,null,false,0xffffffff,h->!h.soft());
            RenderSystem.colorMask(false,false,false,false);
            finish(first,Types.of(g.skin(),false),g,event,cam,partial,false);
            RenderSystem.colorMask(true,true,true,true);
        }
        var out=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);
        emit(g,out,null,false,0xffffffff,h->!h.soft());
        finish(out,Types.of(g.skin(),ghost),g,event,cam,partial,false);
    }
    /** Jelly, sails of skin, lures: the half under the sea before the water is drawn, the other half after. */
    private static void soft(Giant g,RenderLevelStageEvent event,boolean below) {
        var cam=event.getCamera().getPosition();
        float partial=event.getPartialTick().getGameTimeDeltaPartialTick(false);
        prepare(g,partial,cam.x,cam.y,cam.z);
        double sea=Waters.surface(g.level(),g.getX(),g.getZ())-g.getY();
        var solid=g.solid;
        if(solid==null) return;
        var out=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);
        emit(g,out,null,false,0xffffffff,h->h.soft() && (solid.middle(h.index)[1]-solid.y<sea)==below);
        finish(out,Types.of(g.skin(),true),g,event,cam,partial,true);
    }
    private static void finish(BufferBuilder out,RenderType type,Giant g,RenderLevelStageEvent event,Vec3 cam,float partial,boolean soft) {
        var mesh=out.build();
        if(mesh==null) return;
        drawing+=mesh.drawState().vertexCount();
        uniforms(g,event,cam,partial,soft);
        type.draw(mesh);
    }

    // ------------------------------------------------------------ vertices
    private static double ox,oy,oz;
    private static float[] f0,f1;
    private static float mixed;
    private static void prepare(Giant g,float partial,double cx,double cy,double cz) {
        turn++;
        int n=g.body.vertex.length/3;
        if(px.length<n) { px=new float[n]; py=new float[n]; pz=new float[n]; stamp=new int[n]; turn=1; }
        var a=g.drawn0;
        var b=g.drawn1;
        if(frame.length<b.length) frame=new float[b.length];
        for(int i=0;i<b.length;i++) frame[i]=a[i]+(b[i]-a[i])*partial;
        if(cx==0 && cy==0 && cz==0) { ox=oy=oz=0; return; }
        ox=Mth.lerp(partial,g.xo,g.getX())-cx;
        oy=Mth.lerp(partial,g.yo,g.getY())-cy;
        oz=Mth.lerp(partial,g.zo,g.getZ())-cz;
    }
    private static void skin(Body body,int v) {
        if(stamp[v]==turn) return;
        stamp[v]=turn;
        float x=body.vertex[v*3],y=body.vertex[v*3+1],z=body.vertex[v*3+2],w=body.weight[v];
        int a=body.first[v]*12;
        var f=frame;
        float X=f[a]*x+f[a+1]*y+f[a+2]*z+f[a+3],Y=f[a+4]*x+f[a+5]*y+f[a+6]*z+f[a+7],Z=f[a+8]*x+f[a+9]*y+f[a+10]*z+f[a+11];
        if(w<1) {
            int b=body.second[v]*12;
            float u=1-w;
            X=X*w+u*(f[b]*x+f[b+1]*y+f[b+2]*z+f[b+3]);
            Y=Y*w+u*(f[b+4]*x+f[b+5]*y+f[b+6]*z+f[b+7]);
            Z=Z*w+u*(f[b+8]*x+f[b+9]*y+f[b+10]*z+f[b+11]);
        }
        px[v]=(float)(X+ox); py[v]=(float)(Y+oy); pz[v]=(float)(Z+oz);
    }
    private static void emit(Giant g,VertexConsumer out,PoseStack.Pose pose,boolean bright,int color,java.util.function.Predicate<Body.Hunk> which) {
        var body=g.body;
        long flensed=g.flensed(),gone=g.gone();
        boolean open=(flensed|gone)!=0;
        var lights=lights(g);
        var n=new org.joml.Vector3f();
        for(var h:body.hunks) {
            if(!Shape.there(h,flensed,gone) || !which.test(h)) continue;
            int light=bright?LightTexture.FULL_BRIGHT:lights[h.index];
            for(int pass=0;pass<(open && !h.bone()?2:1);pass++) {
                var quads=pass==0?h.quads:h.caps;
                var uv=pass==0?h.uv:h.capUv;
                var normal=pass==0?h.normal:h.capNormal;
                for(int k=0;k<quads.length;k++) {
                    int v=quads[k];
                    skin(body,v);
                    int a=body.first[v]*12;
                    float nx=normal[k*3]/127f,ny=normal[k*3+1]/127f,nz=normal[k*3+2]/127f;
                    var f=frame;
                    n.set(f[a]*nx+f[a+1]*ny+f[a+2]*nz,f[a+4]*nx+f[a+5]*ny+f[a+6]*nz,f[a+8]*nx+f[a+9]*ny+f[a+10]*nz).normalize();
                    if(pose==null) out.addVertex(px[v],py[v],pz[v],color,uv[k*2],uv[k*2+1],OverlayTexture.NO_OVERLAY,light,n.x,n.y,n.z);
                    else out.addVertex(pose,px[v],py[v],pz[v]).setColor(color).setUv(uv[k*2],uv[k*2+1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,n.x,n.y,n.z);
                }
            }
        }
    }

    // ------------------------------------------------------------ light
    private static final Map<Giant,int[]> LIGHTS=new WeakHashMap<>();
    private static final BlockPos.MutableBlockPos AT=new BlockPos.MutableBlockPos();
    /** The game darkens water a level per block, which would turn every body into a black hole. The sun reaches these further down. */
    private static int[] lights(Giant g) {
        var all=LIGHTS.get(g);
        boolean first=all==null;
        if(first) LIGHTS.put(g,all=new int[g.body.hunks.length]);
        var s=g.solid;
        if(s==null) return all;
        double sea=Waters.surface(g.level(),g.getX(),g.getZ());
        int step=first?1:12,start=first?0:g.lit++%step;
        for(int i=start;i<all.length;i+=step) {
            if(s.reach(i)==0 && !g.body.hunks[i].air()) continue;
            var p=s.middle(i);
            double up=p[1]+s.reach(i)*.7;
            AT.set(p[0],up,p[2]);
            int block=g.level().getBrightness(LightLayer.BLOCK,AT),sky=g.level().getBrightness(LightLayer.SKY,AT);
            if(up<sea) {
                AT.setY((int)Math.floor(sea)+2);
                int over=g.level().getBrightness(LightLayer.SKY,AT);
                sky=Math.max(sky,(int)Math.max(Math.min(over,5),over-(sea-up)*.42));
            }
            all[i]=LightTexture.pack(Math.max(block,g.ember()),sky);
        }
        return all;
    }

    private static final class Types extends RenderType {
        private static final Map<String,RenderType> ALL=new HashMap<>();
        private Types() { super("",DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,0,false,false,()->{},()->{}); }
        static RenderType of(String skin,boolean soft) {
            return ALL.computeIfAbsent(skin+soft,k->create("sableseas_giant_"+k,DefaultVertexFormat.NEW_ENTITY,VertexFormat.Mode.QUADS,1<<18,false,false,
                    CompositeState.builder().setShaderState(new ShaderStateShard(()->GiantClient.body)).setTextureState(new TextureStateShard(texture(skin,false),false,false) {
                                @Override public void setupRenderState() { RenderSystem.setShaderTexture(0,texture(skin,false)); }
                            })
                            .setTransparencyState(soft?TRANSLUCENT_TRANSPARENCY:NO_TRANSPARENCY).setCullState(NO_CULL).setLightmapState(LIGHTMAP).setOverlayState(OVERLAY)
                            .setWriteMaskState(COLOR_DEPTH_WRITE).createCompositeState(false)));
        }
    }
}
