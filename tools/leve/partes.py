"""Espiões maiores e mudanças que se quer comparar sem decidir ainda: python3 partes.py <parte> <raiz>. Usado por tools/leve/volta.sh."""
import json
import sys

parte, raiz = sys.argv[1:]
J = f"{raiz}/src/main/java/com/toin/piratesableseas"


if parte == "nan":  # quem empurrou o navio logo antes de o motor devolver uma posição que não é número
    open(f"{J}/hull/Espia.java", "w").write('''package com.toin.piratesableseas.hull;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import java.util.stream.Collectors;
import org.joml.*;

public final class Espia {
    private static final Map<Object, ArrayDeque<String>> LAST = Collections.synchronizedMap(new WeakHashMap<>());
    private static boolean bad(Vector3dc v) { return !v.isFinite(); }
    private static String s(Vector3dc v) { return String.format(Locale.ROOT, "%.3g %.3g %.3g", v.x(), v.y(), v.z()); }
    private static String who() {
        return StackWalker.getInstance().walk(f -> f.filter(x -> !x.getClassName().endsWith(".Espia") && !x.getMethodName().contains("$espia") && !x.getClassName().contains("RigidBodyHandle")
                && !x.getClassName().contains("RapierPhysicsPipeline")).limit(3).map(x -> x.getClassName().replaceAll(".*[.]", "") + "." + x.getMethodName() + ":" + x.getLineNumber()).collect(Collectors.joining(" < ")));
    }
    private static void add(Object body, String line) {
        var q = LAST.computeIfAbsent(body, k -> new ArrayDeque<>());
        synchronized (q) { q.add(line); while (q.size() > 45) q.poll(); }
    }
    public static void push(Object body, String what, Vector3dc a, Vector3dc b) {
        String line = what + " " + s(a) + " | " + s(b) + " de " + who();
        if (bad(a) || bad(b)) System.out.println("NAVIOS nan ENTROU " + line);
        add(body, line);
    }
    public static void note(ServerSubLevel ship) {
        var p = ship.logicalPose(); var m = ship.getMassTracker(); var h = RigidBodyHandle.of(ship);
        String line = "-- " + ship.getLevel().getGameTime() + " pos " + s(p.position()) + " escala " + s(p.scale()) + " vel " + s(h.getLinearVelocity(new Vector3d())) + " giro " + s(h.getAngularVelocity(new Vector3d()))
                + (m == null || m.getCenterOfMass() == null ? " sem massa" : String.format(Locale.ROOT, " massa %.3g", m.getMass()) + " centro " + s(m.getCenterOfMass()) + String.format(Locale.ROOT, " inercia %.3g %.3g %.3g det %.3g", m.getInertiaTensor().m00(), m.getInertiaTensor().m11(), m.getInertiaTensor().m22(), m.getInertiaTensor().determinant()));
        add(ship, line);
    }
    public static void dump(ServerSubLevel ship) {
        System.out.println("NAVIOS nan PERDEU " + ship.getUniqueId() + " tique " + ship.getLevel().getGameTime() + " caixa " + ship.boundingBox());
        var q = LAST.get(ship);
        if (q != null) synchronized (q) { for (var line : q) System.out.println("NAVIOS nan   " + line); q.clear(); }
    }
}
''')
    open(f"{J}/mixin/EspiaPipelineMixin.java", "w").write('''package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.hull.Espia;
import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import org.joml.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline", remap = false)
public abstract class EspiaPipelineMixin {
    @Inject(method = "applyImpulse", at = @At("HEAD"))
    private void sableseas$espiaA(PhysicsPipelineBody b, Vector3dc p, Vector3dc f, CallbackInfo c) { Espia.push(b, "impulso em", p, f); }
    @Inject(method = "applyLinearAndAngularImpulse", at = @At("HEAD"))
    private void sableseas$espiaB(PhysicsPipelineBody b, Vector3dc p, Vector3dc f, boolean w, CallbackInfo c) { Espia.push(b, "impulso", p, f); }
    @Inject(method = "addLinearAndAngularVelocity", at = @At("HEAD"))
    private void sableseas$espiaC(PhysicsPipelineBody b, Vector3dc p, Vector3dc f, CallbackInfo c) { Espia.push(b, "velocidade", p, f); }
    @Inject(method = "teleport", at = @At("HEAD"))
    private void sableseas$espiaD(PhysicsPipelineBody b, Vector3dc p, Quaterniondc q, CallbackInfo c) { Espia.push(b, "teleporte", p, new Vector3d(q.x(), q.y(), q.z())); }
}
''')
    open(f"{J}/mixin/EspiaSystemMixin.java", "w").write('''package com.toin.piratesableseas.mixin;

import com.toin.piratesableseas.hull.Espia;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value = SubLevelPhysicsSystem.class, remap = false)
public abstract class EspiaSystemMixin {
    @Inject(method = "updatePose", at = @At("HEAD"))
    private void sableseas$espiaNote(ServerSubLevel ship, CallbackInfo c) { Espia.note(ship); }
    @Inject(method = "recoverSubLevel", at = @At("HEAD"))
    private void sableseas$espiaDump(ServerSubLevel ship, CallbackInfoReturnable<Boolean> c) { Espia.dump(ship); }
}
''')
    p = f"{raiz}/src/main/resources/sableseas.mixins.json"
    j = json.load(open(p))
    j["mixins"] += ["EspiaPipelineMixin", "EspiaSystemMixin"]
    json.dump(j, open(p, "w"), indent=2)

