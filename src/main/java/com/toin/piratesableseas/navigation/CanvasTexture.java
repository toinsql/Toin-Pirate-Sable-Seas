package com.toin.piratesableseas.navigation;

import java.util.Arrays;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** UVs cover a whole piece of sailcloth. The stitch spacing stays close to 16 texels per metre. */
final class CanvasTexture {
    private static final LinkedHashMap<Key,ResourceLocation> CACHE=new LinkedHashMap<>(32,.75f,true);
    /** Goes up whenever pictures are thrown away, so nobody keeps drawing with one of them. */
    static int dropped;
    private record Key(int width,int height,int tint,int fabric,int damage,int tear,byte[] art) {
        @Override public boolean equals(Object o) {
            return o instanceof Key k && k.width==width && k.height==height && k.tint==tint &&
                    k.fabric==fabric && k.damage==damage && k.tear==tear && Arrays.equals(k.art,art);
        }
        @Override public int hashCode() {
            return (((width*31+height)*31+fabric)*31+damage)*31+tint+tear+Arrays.hashCode(art);
        }
    }

    static RenderType get(RigEntity r,byte[] art) {
        var key=new Key(r.width,r.height,r.color,r.material,r.damage,art.length>0 && art==r.reverse ? r.tear^255 : r.tear,art);
        var id=CACHE.get(key);
        if (id==null) {
            var manager=Minecraft.getInstance().getTextureManager();
            if (CACHE.size()>=96) { manager.release(CACHE.pollFirstEntry().getValue()); dropped++; }
            id=manager.register("sableseas_canvas",bake(key));
            CACHE.put(key,id);
        }
        return RenderType.entityCutout(id);
    }

    static void clear() {
        var manager=Minecraft.getInstance().getTextureManager();
        CACHE.values().forEach(manager::release);
        CACHE.clear();
        dropped++;
    }

    private static DynamicTexture bake(Key k) {
        int size=(int)Math.sqrt(k.art.length/3);
        // A small memory gets eight threads to the metre instead of sixteen. Painted sails keep their picture.
        int fine=com.toin.piratesableseas.client.Quality.now().looks()>1?8:16;
        int w=Math.max(size,k.width*fine),h=Math.max(size,k.height*fine);
        var tex=new DynamicTexture(w,h,false);
        var pixels=tex.getPixels();
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int edge=Math.min(Math.min(x,w-1-x),Math.min(y,h-1-y));
            int rgb=k.tint;
            if (k.art.length!=0) {
                int i=3*((y*size/h)*size+x*size/w);
                rgb=(k.art[i]&255)<<16|(k.art[i+1]&255)<<8|(k.art[i+2]&255);
            }
            int grain=(x*113+y*157+x*y*7) & 15;
            double value=1+(grain-8)*.003+(x%2==0?.01:-.01);
            int seam=x*k.width*16/w%16;
            if (seam==0) value*=.84;
            if (seam==1) value*=1.04;
            if (edge==2 && (x+y)%3==1) value*=.75;
            if (edge<=1) value*=edge==0?.57:.84;
            if (k.fabric==2 && edge==1) rgb=0xbb8c56;
            int corner=Math.min(x,w-x-1)+Math.min(y,h-y-1);
            if (corner<7) value*=.82;
            if (corner<3) rgb=0x996129;
            int a=255;
            if (k.damage>0 && edge>1) {
                double dx=(x-(k.tear&255)*w/255.)*16/fine,dy=(y-((k.tear>>8)&255)*h/255.)*16/fine;
                double radius=Math.hypot(dx+.34*dy,dy*.58)+grain*.13;
                if (radius<k.damage*2.1+1) a=0;
                else if (radius<k.damage*2.1+2) value*=.53;
            }
            int red=Math.min(255,(int)((rgb>>16&255)*value));
            int green=Math.min(255,(int)((rgb>>8&255)*value));
            int blue=Math.min(255,(int)((rgb&255)*value));
            pixels.setPixelRGBA(x,y,a<<24|blue<<16|green<<8|red);
        }
        tex.upload();
        return tex;
    }
}
