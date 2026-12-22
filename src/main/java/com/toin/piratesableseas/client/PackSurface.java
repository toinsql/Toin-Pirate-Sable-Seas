package com.toin.piratesableseas.client;

/** Preserve native ripple shading, skipping vertex displacement only on our already displaced water. */
public final class PackSurface {
    private PackSurface() {}
    public static String patch(String path,String source) {
        if(!path.equals("/world0/gbuffers_water.vsh") || source.contains("sableseasSurfacePass")) return source;
        String call,anchor;
        if(source.contains("#define PROGRAM_GBUFFERS_WATER") && source.contains("case MATERIAL_WATER:")) {
            call="world_pos.y += get_water_displacement(world_pos, skylight);";
            anchor="float get_water_displacement(";
        } else if(source.contains("#define GBUFFERS_WATER") && source.contains("WAVING_WATER_VERTEX")) {
            call="DoWave(position.xyz, mat);";
            anchor="void main(";
        } else return source;
        int i=source.lastIndexOf(anchor,source.indexOf(call));
        if(i<0 || source.indexOf(call)!=source.lastIndexOf(call)) return source;
        return source.substring(0,i)+"uniform int sableseasSurfacePass;\n"+
                source.substring(i).replace(call,"if (sableseasSurfacePass != 2 && sableseasSurfacePass != 3) "+call);
    }
}
