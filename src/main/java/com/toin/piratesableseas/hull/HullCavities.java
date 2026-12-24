package com.toin.piratesableseas.hull;

import com.toin.piratesableseas.hull.HullInteriorMap.Box;
import java.util.*;

/**
 * Dry air inside cells that a slab, stair, panel or any other shape only partly fills.
 * The cell is cut along the shape's own planes; every resulting air pocket is then followed to its neighbours.
 */
final class HullCavities {
    private static final int[][] SIDES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private static final int LIMIT=4096;
    private static final class Cell {
        final double[][] cuts=new double[3][];
        final int nx,ny,nz;
        final int[] group;
        final double[] min={1,1,1},max={0,0,0};
        final BitSet dry=new BitSet();
        int groups;
        Cell(List<Box> shape,int x,int y,int z){
            var axes=List.of(new TreeSet<Double>(),new TreeSet<Double>(),new TreeSet<Double>());
            double[][] parts=new double[shape.size()][];
            for(int i=0;i<parts.length;i++){
                var b=shape.get(i);
                parts[i]=new double[]{b.minX()-x,b.minY()-y,b.minZ()-z,b.maxX()-x,b.maxY()-y,b.maxZ()-z};
            }
            for(int a=0;a<3;a++){
                axes.get(a).add(0.);axes.get(a).add(1.);
                for(var p:parts){
                    axes.get(a).add(p[a]);axes.get(a).add(p[a+3]);
                    min[a]=Math.min(min[a],p[a]);max[a]=Math.max(max[a],p[a+3]);
                }
                cuts[a]=axes.get(a).stream().mapToDouble(v->v).toArray();
            }
            nx=cuts[0].length-1;ny=cuts[1].length-1;nz=cuts[2].length-1;
            group=(long)nx*ny*nz>LIMIT?null:new int[nx*ny*nz];
            if(group==null)return;
            for(int i=0;i<group.length;i++){
                double px=mid(0,i%nx),py=mid(1,i/nx/nz),pz=mid(2,i/nx%nz);
                for(var p:parts)if(px>p[0]&&px<p[3]&&py>p[1]&&py<p[4]&&pz>p[2]&&pz<p[5]){group[i]=-1;break;}
            }
            int[] stack=new int[group.length];
            for(int i=0;i<group.length;i++)if(group[i]==0){
                int size=1;stack[0]=i;group[i]=++groups;
                while(size>0){
                    int at=stack[--size];
                    for(int[] d:SIDES){
                        int n=step(at,d);
                        if(n>=0 && group[n]==0){group[n]=groups;stack[size++]=n;}
                    }
                }
            }
        }
        double mid(int axis,int i){return (cuts[axis][i]+cuts[axis][i+1])*.5;}
        int step(int i,int[] d){
            int a=i%nx+d[0],b=i/nx/nz+d[1],c=i/nx%nz+d[2];
            return a<0||b<0||c<0||a>=nx||b>=ny||c>=nz?-1:(b*nz+c)*nx+a;
        }
        int at(double x,double y,double z){
            return (slot(1,y)*nz+slot(2,z))*nx+slot(0,x);
        }
        int slot(int axis,double v){
            int i=0;
            while(i<cuts[axis].length-2 && v>=cuts[axis][i+1])i++;
            return i;
        }
        Box box(int i,int x,int y,int z){
            int a=i%nx,b=i/nx/nz,c=i/nx%nz;
            return new Box(x+cuts[0][a],y+cuts[1][b],z+cuts[2][c],x+cuts[0][a+1],y+cuts[1][b+1],z+cuts[2][c+1]);
        }
    }
    private HullCavities(){}

