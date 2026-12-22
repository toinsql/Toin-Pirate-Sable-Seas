package com.toin.piratesableseas.navigation;

import java.nio.file.*;
import java.util.List;
import javax.imageio.ImageIO;

/** Two raw RGB faces must fit in one serverbound custom payload. */
final class SailArt {
    static final int SIZE=64, BYTES=SIZE*SIZE*3;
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
        return data.length==0 || data.length==32*32*3 || data.length==BYTES;
    }
    static byte[] editable(byte[] data) {
        if (data.length!=32*32*3) return data.clone();
        byte[] out=new byte[BYTES];
        for(int y=0;y<SIZE;y++) for(int x=0;x<SIZE;x++)
            System.arraycopy(data,3*(y/2*32+x/2),out,3*(y*SIZE+x),3);
        return out;
    }
}
