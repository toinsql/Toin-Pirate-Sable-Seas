package com.toin.piratesableseas.navigation;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RigUpgradeTest {
    @Test void wheelDoesNotJumpBackAtTickBoundariesWhileWaitingForServer() {
        var preview=new SailingMath.WheelPreview();
        assertEquals(0f,preview.sample(10,0,0));
        assertEquals(6.75f,preview.sample(10.75,0,1));
        assertEquals(9f,preview.sample(11,0,1));
        assertEquals(18f,preview.sample(12,9,1));
        assertEquals(18f,preview.sample(13,18,0));
        assertEquals(9f,preview.sample(14,18,-1));
        assertEquals(540f,preview.sample(20,540,1));
    }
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
            assertEquals(128*128*3,pixels.length);
            assertTrue((pixels[0]&255)>245);
            assertEquals(0,pixels[pixels.length-3]);
            var upload=new SailArt.Upload(true,true);
            byte[] other=pixels.clone();
            other[other.length-1]=42;
            assertFalse(upload.append(1,SailArt.slice(pixels,1),SailArt.slice(other,1)));
            for(int i=0;i<SailArt.PARTS;i++) {
                byte[] a=SailArt.slice(pixels,i),b=SailArt.slice(other,i);
                assertTrue(a.length+b.length+128<32767);
                assertTrue(upload.append(i,a,b));
            }
            assertArrayEquals(pixels,upload.front);
            assertArrayEquals(other,upload.back);
        }
        assertThrows(RuntimeException.class,()->SailArt.readPhoto(Files.createFile(dir.resolve("bad.png")),0));
    }
    @Test void changingGustAdvancesOnlyOneFrameEvenInAnOldWorld() {
        var clock=new WindPhase();
        double time=900000;
        double a=clock.advance(time,.8);
        assertEquals(a+.02,clock.advance(time+.05,.4),1e-8);
        assertEquals(a+.02,clock.advance(time+.05,1.4),1e-8);
        assertEquals(a+.02,clock.advance(time-20,.7),1e-8);
        assertEquals(a+.06,clock.advance(time-19.95,.8),1e-8);
    }
    @Test void handsFollowTheRimAndChangeGripsOneAtATime() {
        var grip=new WheelGrip();
        int changes=0;
        for(int frame=0;frame<=480;frame++) {
            float angle=frame<=120?frame*4.5f:frame<=360?1080-frame*4.5f:frame*4.5f-2160;
            grip.solve(frame/3.,angle);
            assertTrue(grip.left.lift==0 || grip.right.lift==0);
            for(var arm:java.util.List.of(grip.left,grip.right)) {
                var end=new org.joml.Vector3f(0,-arm.length,0).rotateX(arm.pitch).rotateY(arm.yaw).add(arm.shoulder);
                assertEquals(0,end.distance(arm.palm),1e-5);
                assertTrue(arm.side*arm.palm.x>0,"Arm crossed the wheel");
                assertEquals(WheelGrip.RADIUS,Math.hypot(arm.palm.x,arm.palm.y),1e-5);
                if(arm.lift==0) assertEquals(angle+arm.contact,Math.toDegrees(arm.angle),1e-4);
                else changes++;
            }
        }
        assertTrue(changes>30);
    }
    @Test void skippedFramesAndServerCorrectionsKeepHandsOnTheirOwnSide() {
        var grip=new WheelGrip();
        for(int tick=0;tick<=160;tick+=5) {
            grip.solve(tick,(tick%80)*13.5f-540);
            assertTrue(grip.left.lift==0 || grip.right.lift==0);
            assertTrue(grip.left.palm.x<0 && grip.right.palm.x>0);
        }
    }
    @Test void bucketStopsAtEdgesAndDiagonals() {
        var data=new byte[SailArt.BYTES];
        SailArt.bucket(data,0,0,0xabcdef);
        assertEquals(0xabcdef,SailArt.rgb(data,128*128-1));
        SailArt.put(data,1,0,1);
        SailArt.put(data,0,1,1);
        SailArt.bucket(data,0,0,0x123456);
        assertEquals(0x123456,SailArt.rgb(data,0));
        assertEquals(1,SailArt.rgb(data,1));
        assertEquals(0xabcdef,SailArt.rgb(data,129));
        var old=new byte[64*64*3];
        old[3]=42;
        var up=SailArt.editable(old);
        assertEquals(42,up[3*(128+3)]);
        assertEquals(0,up[3*4]);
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
        assertEquals(.75f,SailingMath.wheel(0,1));
        assertEquals(0f,SailingMath.wheel(.75f,-1));
        for(int i=0;i<60;i++) wheel=SailingMath.wheel(wheel,1);
        assertEquals(45,wheel);
        assertEquals(540,wheel*SailingMath.RATIO);
        for(int i=0;i<120;i++) wheel=SailingMath.wheel(wheel,-1);
        assertEquals(-45,wheel);
        assertEquals(0,SailingMath.wheel(1.125f,0));
        assertEquals(-18,SailingMath.wheel(-18,0));
    }
    @Test void followingSeaHasWideSweetSpot() {
        assertEquals(SailingMath.targetSpeed(500,10,0,0),SailingMath.targetSpeed(500,Math.sqrt(75),5,0),1e-6);
    }
}
