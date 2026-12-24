import com.toin.piratesableseas.surf.*;
import java.nio.*; import java.nio.file.*; import java.util.*;
import org.joml.*; import org.lwjgl.*; import org.lwjgl.glfw.*; import org.lwjgl.opengl.*;
import static org.lwjgl.opengl.GL33C.*;
import java.lang.Math;

/** Banco de prova: praia de blocos inventada, com as mesmas classes e shaders do mod. */
public class Bench {
    static final int S=320; static int[][] h=new int[S][S], kind=new int[S][S];
    static final String RES="src/main/resources/assets/sableseas/";
    static double hash(int x,int z,int s){ long v=x*0x9E3779B97F4A7C15L+z*0xC2B2AE3D27D4EB4FL+s*0x165667B19E3779F9L; v=(v^(v>>>30))*0xBF58476D1CE4E5B9L; v=(v^(v>>>27))*0x94D049BB133111EBL; return((v^(v>>>31))>>>11)*0x1.0p-53; }
    static double vn(double x,double z,int s){ int ix=(int)Math.floor(x),iz=(int)Math.floor(z); double fx=x-ix,fz=z-iz; fx=fx*fx*(3-2*fx); fz=fz*fz*(3-2*fz);
        return (hash(ix,iz,s)*(1-fx)+hash(ix+1,iz,s)*fx)*(1-fz)+(hash(ix,iz+1,s)*(1-fx)+hash(ix+1,iz+1,s)*fx)*fz; }
    /** h = y of the top block. Sea plane 63: water fills up to block 62. */
    static void terrain(String scene){
        for(int x=0;x<S;x++) for(int z=0;z<S;z++){
            double shore=150+18*Math.sin(x*.021)+9*Math.sin(x*.057+1)+10*(vn(x*.05,z*.05,1)-.5)+4*(vn(x*.15,z*.15,2)-.5);
            double d=shore-z; // >0 sea
            double y;
            if(d>0){ y=62.2-0.17*d-0.0022*d*d; y=Math.max(y,40);} else y=62.4-0.105*d+(d<-22?(-d-22)*.25:0);
            y+=1.1*(vn(x*.11,z*.11,3)-.5)*(d>0?1.4:1);
            if(scene.equals("cliff") && x>190){ if(d>-3) y=Math.min(y,d>0?50:60); else y=68+4*vn(x*.1,z*.1,4); }
            if(scene.equals("steep") && d>0) y=Math.max(44,Math.min(61.9,63.2-0.75*Math.max(0,d-1)+3*(vn(x*.09,z*.09,7)-.5)));
            if(scene.equals("reef") && d>14 && d<40) y=Math.max(y,60.4);
            int top=(int)Math.floor(y);
            h[x][z]=top; kind[x][z]= d<-26||top>66?1: (x>185&&!scene.equals("cliff"))?1:0;
        }
        if(scene.equals("pier")||scene.equals("beach")) for(int z=100;z<150;z+=6) for(int k=0;k<2;k++) h[128+k*4][z]=64;
    }
    static SurfTerrain window(int tx,int tz){ var t=new SurfTerrain(SurfSolver.W); int ox=tx-SurfSolver.MARGIN,oz=tz-SurfSolver.MARGIN;
        for(int x=0;x<t.size;x++) for(int z=0;z<t.size;z++){ int i=t.index(x,z), wx=ox+x,wz=oz+z; t.ocean[i]=true;
            if(wx<0||wz<0||wx>=S||wz>=S){ t.depth[i]=SurfTerrain.UNLOADED; continue; }
            int top=h[wx][wz]; if(top<62){ t.depth[i]=(byte)Math.min(15,62-top);} else { int up=top+1-63; t.top[i]= up>4?SurfTerrain.BLOCKED:(byte)(up*16);} }
        return t; }

    static int prog(String v,String f)throws Exception{ int p=glCreateProgram(); for(int k=0;k<2;k++){ int s=glCreateShader(k==0?GL_VERTEX_SHADER:GL_FRAGMENT_SHADER); glShaderSource(s,k==0?v:f); glCompileShader(s); if(glGetShaderi(s,GL_COMPILE_STATUS)==0) throw new RuntimeException(glGetShaderInfoLog(s)); glAttachShader(p,s);} 
        String[] at={"Position","Color","UV0","UV1","UV2","Normal"}; for(int i=0;i<at.length;i++) glBindAttribLocation(p,i,at[i]); glLinkProgram(p); if(glGetProgrami(p,GL_LINK_STATUS)==0) throw new RuntimeException(glGetProgramInfoLog(p)); return p; }
    static String src(String n)throws Exception{ String s=Files.readString(Path.of(RES+"shaders/core/"+n)); return s.replace("#moj_import <sableseas:surf.glsl>",Files.readString(Path.of(RES+"shaders/include/surf.glsl"))); }
    static int loc(int p,String n){ return glGetUniformLocation(p,n); }

