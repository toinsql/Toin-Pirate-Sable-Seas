package com.toin.piratesableseas.navigation;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RigUpgradeTest {
    @Test void largePngAndJpegProduceTwoLegalFaces(@TempDir Path dir) throws Exception {
        var image=new java.awt.image.BufferedImage(1080,720,java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();
        g.setColor(java.awt.Color.RED);
        g.fillRect(0,0,540,720);
        g.dispose();
        for(String format:java.util.List.of("png","jpeg")) {
            var path=dir.resolve("estampa da tripulação."+format);
            javax.imageio.ImageIO.write(image,format,path.toFile());
            var pixels=SailArt.readPhoto(path,0xffffff);
            assertEquals(64*64*3,pixels.length);
            assertTrue((pixels[0]&255)>245);
            assertEquals(0,pixels[pixels.length-3]);
            assertTrue(2*pixels.length+128<32767);
        }
        assertThrows(RuntimeException.class,()->SailArt.readPhoto(Files.createFile(dir.resolve("bad.png")),0));
    }
    @Test void legacyFacesKeepEveryPixel() {
        var old=new byte[3072];
        old[3071]=57;
        assertEquals(57,SailArt.editable(old)[SailArt.BYTES-1]);
        assertFalse(SailArt.valid(new byte[8000]));
    }
    @Test void extraCanvasSustainsDriveWithoutExceedingLimits() {
        double single=SailingMath.combinedAcceleration(100,30,30,4,6);
        assertEquals(SailingMath.acceleration(100,30,4,6),single);
        assertTrue(SailingMath.combinedAcceleration(100,60,30,4,6)>single);
        assertEquals(5.6,SailingMath.combinedAcceleration(100,60,30,0,6));
        assertEquals(0,SailingMath.combinedAcceleration(100,60,30,6,6));
    }
    @Test void quadrantLocksAndCatchesCentreOnRelease() {
        float wheel=0;
        for(int i=0;i<60;i++) wheel=SailingMath.wheel(wheel,1);
        assertEquals(45,wheel/4);
        for(int i=0;i<100;i++) wheel=SailingMath.wheel(wheel,-1);
        assertEquals(-45,wheel/4);
        assertEquals(0,SailingMath.wheel(9,0));
        assertEquals(-18,SailingMath.wheel(-18,0));
    }
    @Test void followingSeaHasWideSweetSpot() {
        assertEquals(SailingMath.targetSpeed(500,10,0,0),SailingMath.targetSpeed(500,Math.sqrt(75),5,0),1e-6);
    }
}
