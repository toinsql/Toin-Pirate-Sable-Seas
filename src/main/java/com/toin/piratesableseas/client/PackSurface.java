package com.toin.piratesableseas.client;

/** Preserve native ripple shading, skipping vertex displacement only on our already displaced water. */
public final class PackSurface {
    private PackSurface() {}
    // E-LITE 5.1.5 reads an uninitialized specular term on surfaces without gloss.
    // Its value can vary between drivers and even between two identical renders.
    static String light(String source) {
        if (!source.contains("vec3 computeRealLight(") || !source.contains("1.0 + spec_energy")
                || !source.contains("if(luma(material) > 0.0) spec_energy =")) return source;
        return source.replace("vec3 spec_energy;", "vec3 spec_energy = vec3(0.0);");
    }

    public static String patch(String path,String source) {
        if (path.endsWith(".fsh")) return light(source);
        if(!path.equals("/world0/gbuffers_water.vsh") || source.contains("sableseasSurfacePass")) return source;
        String call,anchor;
        if(source.contains("#define PROGRAM_GBUFFERS_WATER") && source.contains("case MATERIAL_WATER:")) {
            call="world_pos.y += get_water_displacement(world_pos, skylight);";
            anchor="float get_water_displacement(";
            // Photon projects world position onto a flat per-quad tangent frame. On a moving
            // crest even a tiny rotation changes the phase, and a tilted face becomes a waterfall.
            // Keep the ripple field in world XZ and leave the displaced mesh camera-relative.
            String start="position_scene = position_scene + cameraPosition;";
            String end="position_scene = position_scene - cameraPosition;";
            String flip="if (dot(position_scene, tbn[2]) > 0.0) {";
            int main=source.lastIndexOf("void main() {");
            int a=source.indexOf(start,main), b=source.indexOf(end,a);
            if(main>=0 && a>main && b>a && source.indexOf(flip,b)>b
                    && source.substring(a,b).contains("position_scene = animate_vertex(")) {
                return source.substring(0,main)+"uniform int sableseasSurfacePass;\n"+source.substring(main,a)
                        +"if (sableseasSurfacePass != 2 && sableseasSurfacePass != 3) {\n"
                        +source.substring(a,b+end.length())+"\n}\n"
                        +source.substring(b+end.length()).replace(flip,
                        "if (sableseasSurfacePass == 2) {\n"
                        +"    tbn = mat3(vec3(1,0,0), vec3(0,0,1), vec3(0,gl_Normal.y < 0.0 ? -1.0 : 1.0,0));\n"
                        +"} else "+flip);
            }
        } else if(source.contains("#define GBUFFERS_WATER") && source.contains("WAVING_WATER_VERTEX")) {
            call="DoWave(position.xyz, mat);";
            anchor="void main(";
        } else if(source.contains("#define gTERRAIN") && source.contains("waterVertexWavesEnabled")) {
            // Kappa 5.3: only the moving sea and surf already have a displaced mesh.
            call="if (mc_Entity.x == 10001) pos.y += waterVertexWaves(worldPos, 0.55);";
            anchor="void main(";
        } else return source;
        int i=source.lastIndexOf(anchor,source.indexOf(call));
        if(i<0 || source.indexOf(call)!=source.lastIndexOf(call)) return source;
        return source.substring(0,i)+"uniform int sableseasSurfacePass;\n"+
                source.substring(i).replace(call,"if (sableseasSurfacePass != 2 && sableseasSurfacePass != 3) "+call);
    }
}