    static class Buf{ float[] d=new float[1<<16]; int n; void v(double x,double y,double z,double r,double g,double b,double a,double u,double v,double run,double kd,double nx,double nz){ if(n+14>d.length) d=Arrays.copyOf(d,d.length*2); float[] q=d; int i=n; q[i]=(float)x;q[i+1]=(float)y;q[i+2]=(float)z;q[i+3]=(float)r;q[i+4]=(float)g;q[i+5]=(float)b;q[i+6]=(float)a;q[i+7]=(float)u;q[i+8]=(float)v;q[i+9]=(float)run;q[i+10]=(float)kd;q[i+11]=(float)nx;q[i+12]=0;q[i+13]=(float)nz;n+=14;} int count(){return n/14;} }
    static int vao,vbo,ebo,ecap;
    static void draw(Buf b){ if(b.n==0) return; glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER,vbo); var fb=BufferUtils.createFloatBuffer(b.n); fb.put(b.d,0,b.n).flip(); glBufferData(GL_ARRAY_BUFFER,fb,GL_STREAM_DRAW);
        int quads=b.count()/4; glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,ebo); if(quads>ecap){ ecap=quads*2; var ib=BufferUtils.createIntBuffer(ecap*6); for(int q=0;q<ecap;q++){int o=q*4; ib.put(o).put(o+1).put(o+2).put(o+2).put(o+3).put(o);} ib.flip(); glBufferData(GL_ELEMENT_ARRAY_BUFFER,ib,GL_STATIC_DRAW);} 
        glFinish(); long t=System.nanoTime(); for(int i=0;i<COST;i++) glDrawElements(GL_TRIANGLES,quads*6,GL_UNSIGNED_INT,0); glFinish(); spent+=System.nanoTime()-t; }
    /** -Dcost=20 repete cada desenho e mostra o tempo de cada passe. */
    static final int COST=Integer.getInteger("cost",1); static long spent;
    static void cost(String name){ if(COST>1) System.out.printf("  %s %.2f ms%n",name,spent/1e6/COST); spent=0; }

    static final String BV="#version 150\nin vec3 Position;in vec4 Color;in vec2 UV0;uniform mat4 ModelViewMat;uniform mat4 ProjMat;out vec4 c;out vec2 uv;out float dist;out vec3 pos;void main(){vec4 v=ModelViewMat*vec4(Position,1.);gl_Position=ProjMat*v;c=Color;uv=UV0;dist=length(v.xyz);pos=Position;}";
    static final String BF="#version 150\nin vec4 c;in vec2 uv;in float dist;in vec3 pos;uniform float FogStart,FogEnd;uniform vec4 FogColor;uniform float Water;uniform float SurfTime;out vec4 o;float h(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5);}void main(){vec2 p=floor(uv*16.);float n=h(p);vec3 k=c.rgb*(Water>0.?(.80+.20*h(floor(uv*vec2(16.,4.)+vec2(0.,SurfTime*.6)))):(.86+.14*n));float f=smoothstep(FogStart,FogEnd,dist);o=vec4(mix(k,FogColor.rgb,f),c.a);}";

    static double rest=62+8/9.0;
    static double ambient(double x,double z,double t,double d){ double f=d!=d?1:SurfMath.smooth(0,16,d)*SurfMath.smooth(.5,2.5,d); return f*(.55+.45*(Math.sin(x*.19+z*.28+t*1.1)*.6+Math.sin(x*.31-z*.17+t*1.4)*.4+Math.sin(x*.07+z*.12-t*.7)*.5)); }
    static float bal(double v,double floor,double sky,double f){ double l=f*.22; return (float)Math.max(floor,Math.min(1,v+l*(sky-v))); }

    public static void main(String[] a)throws Exception{
        // args: scene out width height height0 camera(x,y,z,yaw,pitch) times...
        String scene=a[0]; int W=Integer.parseInt(a[2]),H=Integer.parseInt(a[3]); double big=Double.parseDouble(a[4]);
        terrain(scene); long t0=System.nanoTime(); var field=new SurfField(); var solver=new SurfSolver(); int built=0;
        for(int rep=0;rep<(System.getProperty("warm")!=null?20:1);rep++){ t0=System.nanoTime(); built=0; for(int tx=0;tx<S;tx+=64) for(int tz=0;tz<S;tz+=64){ field.put(solver.solve(window(tx,tz),tx,tz)); built++; } }
        System.out.printf("tiles %d in %.1f ms%n",built,(System.nanoTime()-t0)/1e6);
        GLFW.glfwInit(); GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR,3);GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR,2);GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE,GLFW.GLFW_OPENGL_CORE_PROFILE);GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE,0);
        long win=GLFW.glfwCreateWindow(W,H,"b",0,0); GLFW.glfwMakeContextCurrent(win); GL.createCapabilities();
        int fbo=glGenFramebuffers(),rb=glGenRenderbuffers(),db=glGenRenderbuffers(); glBindRenderbuffer(GL_RENDERBUFFER,rb); glRenderbufferStorage(GL_RENDERBUFFER,GL_RGBA8,W,H); glBindRenderbuffer(GL_RENDERBUFFER,db); glRenderbufferStorage(GL_RENDERBUFFER,GL_DEPTH_COMPONENT24,W,H); glBindFramebuffer(GL_FRAMEBUFFER,fbo); glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_RENDERBUFFER,rb); glFramebufferRenderbuffer(GL_FRAMEBUFFER,GL_DEPTH_ATTACHMENT,GL_RENDERBUFFER,db); glViewport(0,0,W,H);
        vao=glGenVertexArrays();vbo=glGenBuffers();ebo=glGenBuffers(); glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER,vbo); int st=14*4;
        glVertexAttribPointer(0,3,GL_FLOAT,false,st,0);glVertexAttribPointer(1,4,GL_FLOAT,false,st,12);glVertexAttribPointer(2,2,GL_FLOAT,false,st,28);glVertexAttribPointer(5,3,GL_FLOAT,false,st,44); for(int i:new int[]{0,1,2,5}) glEnableVertexAttribArray(i);
        int block=prog(BV,BF), foam=prog(src("surf_foam.vsh"),src("surf_foam.fsh"));
        String sv=src("surf_shore.vsh").replace("in ivec2 UV1;","in vec2 UV1;").replace("kind = UV1.y","kind = int(UV1.y)").replace("float(UV1.x) / 256.0","UV1.x"); int shore=prog(sv,src("surf_shore.fsh")); glVertexAttribPointer(3,2,GL_FLOAT,false,st,36); glEnableVertexAttribArray(3);
        var w=BufferUtils.createIntBuffer(1);var hh=BufferUtils.createIntBuffer(1);var c=BufferUtils.createIntBuffer(1); org.lwjgl.stb.STBImage.stbi_set_flip_vertically_on_load(false); var img=org.lwjgl.stb.STBImage.stbi_load(RES+"textures/surf/foam.png",w,hh,c,4);
        int tex=glGenTextures(); glBindTexture(GL_TEXTURE_2D,tex); glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w.get(0),hh.get(0),0,GL_RGBA,GL_UNSIGNED_BYTE,img); glGenerateMipmap(GL_TEXTURE_2D); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        int white=glGenTextures(); glBindTexture(GL_TEXTURE_2D,white); glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,1,1,0,GL_RGBA,GL_UNSIGNED_BYTE,BufferUtils.createByteBuffer(4).put(0,(byte)-1).put(1,(byte)-1).put(2,(byte)-1).put(3,(byte)-1)); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
        int mud=glGenTextures(); glBindTexture(GL_TEXTURE_2D,mud); var mb=BufferUtils.createByteBuffer(1024); for(int i=0;i<256;i++){ double n=.82+.3*hash(i%16,i/16,9); mb.put((byte)(60*n)).put((byte)(57*n)).put((byte)(61*n)).put((byte)-1);} mb.flip(); glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,16,16,0,GL_RGBA,GL_UNSIGNED_BYTE,mb); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
        var train=new SurfTrain(); var mesher=new SurfMesher(); float[] sky={.72f,.82f,1f,1f};
        int shot=0; int ci=5;
        double cx=Double.parseDouble(a[ci]),cy=Double.parseDouble(a[ci+1]),cz=Double.parseDouble(a[ci+2]),yaw=Double.parseDouble(a[ci+3]),pitch=Double.parseDouble(a[ci+4]);
        for(int ti=ci+5;ti<a.length;ti++){ double t=Double.parseDouble(a[ti]); train.set(t,big,0,1);
            Matrix4f mv=new Matrix4f().rotateX((float)Math.toRadians(pitch)).rotateY((float)Math.toRadians(yaw+180)), pr=new Matrix4f().perspective((float)Math.toRadians(70),W/(float)H,.05f,512);
            glClearColor(.55f,.70f,1f,1); glClear(GL_COLOR_BUFFER_BIT|GL_DEPTH_BUFFER_BIT); glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL); glDisable(GL_CULL_FACE);
            var solid=new Buf(); double[][] col={{.86,.81,.64},{.47,.66,.29},{.53,.38,.26},{.5,.5,.5}};
            for(int x=1;x<S-1;x++) for(int z=1;z<S-1;z++){ int top=h[x][z]; double[] k=kind[x][z]==1&&top>=62?col[x>185&&z<154+18*Math.sin(x*.021)?2:1]:col[0]; double X=x-cx,Z=z-cz,Y=top+1-cy; if(X*X+Z*Z>130*130) continue;
                solid.v(X,Y,Z,k[0],k[1],k[2],1,0,0,0,0,0,0);solid.v(X,Y,Z+1,k[0],k[1],k[2],1,0,1,0,0,0,0);solid.v(X+1,Y,Z+1,k[0],k[1],k[2],1,1,1,0,0,0,0);solid.v(X+1,Y,Z,k[0],k[1],k[2],1,1,0,0,0,0,0);
                double[] sd=kind[x][z]==1?col[2]:col[0]; for(int s=0;s<4;s++){ int nx=x+(s==0?-1:s==1?1:0),nz=z+(s==2?-1:s==3?1:0); int nt=h[nx][nz]; if(nt>=top) continue; double sh=s<2?.6:.8; double ax=X+(s==1?1:0),az=Z+(s==3?1:0),bx=ax+(s<2?0:1),bz=az+(s<2?1:0); double y0=nt+1-cy;
                    solid.v(ax,y0,az,sd[0]*sh,sd[1]*sh,sd[2]*sh,1,0,nt,0,0,0,0);solid.v(bx,y0,bz,sd[0]*sh,sd[1]*sh,sd[2]*sh,1,1,nt,0,0,0,0);solid.v(bx,Y,bz,sd[0]*sh,sd[1]*sh,sd[2]*sh,1,1,top,0,0,0,0);solid.v(ax,Y,az,sd[0]*sh,sd[1]*sh,sd[2]*sh,1,0,top,0,0,0,0);} }
            glDisable(GL_BLEND); common(block,mv,pr,t); glUniform1f(loc(block,"Water"),0); draw(solid);
            SurfMesher.Sea sea=(x,z)->{ var tile=field.at((int)Math.floor(x),(int)Math.floor(z)); double d=Double.NaN; if(tile!=null){ d=tile.distance[SurfTile.corner((int)Math.floor(x)-tile.x,(int)Math.floor(z)-tile.z)]; if(d==0) d=Double.NaN; } return rest+.015+ambient(x,z,t,d); };
            var water=new Buf(); for(int x=1;x<S-2;x++) for(int z=1;z<S-2;z++){ if(h[x][z]>=62&&h[x+1][z]>=62&&h[x][z+1]>=62&&h[x+1][z+1]>=62) continue; if(Math.hypot(x-cx,z-cz)>140) continue; for(int q=0;q<4;q++){ int px=x+(q>1?1:0),pz=z+(q==1||q==2?1:0); wv(water,px,sea.height(px,pz),pz,cx,cy,cz,q>1?1:0,q==1||q==2?1:0,1,1,0); } }
            glEnable(GL_BLEND); glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA); common(block,mv,pr,t); glUniform1f(loc(block,"Water"),1); draw(water);
            long m0=System.nanoTime(); int reps=System.getProperty("warm")!=null?400:1; for(int r=0;r<reps;r++){ if(r==reps/2) m0=System.nanoTime(); mesher.build(field,train,cx,cy,cz,100,63,sea,(x0,y0,z0,x1,y1,z1)->false); } double ms=(System.nanoTime()-m0)/1e6/Math.max(1,reps-reps/2);
            var rib=new Buf(); var rf=new Buf(); int P=SurfMesher.P; int nearQ=0; 
            for(int s=0;s<mesher.slices;s++){ int A=mesher.sliceA[s],B=mesher.sliceB[s]; int prev=0; int[] skin=SurfMesher.SKIN[mesher.sliceDetail[s]]; for(int k=1;k<skin.length;k++){ int p=skin[k]; int[] id={A*P+prev,B*P+prev,B*P+p,A*P+p}; prev=p; nearQ++;
                    if(mesher.alpha[id[0]]+mesher.alpha[id[1]]+mesher.alpha[id[2]]+mesher.alpha[id[3]]>.02) for(int q=0;q<4;q++) wr(rib,mesher,id[q],q,(k%4)/4.0);
                    if(mesher.foam[id[0]]+mesher.foam[id[1]]+mesher.foam[id[2]]+mesher.foam[id[3]]>.03) for(int q=0;q<4;q++){ int i=id[q]; double fa=mesher.foam[i]*Math.min(1,mesher.alpha[i]*1.2+.1*mesher.foam[i]); rf.v(mesher.x[i]*.998,mesher.y[i]*.998,mesher.z[i]*.998,mesher.glow[i]*mesher.alpha[i],mesher.shade[i],0,fa,mesher.u[i],mesher.v[i],0,0,0,0);} } }
            cost("mundo"); glUseProgram(block); draw(rib);
            for(int s=0;s<mesher.slices;s++){ if(mesher.sliceDetail[s]>1) continue; for(int part=0;part<2;part++) for(int k=1;k<3;k++){ int A=(mesher.sliceA[s]*2+part)*3,B=(mesher.sliceB[s]*2+part)*3; int[] id={A+k-1,B+k-1,B+k,A+k}; if(mesher.veilA[id[0]]+mesher.veilA[id[1]]<.03) continue; for(int q=0;q<4;q++){int i=id[q]; rf.v(mesher.veilX[i],mesher.veilY[i],mesher.veilZ[i],0,1,1,mesher.veilA[i],mesher.veilU[i],mesher.veilV[i],0,0,0,0);} } }
            var lay=new Buf(); for(int q=0;q<mesher.quads*4;q++) lay.v(mesher.foamX[q],mesher.foamY[q]+.02,mesher.foamZ[q],0,1,0,mesher.foamA[q],mesher.foamU[q],mesher.foamV[q],0,0,0,0);
            for(int q=0;q<mesher.sprays*4;q++) lay.v(mesher.sprayX[q],mesher.sprayY[q],mesher.sprayZ[q],0,1,1,mesher.sprayA[q],mesher.sprayU[q],mesher.sprayV[q],0,0,0,0); glDepthMask(false); glEnable(GL_POLYGON_OFFSET_FILL); glPolygonOffset(-1,-10); common(foam,mv,pr,t); glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D,tex); glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D,white); glUniform1i(loc(foam,"Sampler0"),0);glUniform1i(loc(foam,"Sampler2"),2); glUniform4f(loc(foam,"ColorModulator"),1,1,1,1); cost("onda"); draw(lay); cost("espuma deitada"); draw(rf); cost("espuma da onda");
            common(shore,mv,pr,t); glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D,mud); glUniform1i(loc(shore,"Sampler0"),0);glUniform1i(loc(shore,"Sampler1"),1);glUniform1i(loc(shore,"Sampler2"),2); glUniform4f(loc(shore,"WaterTint"),.30f,.55f,.80f,1);glUniform4f(loc(shore,"SkyTint"),.62f,.76f,1f,1); glUniform3f(loc(shore,"Swell"),0,1,0);
            float[] ag=new float[16],he=new float[16],se=new float[16]; for(int i=0;i<10;i++){ag[i]=(float)train.age[i];he[i]=(float)train.height[i];se[i]=(float)train.seed[i];} glUniformMatrix4fv(loc(shore,"WaveAge"),false,ag);glUniformMatrix4fv(loc(shore,"WaveHeight"),false,he);glUniformMatrix4fv(loc(shore,"WaveSeed"),false,se);
            glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA); int cells=0; for(var tile:field.tiles().values()){ if(tile.shoreCount==0) continue; cells+=tile.shoreCount; var b=new Buf(); SurfShore.build(tile,(cell,kd,side,x,y,z,run,u,v)->{ int gx=tile.x+tile.shoreCell[cell]/SurfTile.N,gz=tile.z+tile.shoreCell[cell]%SurfTile.N; boolean earth=kind[gx][gz]==1; int cc=SurfShore.corner(tile,x,z); b.v(x,y,z,cc<0?tile.shoreEnergy[cell]:tile.energy[cc],earth?.35:.42,earth?.92:0,earth?.5:.6,u,v,run,kd,cc<0?tile.shoreToX[cell]:tile.toX[cc],cc<0?tile.shoreToZ[cell]:tile.toZ[cc]);}); glUniform3f(loc(shore,"Origin"),(float)(tile.x-cx),(float)(63-cy),(float)(tile.z-cz)); glUniform3f(loc(shore,"World"),Math.floorMod(tile.x,1200),0,Math.floorMod(tile.z,1200)); glUniform3f(loc(shore,"Phase"),(float)(tile.x*.083+tile.z*.047),(float)(tile.z*.091-tile.x*.039),(float)((tile.x+tile.z)*.23)); draw(b); }
            cost("praia");
            glDisable(GL_POLYGON_OFFSET_FILL); glDepthMask(true);
            var px=BufferUtils.createByteBuffer(W*H*4); glReadPixels(0,0,W,H,GL_RGBA,GL_UNSIGNED_BYTE,px); var bi=new java.awt.image.BufferedImage(W,H,1); for(int y=0;y<H;y++) for(int x=0;x<W;x++){int i=((H-1-y)*W+x)*4; bi.setRGB(x,y,(px.get(i)&255)<<16|(px.get(i+1)&255)<<8|px.get(i+2)&255);} javax.imageio.ImageIO.write(bi,"png",new java.io.File(a[1]+(shot++)+".png"));
            System.out.printf("t=%.2f mesh %.3f ms frames %d slices %d ribbon quads %d foam quads %d shore cells %d gl %d%n",t,ms,mesher.frames,mesher.slices,nearQ,mesher.quads,cells,glGetError()); }
    }
    static void common(int p,Matrix4f mv,Matrix4f pr,double t){ glUseProgram(p); float[] m=new float[16]; glUniformMatrix4fv(loc(p,"ModelViewMat"),false,mv.get(m)); glUniformMatrix4fv(loc(p,"ProjMat"),false,pr.get(m)); glUniform1f(loc(p,"FogStart"),96);glUniform1f(loc(p,"FogEnd"),128);glUniform4f(loc(p,"FogColor"),.72f,.82f,1f,1);glUniform1f(loc(p,"SurfTime"),(float)t); glUniform1f(loc(p,"NightGlow"),Float.parseFloat(System.getProperty("glow","0"))); }
    static void wv(Buf b,double x,double y,double z,double cx,double cy,double cz,double u,double v,double al,double shade,double glow){ double d=Math.hypot(x-cx,z-cz),dy=Math.abs(y-cy); double g=Math.min(1,d/(d+dy*2.2+.8)); double r=bal(.247,.20,.45,g),gr=bal(.463,.32,.60,g),bl=bal(.894,.45,.85,g); r=mix(r,.50,glow*.6)*shade;gr=mix(gr,.92,glow*.6)*shade;bl=mix(bl,.90,glow*.6)*shade; b.v(x-cx,y-cy,z-cz,r,gr,bl,(.62+g*.27)*al,u,v,0,0,0,0); }
    static void wr(Buf b,SurfMesher m,int i,int q,double tv){ double d=Math.hypot(m.x[i],m.z[i]),dy=Math.abs(m.y[i]); double g=Math.min(1,d/(d+dy*2.2+.8)); double r=bal(.247,.20,.45,g),gr=bal(.463,.32,.60,g),bl=bal(.894,.45,.85,g); double gl=m.glow[i]*.6,s=m.shade[i]; r=mix(r,.50,gl)*s;gr=mix(gr,.92,gl)*s;bl=mix(bl,.90,gl)*s; b.v(m.x[i],m.y[i],m.z[i],r,gr,bl,(.62+g*.27)*m.alpha[i],q==1||q==2?1:0,tv+(q>1?.25:0),0,0,0,0); }
    static double mix(double a,double b,double t){return a+(b-a)*t;}
}
