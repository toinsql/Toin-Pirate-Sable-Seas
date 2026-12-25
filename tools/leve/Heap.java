import java.io.*;
import java.util.*;

/** Diz quem segura os vetores de bytes de uma foto da memória (hprof).   java -Xmx4g tools/leve/Heap.java foto.hprof */
public final class Heap {
    static final Map<Long,String> text=new HashMap<>(),names=new HashMap<>();
    record Shape(long parent,String[] field,byte[] type) {}
    static final Map<Long,Shape> shapes=new HashMap<>();
    static final int[] SIZE={0,0,8,0,1,2,4,8,1,2,4,8};
    // Primitive arrays by address: open addressing.
    static long[] key=new long[1<<24]; static int[] size=new int[1<<24]; static byte[] kind=new byte[1<<24];
    static int slot(long id) { int i=(int)((id*0x9E3779B97F4A7C15L)>>>40); while(key[i]!=0 && key[i]!=id) i=i+1&key.length-1; return i; }
    static final Map<String,long[]> owners=new HashMap<>(),whole=new HashMap<>();
    static void own(String who,int slot) { var t=owners.computeIfAbsent(who,k->new long[2]); t[0]+=size[slot]; t[1]++; }
    public static void main(String[] a) throws Exception {
        for(int pass=0;pass<2;pass++) try(var in=new DataInputStream(new BufferedInputStream(new FileInputStream(a[0]),1<<20))) {
            while(in.readByte()!=0) {}
            in.readInt(); in.readLong();
            while(true) {
                int tag; try { tag=in.readUnsignedByte(); } catch(EOFException end) { break; }
                in.readInt(); long left=in.readInt()&0xffffffffL;
                if(tag==1 && pass==0) { long id=in.readLong(); text.put(id,new String(in.readNBytes((int)left-8),"UTF-8")); }
                else if(tag==2 && pass==0) { in.readInt(); long id=in.readLong(); in.readInt(); names.put(id,text.getOrDefault(in.readLong(),"?").replace('/','.')); }
                else if(tag==12 || tag==28) dump(in,left,pass);
                else in.skipNBytes(left);
            }
        }
        System.out.println("CLASSES (maiores)");
        whole.entrySet().stream().sorted((p,q)->Long.compare(q.getValue()[0],p.getValue()[0])).limit(45).forEach(e->System.out.printf("%9d KB %9d %s%n",e.getValue()[0]>>10,e.getValue()[1],e.getKey()));
        System.out.println("DONOS dos vetores primitivos");
        owners.entrySet().stream().sorted((p,q)->Long.compare(q.getValue()[0],p.getValue()[0])).limit(70).forEach(e->System.out.printf("%9d KB %9d %s%n",e.getValue()[0]>>10,e.getValue()[1],e.getKey()));
        System.out.println("DO MOD");
        whole.entrySet().stream().filter(e->e.getKey().contains("piratesableseas")).sorted((p,q)->Long.compare(q.getValue()[0],p.getValue()[0])).limit(40).forEach(e->System.out.printf("%9d KB %9d %s%n",e.getValue()[0]>>10,e.getValue()[1],e.getKey()));
        owners.entrySet().stream().filter(e->e.getKey().contains("piratesableseas")).sorted((p,q)->Long.compare(q.getValue()[0],p.getValue()[0])).limit(40).forEach(e->System.out.printf("%9d KB %9d vetor de %s%n",e.getValue()[0]>>10,e.getValue()[1],e.getKey()));
    }
    static void all(String name,long bytes) { var t=whole.computeIfAbsent(name,k->new long[2]); t[0]+=bytes; t[1]++; }
    static void dump(DataInputStream in,long left,int pass) throws Exception {
        while(left>0) {
            int sub=in.readUnsignedByte(); left--;
            switch(sub) {
                case 0xff,0x05,0x07 -> { in.skipNBytes(8); left-=8; }
                case 0x01 -> { in.skipNBytes(16); left-=16; }
                case 0x02,0x03,0x08 -> { in.skipNBytes(16); left-=16; }
                case 0x04,0x06 -> { in.skipNBytes(12); left-=12; }
                case 0x20 -> {
                    long id=in.readLong(); in.readInt(); long parent=in.readLong(); in.skipNBytes(8*5); in.readInt(); left-=8+4+8+40+4;
                    int n=in.readUnsignedShort(); left-=2;
                    for(int i=0;i<n;i++) { in.readUnsignedShort(); int t=in.readUnsignedByte(); in.skipNBytes(SIZE[t]); left-=3+SIZE[t]; }
                    n=in.readUnsignedShort(); left-=2;
                    for(int i=0;i<n;i++) {
                        long name=in.readLong(); int t=in.readUnsignedByte(); left-=9+SIZE[t];
                        if(t==2) { long ref=in.readLong(); int s=slot(ref); if(pass==1 && ref!=0 && key[s]!=0) own(names.get(id)+"."+text.get(name)+" (static)",s); } else in.skipNBytes(SIZE[t]);
                    }
                    n=in.readUnsignedShort(); left-=2;
                    var f=new String[n]; var ty=new byte[n];
                    for(int i=0;i<n;i++) { f[i]=text.getOrDefault(in.readLong(),"?"); ty[i]=in.readByte(); left-=9; }
                    shapes.put(id,new Shape(parent,f,ty));
                }
                case 0x21 -> {
                    in.readLong(); in.readInt(); long c=in.readLong(); int n=in.readInt(); left-=24;
                    if(pass==0) in.skipNBytes(n);
                    else {
                        all(names.getOrDefault(c,"?"),n+16);
                        byte[] raw=in.readNBytes(n); int at=0;
                        for(var s=shapes.get(c);s!=null && at<n;s=shapes.get(s.parent)) for(int i=0;i<s.type.length;i++) {
                            if(s.type[i]==2) { long ref=0; for(int k=0;k<8;k++) ref=ref<<8|raw[at+k]&255; if(ref!=0) { int q=slot(ref); if(key[q]!=0) own(names.get(c)+"."+s.field[i],q); } }
                            at+=SIZE[s.type[i]];
                        }
                    }
                    left-=n;
                }
                case 0x22 -> {
                    in.readLong(); in.readInt(); int n=in.readInt(); long c=in.readLong(); left-=24;
                    if(pass==0) in.skipNBytes(8L*n);
                    else { all(names.getOrDefault(c,"?"),8L*n+16); for(int i=0;i<n;i++) { long ref=in.readLong(); if(ref!=0) { int q=slot(ref); if(key[q]!=0) own(names.get(c),q); } } }
                    left-=8L*n;
                }
                case 0x23 -> {
                    long id=in.readLong(); in.readInt(); int n=in.readInt(),t=in.readUnsignedByte(); left-=17; long bytes=(long)n*SIZE[t];
                    if(pass==0) { int s=slot(id); key[s]=id; size[s]=(int)Math.min(Integer.MAX_VALUE,bytes+16); kind[s]=(byte)t; }
                    else all("vetor tipo "+t,bytes+16);
                    in.skipNBytes(bytes); left-=bytes;
                }
                default -> throw new IOException("bloco "+sub);
            }
        }
    }
}