    /** Dry boxes for each requested cell. A cell whose whole air is dry maps to null. */
    static Map<Integer,List<Box>> resolve(HullInteriorMap.SolidQuery solid,BitSet interior,Map<Integer,List<Box>> shapes,
            Collection<Integer> wanted,int ox,int oy,int oz,int sx,int sy,int sz){
        var cells=new HashMap<Integer,Cell>();
        for(int i:wanted)cells.put(i,new Cell(shapes.get(i),ox+i%sx,oy+i/(sx*sz),oz+i/sx%sz));
        // Dry air can continue through a row of partial cells, such as a stair corner.
        for(int pass=0;pass<3;pass++){
            boolean changed=false;
            for(var entry:cells.entrySet()){
                var c=entry.getValue();
                if(c.group==null || c.groups==0)continue;
                int x=entry.getKey()%sx,z=entry.getKey()/sx%sz,y=entry.getKey()/(sx*sz);
                boolean[] in=new boolean[c.groups+1],out=new boolean[c.groups+1];
                int[][] inside=new int[c.groups+1][6];
                for(int i=0;i<c.group.length;i++){
                    int g=c.group[i];
                    if(g<0)continue;
                    for(int s=0;s<6;s++){
                        int[] d=SIDES[s];
                        if(c.step(i,d)>=0)continue;
                        int a=x+d[0],b=y+d[1],e=z+d[2];
                        if(a<0||b<0||e<0||a>=sx||b>=sy||e>=sz){out[g]=true;continue;}
                        int near=(b*sz+e)*sx+a;
                        if(interior.get(near)){in[g]=true;inside[g][s]=1;continue;}
                        if(!solid.isSolid(ox+a,oy+b,oz+e)){out[g]=true;continue;}
                        var other=cells.get(near);
                        if(other==null || other.group==null){
                            if(!shapes.containsKey(near))continue;
                            out[g]=true;continue;
                        }
                        int k=other.at(d[0]==0?c.mid(0,i%c.nx):d[0]>0?0:1,d[1]==0?c.mid(1,i/c.nx/c.nz):d[1]>0?0:1,
                                d[2]==0?c.mid(2,i/c.nx%c.nz):d[2]>0?0:1);
                        if(other.group[k]<0)continue;
                        if(other.dry.get(k)){in[g]=true;inside[g][s]=1;}else out[g]=true;
                    }
                }
                boolean above=y+1<sy && solid.isSolid(ox+x,oy+y+1,oz+z);
                boolean below=y>0 && solid.isSolid(ox+x,oy+y-1,oz+z);
                for(int i=0;i<c.group.length;i++){
                    int g=c.group[i];
                    if(g<0 || c.dry.get(i))continue;
                    if(in[g] && !out[g] || enclosed(c,i,above,below) || in[g] && inward(c,i,inside[g])){
                        c.dry.set(i);changed=true;
                    }
                }
            }
            if(!changed)break;
        }
        var result=new HashMap<Integer,List<Box>>();
        cells.forEach((i,c)->{
            var boxes=new ArrayList<Box>();
            boolean full=c.group!=null;
            if(full)for(int k=0;k<c.group.length;k++){
                if(c.group[k]<0)continue;
                if(c.dry.get(k))boxes.add(c.box(k,ox+i%sx,oy+i/(sx*sz),oz+i/sx%sz));else full=false;
            }
            result.put(i,full?null:boxes);
        });
        return result;
    }
    /** Half blocks stacked in a wall leave horizontal grooves between solids. They belong to the wall. */
    private static boolean enclosed(Cell c,int i,boolean above,boolean below){
        int layer=c.nx*c.nz,column=i%layer;
        boolean up=above,down=below;
        for(int k=i+layer;k<c.group.length;k+=layer)up|=c.group[k]<0;
        for(int k=i-layer;k>=0;k-=layer)down|=c.group[k]<0;
        if(!up || !down)return false;
        for(int k=column;k<c.group.length;k+=layer)if(c.group[k]<0)return true;
        return false;
    }
    /** Air open to both sides is dry only from the solid towards the room. */
    private static boolean inward(Cell c,int i,int[] inside){
        double[] p={c.mid(0,i%c.nx),c.mid(1,i/c.nx/c.nz),c.mid(2,i/c.nx%c.nz)};
        for(int s=0;s<6;s++){
            if(inside[s]==0)continue;
            int axis=s/2;
            boolean dry=s%2==0?p[axis]>c.min[axis]:p[axis]<c.max[axis];
            for(int a=0;a<3 && dry;a++)if(a!=axis)dry=p[a]>c.min[a] && p[a]<c.max[a];
            if(dry)return true;
        }
        return false;
    }
}
