import com.toin.piratesableseas.giants.body.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;

/** One pose per tick, as the game would play them. java Film WhaleAnim out.bin "0:30,1:60,0:10" speed flags sea */
public final class Film {
    public static void main(String[] a) throws Exception {
        var anim=(Anim)Class.forName("com.toin.piratesableseas.giants.anim."+a[0]).getDeclaredConstructor().newInstance();
        var rig=new Rig(anim.body);
        var out=new ByteArrayOutputStream();
        var m=new Motion();
        m.age=200;
        m.speed=Float.parseFloat(a[3]);
        m.flags=Integer.parseInt(a[4]);
        m.sea=Float.parseFloat(a[5]);
        m.aim.set(0,m.sea+2,26); m.mark.set(0,m.sea+2,26);
        if(a.length>6) { var p=a[6].split(","); m.aim.set(Float.parseFloat(p[0]),Float.parseFloat(p[1]),Float.parseFloat(p[2])); m.mark.set(m.aim); }
        m.yaw=0;
        for(int i=0;i<90;i++) { step(anim,m); m.t++; }
        for(var part:a[2].split(",")) {
            var kv=part.split(":");
            int act=Integer.parseInt(kv[0]);
            if(act!=m.act) { m.last=m.act; m.lastT=m.t; m.act=act; m.t=0; }
            for(int i=0;i<Integer.parseInt(kv[1]);i++) {
                step(anim,m);
                rig.reset();
                anim.pose(rig,m);
                var f=rig.bake(null);
                var b=ByteBuffer.allocate(f.length*4).order(ByteOrder.LITTLE_ENDIAN);
                for(float v:f) b.putFloat(v);
                out.write(b.array());
                m.t++;
            }
        }
        Files.write(Path.of(a[1]),out.toByteArray());
    }
    private static void step(Anim anim,Motion m) {
        anim.step(m);
        double q=Math.toRadians(m.yaw);
        m.x-=Math.sin(q)*m.speed; m.z+=Math.cos(q)*m.speed;
        m.stroke+=.035f+m.speed*.3f; m.age++;
    }
}
