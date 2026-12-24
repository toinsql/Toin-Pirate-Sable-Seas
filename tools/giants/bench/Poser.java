import com.toin.piratesableseas.giants.body.*;
import java.io.*;
import java.nio.*;
import java.nio.file.*;

/** Runs the animation of the game outside of it. java Poser WhaleAnim out.bin "act=1,t=40,speed=.2,yaw=30;act=0" */
public final class Poser {
    public static void main(String[] a) throws Exception {
        var anim=(Anim)Class.forName("com.toin.piratesableseas.giants.anim."+a[0]).getDeclaredConstructor().newInstance();
        var rig=new Rig(anim.body);
        var out=new ByteArrayOutputStream();
        var specs=a[2].split(";");
        for(var spec:specs) {
            var m=new Motion();
            m.age=200;
            float turn=0,swim=0;
            int warm=0;
            for(var pair:spec.split(",")) {
                if(pair.isBlank()) continue;
                var kv=pair.split("=");
                float v=Float.parseFloat(kv[1]);
                switch(kv[0].trim()) {
                    case "act" -> m.act=(int)v; case "t" -> m.t=v; case "speed" -> m.speed=v; case "yaw" -> m.yaw=v; case "pitch" -> m.pitch=v; case "roll" -> m.roll=v;
                    case "age" -> m.age=v; case "stroke" -> m.stroke=v; case "bend" -> m.bend=v; case "dive" -> m.dive=v; case "flags" -> m.flags=(int)v; case "sea" -> m.sea=v; case "dead" -> m.dead=v;
                    case "ax" -> m.aim.x=v; case "ay" -> m.aim.y=v; case "az" -> m.aim.z=v; case "mx" -> m.mark.x=v; case "my" -> m.mark.y=v; case "mz" -> m.mark.z=v;
                    case "warm" -> warm=(int)v; case "turn" -> turn=v; case "swim" -> swim=v;
                    default -> throw new IllegalArgumentException(kv[0]);
                }
            }
            m.last=m.act;
            // Swims for a while first, so that long bodies trail behind the head.
            float end=m.yaw;
            m.yaw=end-turn*warm;
            m.x=0; m.z=0;
            for(int i=0;i<=warm;i++) {
                anim.step(m);
                if(i==warm) break;
                m.yaw+=turn;
                double q=Math.toRadians(m.yaw);
                m.x-=Math.sin(q)*swim; m.z+=Math.cos(q)*swim;
                m.stroke+=.1f; m.age++;
            }
            rig.reset();
            anim.pose(rig,m);
            var f=rig.bake(null);
            var b=ByteBuffer.allocate(f.length*4).order(ByteOrder.LITTLE_ENDIAN);
            for(float v:f) b.putFloat(v);
            out.write(b.array());
        }
        Files.write(Path.of(a[1]),out.toByteArray());
        System.out.println(specs.length+" poses, "+anim.body.bones.length+" bones");
    }
}
