package com.toin.calmaria.water;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.SectionPos;

/** The outer blocks of one ship, as the physics engine knows them. */
final class Hull {
    private final Long2ObjectOpenHashMap<int[]> sections=new Long2ObjectOpenHashMap<>();
    private boolean dirty=true;
    /** Corner that the block positions below are counted from. */
    int originX,originY,originZ;
    int count;
    float[] x=new float[0],y=x,z=x,lift=x;
    /** Sums over the wet volume of each block, seen from the centre of mass and along the axes of the world. */
    final double[] wet=new double[13];
    /** Tick, place and turn that the sums were made for. */
    long madeAt=Long.MIN_VALUE;
    double atX,atY,atZ,turnX,turnY,turnZ,turnW;
    boolean dry=true;

    /** The array is Sable's own, made for this one call. Nobody else writes to it. */
    void put(int x,int y,int z,int[] data) { sections.put(SectionPos.asLong(x,y,z),data); dirty=true; }
    void change(int x,int y,int z,int packed) {
        long key=SectionPos.asLong(x>>4,y>>4,z>>4);
        int[] data=sections.get(key);
        if(data==null) sections.put(key,data=new int[4096]);
        int at=(x&15)|(z&15)<<4|(y&15)<<8;
        if(data[at]!=packed) { data[at]=packed; dirty=true; }
    }
    /** Interior blocks (4) and empty ones (0) never touch water. */
    private static boolean outer(int packed) { int state=packed&0xFFFF; return packed>>>16!=0 && state!=0 && state!=4 && !Colliders.isLiquid(packed); }
    void refresh() {
        if(!dirty) return;
        dirty=false;
        madeAt=Long.MIN_VALUE;
        int n=0;
        originX=originY=originZ=Integer.MAX_VALUE;
        for(var e:sections.long2ObjectEntrySet()) {
            int found=0;
            for(int packed:e.getValue()) if(outer(packed)) found++;
            if(found==0) continue;
            n+=found;
            originX=Math.min(originX,SectionPos.x(e.getLongKey())<<4);
            originY=Math.min(originY,SectionPos.y(e.getLongKey())<<4);
            originZ=Math.min(originZ,SectionPos.z(e.getLongKey())<<4);
        }
        count=n;
        if(x.length<n || x.length>n*2+64) { x=new float[n]; y=new float[n]; z=new float[n]; lift=new float[n]; }
        int i=0;
        for(var e:sections.long2ObjectEntrySet()) {
            int[] data=e.getValue();
            float bx=(SectionPos.x(e.getLongKey())<<4)-originX+.5f,by=(SectionPos.y(e.getLongKey())<<4)-originY+.5f,bz=(SectionPos.z(e.getLongKey())<<4)-originZ+.5f;
            for(int at=0;at<4096;at++) {
                if(!outer(data[at])) continue;
                x[i]=bx+(at&15); y[i]=by+(at>>8); z[i]=bz+(at>>4&15);
                lift[i++]=(float)Colliders.volume(data[at]);
            }
        }
    }
}
