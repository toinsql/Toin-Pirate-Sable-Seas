"""Mudanças que se quer comparar sem decidir ainda: python3 partes.py <parte> <raiz do projeto>. Usado por tools/leve/volta.sh."""
import json
import sys

parte, raiz = sys.argv[1:]
J = f"{raiz}/src/main/java/com/toin/piratesableseas"


def troca(p, pares):
    s = open(p, encoding="utf-8").read()
    for antes, depois in pares:
        assert s.count(antes) == 1, (p, s.count(antes), antes)
        s = s.replace(antes, depois)
    open(p, "w", encoding="utf-8").write(s)


if parte == "guia":  # nada sólido na peça por onde a corrente sai
    troca(f"{J}/compat/aeronautics/HullColliders.java", [
        ("state.getBlock() instanceof AnchorBlock ?",
         "state.getBlock() instanceof AnchorBlock || state.getBlock() instanceof com.toin.piratesableseas.anchor.CableGuideBlock ?")])
elif parte == "solta":  # a ponta de cima também fica presa no mundo enquanto a cabeça cai
    troca(f"{J}/mixin/SteelRopeFreeFallMixin.java", [
        ("            strand.setAttachment(RopeHandle.AttachmentPoint.END, world, null);\n",
         "            strand.setAttachment(RopeHandle.AttachmentPoint.END, world, null);\n"
         "            if (Sable.HELPER.getContaining(level, start.blockAttachment()) instanceof ServerSubLevel vessel) {\n"
         "                Vec3 out = mount.getAttachmentPoint(start.blockAttachment(), mount.getBlockState());\n"
         "                strand.setAttachment(RopeHandle.AttachmentPoint.START, vessel.logicalPose().transformPosition(new Vector3d(out.x, out.y, out.z)), null);\n"
         "            }\n"),
        ("            strand.setAttachment(RopeHandle.AttachmentPoint.END, new Vector3d(local.x, local.y, local.z), headBody);\n",
         "            strand.setAttachment(RopeHandle.AttachmentPoint.END, new Vector3d(local.x, local.y, local.z), headBody);\n"
         "            if (Sable.HELPER.getContaining(level, start.blockAttachment()) instanceof ServerSubLevel vessel) {\n"
         "                Vec3 out = mount.getAttachmentPoint(start.blockAttachment(), mount.getBlockState());\n"
         "                strand.setAttachment(RopeHandle.AttachmentPoint.START, new Vector3d(out.x, out.y, out.z), vessel);\n"
         "            }\n")])
elif parte == "encolhe":  # um cabo comprido encolhe antes de sair do motor
    open(f"{J}/mixin/RopeRemovalMixin.java", "w").write('''package com.toin.piratesableseas.mixin;

import dev.ryanhcode.sable.api.physics.object.rope.RopeHandle;
import dev.ryanhcode.sable.api.physics.object.rope.RopePhysicsObject;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RopePhysicsObject.class, remap = false)
public abstract class RopeRemovalMixin {
    @Shadow @Final protected ObjectList<Vector3d> points;
    @Shadow protected RopeHandle handle;
    @Shadow protected boolean active;

    @Inject(method = "remove", at = @At("HEAD"))
    private void sableseas$shrink(CallbackInfo callback) {
        if (active && handle != null) for (int n = points.size(); n > 2; n--) handle.removeFirstPoint();
    }
}
''')
    p = f"{raiz}/src/main/resources/sableseas.mixins.json"
    j = json.load(open(p))
    j["mixins"].append("RopeRemovalMixin")
    json.dump(j, open(p, "w"), indent=2)
elif parte == "cabeca":  # a ponta de baixo presa na cabeça, que só puxa com o peso dela
    troca(f"{J}/mixin/SteelRopeFreeFallMixin.java", [
        ("            strand.setAttachment(RopeHandle.AttachmentPoint.END, world, null);\n",
         "            strand.setAttachment(RopeHandle.AttachmentPoint.END, new Vector3d(local.x, local.y + .75, local.z), headBody);\n")])
elif parte == "nan":  # quem empurrou o navio logo antes de o motor devolver uma posição que não é número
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
else:
    raise SystemExit("parte desconhecida: " + parte)
