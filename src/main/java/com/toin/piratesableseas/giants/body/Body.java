package com.toin.piratesableseas.giants.body;

import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The sculpted mesh of one giant, written by tools/giants. Both sides read the same file: the client draws its
 * triangles and everybody collides with those same triangles, so there is no separate hitbox to go wrong.
 * This package has no Minecraft in it, which lets the art bench run the real animation.
 */
public final class Body {
    public static final int BONE=1,SOFT=2,WEAK=4,ARMOR=8,AIR=16;
    private static final Map<String,Body> ALL=new ConcurrentHashMap<>();

    public final String name;
    public final String[] bones;
    public final int[] parent;
    /** Joints, three numbers each, in the space of the sculpture. */
    public final float[] pivot;
    public final float[] vertex;
    public final short[] first,second;
    public final float[] weight;
    public final int cuts;
    public final Hunk[] hunks;
    private final Map<String,Integer> index=new HashMap<>();

    /** One convex piece between two rings. */
    public static final class Hunk {
        public int index;
        public String part;
        public int flags,cut;
        /** The last two are the middles of the rings. */
        public int[] verts;
        /** Four vertices per face, with their texture and normals. Caps are only seen when the neighbour is gone. */
        public int[] quads,caps;
        public float[] uv,capUv;
        public byte[] normal,capNormal;
        /** The same faces, by position inside {@link #verts}. */
        public int[] local;
        public float radius;
        public boolean bone() { return (flags&BONE)!=0; }
        public boolean soft() { return (flags&SOFT)!=0; }
        public boolean weak() { return (flags&WEAK)!=0; }
        public boolean armor() { return (flags&ARMOR)!=0; }
        /** Only drawn: nothing stands on it, nothing hits it. */
        public boolean air() { return (flags&AIR)!=0; }
        public int from() { return verts[verts.length-2]; }
        public int to() { return verts[verts.length-1]; }
    }

    public Body(String name,InputStream source) throws IOException {
        this.name=name;
        var in=new DataInputStream(new BufferedInputStream(source));
        if(in.readInt()!=0x47494131) throw new IOException("Not a body: "+name);
        int n=in.readUnsignedShort();
        bones=new String[n];
        parent=new int[n];
        pivot=new float[n*3];
        for(int i=0;i<n;i++) {
            bones[i]=in.readUTF();
            index.put(bones[i],i);
            parent[i]=in.readShort();
            for(int k=0;k<3;k++) pivot[i*3+k]=in.readFloat();
        }
        int v=in.readInt();
        vertex=new float[v*3];
        first=new short[v];
        second=new short[v];
        weight=new float[v];
        for(int i=0;i<v;i++) {
            for(int k=0;k<3;k++) vertex[i*3+k]=in.readFloat();
            first[i]=in.readShort();
            second[i]=in.readShort();
            weight[i]=in.readUnsignedByte()/255f;
        }
        cuts=in.readUnsignedShort();
        hunks=new Hunk[in.readUnsignedShort()];
        for(int i=0;i<hunks.length;i++) {
            var h=hunks[i]=new Hunk();
            h.index=i;
            h.part=in.readUTF();
            h.flags=in.readUnsignedByte();
            h.cut=in.readShort();
            h.verts=new int[in.readUnsignedShort()];
            for(int k=0;k<h.verts.length;k++) h.verts[k]=in.readInt();
            for(int g=0;g<2;g++) {
                int q=in.readUnsignedShort();
                var quads=new int[q*4];
                var uv=new float[q*8];
                var normal=new byte[q*12];
                for(int k=0;k<q*4;k++) {
                    quads[k]=in.readInt();
                    uv[k*2]=in.readFloat();
                    uv[k*2+1]=in.readFloat();
                    for(int j=0;j<3;j++) normal[k*3+j]=in.readByte();
                }
                if(g==0) { h.quads=quads; h.uv=uv; h.normal=normal; }
                else { h.caps=quads; h.capUv=uv; h.capNormal=normal; }
            }
            h.local=new int[h.quads.length+h.caps.length];
            var where=new HashMap<Integer,Integer>();
            for(int k=0;k<h.verts.length;k++) where.put(h.verts[k],k);
            for(int k=0;k<h.local.length;k++) h.local[k]=where.get(k<h.quads.length?h.quads[k]:h.caps[k-h.quads.length]);
            int half=(h.verts.length-2)/2;
            for(int k=0;k<h.verts.length-2;k++) {
                int a=h.verts[k]*3,c=(k<half?h.from():h.to())*3;
                h.radius=Math.max(h.radius,(float)Math.sqrt(sq(vertex[a]-vertex[c])+sq(vertex[a+1]-vertex[c+1])+sq(vertex[a+2]-vertex[c+2])));
            }
        }
    }
    private static float sq(float x) { return x*x; }

    /** Bodies come from the jar, once. */
    public static Body of(String name) {
        return ALL.computeIfAbsent(name,n->{
            try(var in=Body.class.getResourceAsStream("/assets/sableseas/giants/"+n+".body")) {
                if(in==null) throw new IllegalStateException("Missing body "+n);
                return new Body(n,in);
            } catch(IOException e) { throw new UncheckedIOException(e); }
        });
    }
    public int bone(String bone) {
        var i=index.get(bone);
        if(i==null) throw new IllegalArgumentException(name+" has no bone "+bone);
        return i;
    }
    public boolean has(String bone) { return index.containsKey(bone); }
}
