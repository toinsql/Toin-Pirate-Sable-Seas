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
else:
    raise SystemExit("parte desconhecida: " + parte)
