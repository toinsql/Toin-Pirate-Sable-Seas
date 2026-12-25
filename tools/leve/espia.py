"""Conta, a cada tique depois que uma âncora é solta, o que a corrente e a flutuação fizeram com o navio. Só para tools/leve/volta.sh."""
import sys
raiz = sys.argv[1]


def troca(nome, pares):
    p = f"{raiz}/{nome}"
    s = open(p, encoding="utf-8").read()
    for antes, depois in pares:
        assert s.count(antes) == 1, (nome, s.count(antes), antes)
        s = s.replace(antes, depois)
    open(p, "w", encoding="utf-8").write(s)


SPY = "com.toin.piratesableseas.anchor.AnchorBlockEntity"
troca("anchor/AnchorBlockEntity.java", [
    ("            if (!anchor.groundHeadForShip(server, headPos, body)) {\n                double wanted", """            if (Sable.HELPER.getContaining(server, pos) instanceof ServerSubLevel vessel && body instanceof ServerSubLevel weight) {
                SPY.put(vessel.getUniqueId(), server.getGameTime() + 60);
                System.out.println(String.format(java.util.Locale.ROOT, "NAVIOS corrente %d %s navio %.2f cabeca %.2f %.2f %.2f v %.2f saida %.2f %.2f %.2f v %.2f longe %.2f afasta %.2f cabo %.2f guiado %.2f estica %.2f pontos %d %s massa %.1f de %.1f",
                        server.getGameTime(), vessel.getUniqueId().toString().substring(0, 4), vessel.logicalPose().position().y(), eye.x, eye.y, eye.z, headVelocity == null ? 99 : headVelocity.y, start.x, start.y, start.z,
                        mountVelocity == null ? 99 : mountVelocity.y, distance, outwardSpeed, anchor.ropeLength, anchor.guidedLength, strand.getExtension(), strand.getPoints().size(),
                        level.getBlockState(headPos).getBlock(), weight.getMassTracker().getMass(), vessel.getMassTracker().getMass()));
            }
            if (!anchor.groundHeadForShip(server, headPos, body)) {
                double wanted"""),
    ("    private Vector3d tether(", "    public static final java.util.Map<java.util.UUID, Long> SPY = new java.util.concurrent.ConcurrentHashMap<>();\n    private Vector3d tether("),
])
SAY = "if(espia(l,ship))System.out.println("
FAR = "SeaField.far(l,ship)" if "static boolean far(" in open(f"{raiz}/hull/SeaField.java", encoding="utf-8").read() else "false"
troca("hull/NavalPhysics.java", [
    ("    public static boolean tick(ServerLevel l,ServerSubLevel ship){\n", f"    private static boolean espia(ServerLevel l,ServerSubLevel ship){{return {SPY}.SPY.getOrDefault(ship.getUniqueId(),-1L)>=l.getGameTime();}}\n    public static boolean tick(ServerLevel l,ServerSubLevel ship){{\n"),
    ("        if(map==null)return hold(l,ship);\n", f"        if(map==null){{{SAY}\"NAVIOS boia \"+l.getGameTime()+\" sem mapa\");return hold(l,ship);}}\n"),
    ("getInteriorTransform(ship,t))return false;\n        var shape", f"getInteriorTransform(ship,t)){{{SAY}\"NAVIOS boia \"+l.getGameTime()+\" sem corpo \"+h);return false;}}\n        var shape"),
    ("        if(total<=0 && load[0]==0){\n", f"""        {SAY}String.format(java.util.Locale.ROOT,"NAVIOS boia %d y %.2f v %.2f massa %.1f carga %.1f agua %.1f segura %.2f forca %.1f peso %.1f mar %.2f parado %.2f longe %s mapa %s %d caixa %.1f a %.1f",
                l.getGameTime(),com.y,v.y,mass,load[0],total,held,water.f.y,gravity*mass,sea.y,sea.still,{FAR},Integer.toHexString(System.identityHashCode(map)),shape.bricks.size(),ship.boundingBox().minY(),ship.boundingBox().maxY()));
        if(total<=0 && load[0]==0){{
"""),
])
troca("compat/aeronautics/SableSubLevelHandler.java", [
    ("                        if (gameTime % 200 == 0) LOGGER.warn(\"[SableSeas] Naval physics failed for {}\", ship.getUniqueId(), t);\n",
     "                        if (gameTime % 200 == 0) LOGGER.warn(\"[SableSeas] Naval physics failed for {}\", ship.getUniqueId(), t);\n"
     "                        System.out.println(\"NAVIOS erro \" + gameTime + \" \" + t + \" \" + java.util.Arrays.stream(t.getStackTrace()).limit(4).toList());\n"),
    ("                    if (isRemoved(ship) || isDetachedAnchorHead(level,ship)) continue;\n",
     f"                    if ({SPY}.SPY.getOrDefault(ship.getUniqueId(),-1L) >= gameTime && (isRemoved(ship) || isDetachedAnchorHead(level,ship))) System.out.println(\"NAVIOS pulado \" + gameTime + \" \" + isRemoved(ship));\n"
     "                    if (isRemoved(ship) || isDetachedAnchorHead(level,ship)) continue;\n"),
])
