package com.toin.piratesableseas.navigation;

import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Each upload sends one quarter of both RGB faces per packet. */
final class SailArt {
    static final int SIZE=128, BYTES=SIZE*SIZE*3, PARTS=4, CHUNK=BYTES/PARTS;

    static int rgb(byte[] data,int pixel) {
        int i=pixel*3;
        return (data[i]&255)<<16|(data[i+1]&255)<<8|(data[i+2]&255);
    }
    static void bucket(byte[] data,int x,int y,int color) {
        int first=y*SIZE+x, old=rgb(data,first);
        color&=0xffffff;
        if(old==color) return;
        int[] queue=new int[SIZE*SIZE];
        queue[0]=first;
        put(data,x,y,color);
        int end=1;
        for(int head=0;head<end;head++) {
            int at=queue[head];
            for(int d=0;d<4;d++) {
                int nx=at%SIZE+(d==0?-1:d==1?1:0),ny=at/SIZE+(d==2?-1:d==3?1:0);
                if(nx<0 || nx>=SIZE || ny<0 || ny>=SIZE || rgb(data,ny*SIZE+nx)!=old) continue;
                put(data,nx,ny,color);
                queue[end++]=ny*SIZE+nx;
            }
        }
    }
    static byte[] slice(byte[] face,int index) {
        return face.length==0?face:java.util.Arrays.copyOfRange(face,index*CHUNK,(index+1)*CHUNK);
    }
    static final class Upload {
        final byte[] front,back;
        int next;
        Upload(boolean hasFront,boolean hasBack) {
            front=new byte[hasFront?BYTES:0];
            back=new byte[hasBack?BYTES:0];
        }
        boolean append(int part,byte[] a,byte[] b) {
            if(part!=next || part>=PARTS || a.length!=front.length/PARTS || b.length!=back.length/PARTS) return false;
            if(a.length!=0) System.arraycopy(a,0,front,next*CHUNK,CHUNK);
            if(b.length!=0) System.arraycopy(b,0,back,next*CHUNK,CHUNK);
            next++;
            return true;
        }
    }
    static void put(byte[] pixels,int x,int y,int color) {
        int i=(y*SIZE+x)*3;
        pixels[i]=(byte)(color>>16);
        pixels[i+1]=(byte)(color>>8);
        pixels[i+2]=(byte)color;
    }
    static byte[] readPhoto(Path path,int paper) {
        try {
            if(!Files.isRegularFile(path) || Files.size(path)>16777216) throw new IllegalArgumentException();
            try(var in=ImageIO.createImageInputStream(path.toFile())) {
                var reader=ImageIO.getImageReaders(in).next();
                try {
                    reader.setInput(in);
                    int w=reader.getWidth(0),h=reader.getHeight(0);
                    if(!List.of("png","jpeg").contains(reader.getFormatName().toLowerCase(java.util.Locale.ROOT))
                            || w>8192 || h>8192) throw new IllegalArgumentException();
                    var params=reader.getDefaultReadParam();
                    params.setSourceSubsampling(Math.max(1,w/256),Math.max(1,h/256),0,0);
                    var image=reader.read(0,params);
                    byte[] data=new byte[SailArt.BYTES];
                    for(int j=0;j<SIZE;j++) for(int i=0;i<SIZE;i++) {
                        int rgb=image.getRGB(i*image.getWidth()/SIZE,j*image.getHeight()/SIZE);
                        put(data,i,j,(rgb>>>24)<128?paper:rgb);
                    }
                    return data;
                } finally {reader.dispose();}
            }
        } catch(java.io.IOException ex) {throw new java.io.UncheckedIOException(ex);}
    }
    static boolean valid(byte[] data) {
        return data.length==0 || data.length==32*32*3 || data.length==64*64*3 || data.length==BYTES;
    }
    static byte[] editable(byte[] data) {
        if(!valid(data)) return new byte[0];
        if(data.length==0 || data.length==BYTES) return data.clone();
        int size=data.length==32*32*3?32:64, factor=SIZE/size;
        byte[] out=new byte[BYTES];
        for(int y=0;y<SIZE;y++) for(int x=0;x<SIZE;x++)
            System.arraycopy(data,3*(y/factor*size+x/factor),out,3*(y*SIZE+x),3);
        return out;
    }
}