elif parte == "compara":  # a água que cada pedaço de casco sente, pela conta da 0.13.0 e pela de agora, no mesmo ponto e no mesmo tique
    velho = open(f"{raiz}/../SeaFieldAntes.txt").read()
    velho = velho.replace("SeaField", "SeaFieldAntes").replace("age==0 || age>0 && age<3 && ", "age==0 || false && ")
    open(f"{J}/hull/SeaFieldAntes.java", "w").write(velho)
    p = f"{J}/hull/SeaField.java"
    novo = open(p).read()
    assert "int keep=alone?3:field.wild?1:2;" in novo
    open(p, "w").write(novo.replace("int keep=alone?3:field.wild?1:2;", "int keep=1;"))
    open(f"{J}/hull/Compara.java", "w").write('''package com.toin.piratesableseas.hull;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

final class Compara {
    private static final String[] WHAT = {"altura", "subida", "vx", "vz", "ladeira x", "ladeira z", "arrebentacao"};
    private static final double[] sum = new double[7], most = new double[7];
    private static final String[] where = new String[7];
    private static long n, wetOnly, dryOnly, still, told;
    static void see(ServerLevel l, ServerSubLevel ship, Vector3d r, double half, SeaField now, boolean clear) {
        var was = SeaFieldAntes.of(l, ship);
        boolean a = was.at(r.x, r.y, r.z) && was.y - r.y > -half, b = !clear && now.at(r.x, r.y, r.z) && now.y - r.y > -half;
        n++;
        if (a != b) { if (a) wetOnly++; else dryOnly++; if ((wetOnly + dryOnly) % 500 == 1) System.out.println("NAVIOS compara so um molha, antes " + a + " agora " + b + " folga " + clear + " antes " + was.y + " agora " + now.y + " em " + r); }
        if (a && b) {
            double[] d = {now.y - was.y, now.vy - was.vy, now.vx - was.vx, now.vz - was.vz, now.slopeX - was.slopeX, now.slopeZ - was.slopeZ, now.surf == was.surf ? 0 : 1};
            if (now.still != was.still) still++;
            for (int i = 0; i < 7; i++) { double v = Math.abs(d[i]); sum[i] += v; if (v > most[i]) { most[i] = v; where[i] = String.format(Locale.ROOT, "%.0f %.0f", r.x, r.z); } }
        }
        if (l.getGameTime() - told > 1200) {
            told = l.getGameTime();
            var s = new StringBuilder("NAVIOS compara pontos " + n + " so antes molhado " + wetOnly + " so agora " + dryOnly + " parada diferente " + still);
            for (int i = 0; i < 7; i++) s.append(String.format(Locale.ROOT, ", %s media %.6f pior %.4f em %s", WHAT[i], sum[i] / Math.max(1, n), most[i], where[i]));
            System.out.println(s);
        }
    }
}
''')
    p = f"{J}/hull/NavalPhysics.java"
    fis = open(p).read()
    a = "            if(sea.clear(r.x,r.y-(ux*c.dx+uy*c.dy+uz*c.dz)*.5,r.z))continue;\n"
    assert fis.count(a) == 1
    open(p, "w").write(fis.replace(a, "            Compara.see(l,ship,r,(ux*c.dx+uy*c.dy+uz*c.dz)*.5,sea,sea.clear(r.x,r.y-(ux*c.dx+uy*c.dy+uz*c.dz)*.5,r.z));\n" + a))
else:
    raise SystemExit("parte desconhecida: " + parte)
