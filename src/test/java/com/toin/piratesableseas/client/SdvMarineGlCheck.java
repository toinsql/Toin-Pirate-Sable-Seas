package com.toin.piratesableseas.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.zip.ZipFile;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;

/** Standalone hidden-driver check, not a Minecraft or in-game visual test. */
public final class SdvMarineGlCheck {
    private static int shader(int type, String source) {
        int id = glCreateShader(type);
        glShaderSource(id, source);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == 0) throw new AssertionError(glGetShaderInfoLog(id));
        return id;
    }

    private static int program(String vertex, String fragment) {
        int v = shader(GL_VERTEX_SHADER, vertex), f = shader(GL_FRAGMENT_SHADER, fragment), p = glCreateProgram();
        glAttachShader(p, v); glAttachShader(p, f); glLinkProgram(p);
        if (glGetProgrami(p, GL_LINK_STATUS) == 0) throw new AssertionError(glGetProgramInfoLog(p));
        glDeleteShader(v); glDeleteShader(f);
        return p;
    }

    private static String preprocess(String source) throws Exception {
        Class<?> pair = Class.forName("net.irisshaders.iris.helpers.StringPair");
        List<Object> macros = new ArrayList<>();
        for (String[] macro : new String[][]{{"MC_VERSION", "12101"}, {"MC_GL_VERSION", "460"},
                {"MC_OS_WINDOWS", "1"}, {"MC_RENDER_QUALITY", "1.0"}, {"MC_SHADOW_QUALITY", "1.0"}}) {
            macros.add(pair.getConstructor(String.class, String.class).newInstance(macro[0], macro[1]));
        }
        return (String) Class.forName("net.irisshaders.iris.shaderpack.preprocessor.JcppProcessor")
                .getMethod("glslPreprocessSource", String.class, Iterable.class).invoke(null, source + "\n", macros);
    }

    private static String settings(String source, Properties options, boolean low) {
        for (String key : options.stringPropertyNames()) {
            source = source.replaceAll("(?m)^(\\s*#define\\s+" + java.util.regex.Pattern.quote(key) + "\\s+)\\S+",
                    "$1" + options.getProperty(key));
        }
        if (low) source = source.replaceAll("(?m)^[ \\t]*#define (VOLUMETRIC_LIGHTING|SHADOW_MAPPING)(?:[ \\t]+//[^\\n]*)?[ \\t]*$", "");
        return source;
    }

    public static void main(String[] args) throws Exception {
        if (!glfwInit()) throw new AssertionError("GLFW unavailable");
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3); glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_COMPAT_PROFILE);
        long window = glfwCreateWindow(16, 16, "SDV marine shader verification", 0, 0);
        if (window == 0) throw new AssertionError("OpenGL compatibility context unavailable");
        try {
            glfwMakeContextCurrent(window); GL.createCapabilities();
            Path output = Path.of("build/qa/sdv-marine"); Files.createDirectories(output);
            Properties options = new Properties();
            try (var stream = Files.newInputStream(Path.of("run/shaderpacks/superDuperVanilla (1).zip.txt"))) { options.load(stream); }
            try (ZipFile zip = new ZipFile("run/shaderpacks/superDuperVanilla (1).zip")) {
                for (boolean low : new boolean[]{false, true}) for (String name : new String[]{"deferred1", "composite", "gbuffers_water", "gbuffers_entities", "gbuffers_block"}) {
                    String fragment = SdvMarineShaderTest.expand(zip, "shaders/world0/" + name + ".fsh");
                    String adapted = SdvMarineShader.patch("/world0/" + name + ".fsh", fragment);
                    if (fragment.equals(adapted)) throw new AssertionError("Unexpected adapter scope " + name);
                    String fs = preprocess(settings(adapted, options, low));
                    String vertex = SdvMarineShaderTest.expand(zip, "shaders/world0/" + name + ".vsh");
                    String vs = preprocess(settings(SdvMarineShader.patch("/world0/" + name + ".vsh", vertex), options, low));
                    Files.writeString(output.resolve(name + (low ? "-low" : "") + ".fsh"), fs);
                    if (low && fs.contains("volumeData += getShdCol")) throw new AssertionError("Low variant still has shadow integration");
                    int p = program(vs, fs); glDeleteProgram(p);
                    System.out.println("PASS actual SDV " + name + (low ? " without shadow/volumetric mapping" : " with saved settings"));
                }
            }
            maskChecks();
            foamChecks();
            foamFadeCheck();
            materialBlendCheck();
            coverageParityCheck();
            ShipWindowViewGlCheck.check();
            System.out.println("PASS driver " + glGetString(GL_RENDERER));
        } finally { glfwDestroyWindow(window); glfwTerminate(); }
    }

    private static String resource(String path) throws Exception {
        try (var stream = SdvMarineGlCheck.class.getResourceAsStream(path)) {
            return new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static void coverageParityCheck() throws Exception {
        String helper = resource("/assets/sableseas/shaders/include/foam_coverage.glsl");
        String vertex = "#version 150\nout float vertexDistance; out vec4 vertexColor; out vec2 texCoord0; out float crestHeight; out float trail; out float aeration; uniform vec2 wake; out vec3 worldPos; uniform float mask; uniform float crest;"
                + "void main(){ vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2); gl_Position=vec4(p*2-1,0,1); worldPos=vec3(p.x*80-40,63+crest,p.y*80-40); vertexDistance=40; vertexColor=vec4(1,1,1,mask); texCoord0=p; crestHeight=crest; trail=wake.x; aeration=wake.y; }";
        String standalone = resource("/assets/sableseas/shaders/core/ocean_foam.fsh").replace("#moj_import <sableseas:foam_coverage.glsl>", helper);
        int[] programs = {program(vertex, resource("/assets/sableseas/shaders/test/foam_reference.fsh")), program(vertex, standalone),
                program(vertex, "#version 150\nuniform sampler2D Sampler0; uniform float FoamTime; uniform vec4 FoamParams; uniform vec3 WaveDirection; uniform vec4 FoamDynamics;"
                        + "in float vertexDistance; in vec4 vertexColor; in vec3 worldPos; in float crestHeight; out vec4 result;\n" + helper
                        + "\nvoid main(){ vec2 pattern=sableFoamPattern(Sampler0,worldPos,vertexDistance,FoamTime,FoamParams,WaveDirection,FoamDynamics); float a=sableFoamAlpha(pattern,vertexColor.a,crestHeight,FoamParams,FoamDynamics); if(a<=0.003)discard; result=vec4(1,1,1,a); }")};
        int fbo = glGenFramebuffers(), target = glGenTextures(), vao = glGenVertexArrays();
        glBindFramebuffer(GL_FRAMEBUFFER, fbo); glBindVertexArray(vao);
        glBindTexture(GL_TEXTURE_2D, target); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 32, 32, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target, 0);
        glDrawBuffer(GL_COLOR_ATTACHMENT0); glReadBuffer(GL_COLOR_ATTACHMENT0); glViewport(0,0,32,32); glDisable(GL_BLEND);
        java.awt.image.BufferedImage image;
        try (var stream = SdvMarineGlCheck.class.getResourceAsStream("/assets/sableseas/textures/ocean/foam.png")) { image=javax.imageio.ImageIO.read(stream); }
        var data=BufferUtils.createByteBuffer(image.getWidth()*image.getHeight()*4);
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++) {
            int pixel=image.getRGB(x,y); data.put((byte)(pixel>>16)).put((byte)(pixel>>8)).put((byte)pixel).put((byte)(pixel>>>24));
        }
        data.flip(); int texture=texture(0,image.getWidth(),image.getHeight(),data);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        float[] reference=new float[1024]; int cases=0;
        for(float density:new float[]{0,0.1f,1,2})for(float opacity:new float[]{0,0.75f,1})for(float contrast:new float[]{1,2.25f})for(float crest:new float[]{-1,1})for(float mask:new float[]{0,0.05f,0.4f,1}) {
            for(int n=0;n<programs.length;n++) {
                int p=programs[n]; glUseProgram(p);
                glUniform1i(glGetUniformLocation(p,"Sampler0"),0); glUniform1f(glGetUniformLocation(p,"FoamTime"),37);
                glUniform4f(glGetUniformLocation(p,"FoamParams"),density,opacity,contrast,1); glUniform3f(glGetUniformLocation(p,"WaveDirection"),0.8f,0.6f,12);
                glUniform4f(glGetUniformLocation(p,"FoamDynamics"),1,1,1,1); glUniform1f(glGetUniformLocation(p,"mask"),mask); glUniform1f(glGetUniformLocation(p,"crest"),crest);
                glUniform4f(glGetUniformLocation(p,"ColorModulator"),1,1,1,1); glUniform1f(glGetUniformLocation(p,"FoamBrightness"),1);
                glUniform1f(glGetUniformLocation(p,"FogStart"),1000); glUniform1f(glGetUniformLocation(p,"FogEnd"),2000);
                glClearColor(0,0,0,0); glClear(GL_COLOR_BUFFER_BIT); glDrawArrays(GL_TRIANGLES,0,3);
                var pixels=BufferUtils.createFloatBuffer(4096); glReadPixels(0,0,32,32,GL_RGBA,GL_FLOAT,pixels);
                for(int i=0;i<1024;i++) {
                    float alpha=pixels.get(i*4+3);
                    if(n==0) reference[i]=alpha;
                    else if(!Float.isFinite(alpha) || Math.abs(reference[i]-alpha)>0.00005) throw new AssertionError("Foam controls drift: "+density+","+opacity+","+contrast+","+crest+","+mask+" expected="+reference[i]+" actual="+alpha);
                }
            }
            cases++;
        }
        // The default zero wake must pass all the parity cases above. Exercise both
        // new channels independently with a weak ambient crest and the real foam texture.
        int surface = programs[1];
        glUseProgram(surface);
        glUniform1f(glGetUniformLocation(surface,"mask"),.02f);
        glUniform1f(glGetUniformLocation(surface,"crest"),-1f);
        for (int mode=0;mode<2;mode++) {
            glUniform2f(glGetUniformLocation(surface,"wake"),mode,1-mode);
            glClear(GL_COLOR_BUFFER_BIT);
            glDrawArrays(GL_TRIANGLES,0,3);
            var pixels=BufferUtils.createFloatBuffer(4096);
            glReadPixels(0,0,32,32,GL_RGBA,GL_FLOAT,pixels);
            int cyan=0, white=0, gaps=0;
            for(int i=0;i<4096;i+=4) {
                float r=pixels.get(i), g=pixels.get(i+1), a=pixels.get(i+3);
                if (!(a>=0 && a<=1)) throw new AssertionError("Invalid trail opacity "+a);
                if (g-r>.2 && a>.1) cyan++;
                if (r>.8 && a>.65) white++;
                if (a<.3) gaps++;
            }
            if (mode==0 ? cyan<500 : white<40 || gaps<40)
                throw new AssertionError("Trail coverage "+cyan+" "+white+" "+gaps);
            System.out.println("PASS trail mask "+mode+" cyan="+cyan+" white="+white+" gaps="+gaps);
        }
        int blend = program("#version 150\nvoid main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);gl_Position=vec4(p*2-1,0,1);}",
                "#version 150\nuniform vec4 base; uniform float amount; out vec4 result;\n" + helper
                        + "\nvoid main(){vec4 material=sableFoamBlend(base,vec3(0.9,0.95,1),amount);result=vec4(material.rgb*material.a+vec3(0.1)*(1-material.a),material.a);}");
        glUseProgram(blend);
        for(float waterAlpha:new float[]{0,0.2f,0.8f,1})for(float amount:new float[]{0,0.01f,0.2f,0.75f,1}) {
            glUniform4f(glGetUniformLocation(blend,"base"),0.05f,0.2f,0.4f,waterAlpha);
            glUniform1f(glGetUniformLocation(blend,"amount"),amount); glDrawArrays(GL_TRIANGLES,0,3);
            var pixel=BufferUtils.createFloatBuffer(4); glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,pixel);
            float[] water={0.05f,0.2f,0.4f}, pigment={0.9f,0.95f,1};
            for(int channel=0;channel<3;channel++) {
                float expected=pigment[channel]*amount+water[channel]*waterAlpha*(1-amount)+0.1f*(1-waterAlpha)*(1-amount);
                if(Math.abs(pixel.get(channel)-expected)>0.00001)throw new AssertionError("Foam opacity attenuated twice over transparent water");
            }
            if(Math.abs(pixel.get(3)-(amount+waterAlpha*(1-amount)))>0.00001)throw new AssertionError("Combined foam opacity drift");
        }
        glDeleteProgram(blend);
        for(int p:programs)glDeleteProgram(p);
        glUseProgram(0); glBindFramebuffer(GL_FRAMEBUFFER,0); glDeleteFramebuffers(fbo); glDeleteTextures(target); glDeleteTextures(texture); glDeleteVertexArrays(vao);
        if(glGetError()!=GL_NO_ERROR)throw new AssertionError("Coverage parity GL error");
        System.out.println("PASS exact shared/native coverage vs original shader: "+cases+" density/opacity/contrast/crest/mask cases");
        System.out.println("PASS integrated pigment vs separate alpha composition: 20 transparent-water/foam cases");
    }

    private static void materialBlendCheck() {
        int p = program("#version 330 core\nvoid main(){ vec2 v=vec2((gl_VertexID<<1)&2,gl_VertexID&2); gl_Position=vec4(v*2-1,0,1); }",
                "#version 330 core\nlayout(location=0) out vec4 a; layout(location=1) out vec4 b;"
                        + "layout(location=2) out vec4 c; layout(location=3) out vec4 d; uniform float opacity;"
                        + "void main(){a=b=c=d=vec4(vec3(1),opacity);}");
        int fbo = glGenFramebuffers(), vao = glGenVertexArrays();
        int[] textures = new int[4];
        glBindFramebuffer(GL_FRAMEBUFFER, fbo); glBindVertexArray(vao); glViewport(0, 0, 1, 1);
        for (int i = 0; i < 4; i++) {
            textures[i] = glGenTextures(); glBindTexture(GL_TEXTURE_2D, textures[i]);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 1, 1, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0 + i, GL_TEXTURE_2D, textures[i], 0);
        }
        glDrawBuffers(new int[]{GL_COLOR_ATTACHMENT0, GL_COLOR_ATTACHMENT1, GL_COLOR_ATTACHMENT2, GL_COLOR_ATTACHMENT3});
        if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw new AssertionError("MRT framebuffer incomplete");
        OceanShaderPass.materialPatched("/world0/gbuffers_entities.fsh");
        OceanShaderPass.materialPatched("/world0/gbuffers_block.fsh");
        glUseProgram(p);
        try {
            for (int pass : new int[]{0, 1}) for (float alpha : new float[]{0, 0.05f, 1}) {
                for (int i = 0; i < 4; i++) {
                    glClearBufferfv(GL_COLOR, i, new float[]{0.1f, 0.1f, 0.1f, 1});
                    glDisablei(GL_BLEND, i);
                }
                OceanShaderPass.set(pass);
                ShaderFoamBlend.begin();
                glUniform1f(glGetUniformLocation(p, "opacity"), alpha);
                glDrawArrays(GL_TRIANGLES, 0, 3);
                ShaderFoamBlend.end();
                for (int i = 1; i < 4; i++) {
                    if (glIsEnabledi(GL_BLEND, i)) throw new AssertionError("MRT blend state leaked");
                    glReadBuffer(GL_COLOR_ATTACHMENT0 + i);
                    var pixel = BufferUtils.createFloatBuffer(4); glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, pixel);
                    float expected = pass == 1 ? 0.1f * (1 - alpha) + alpha : 1;
                    if (Math.abs(pixel.get(0) - expected) > 0.001) throw new AssertionError("Opaque foam material buffer " + i + ": " + pixel.get(0));
                }
            }
            if (glGetError() != GL_NO_ERROR) throw new AssertionError("MRT blend GL error");
            System.out.println("PASS MRT regression: native overwrites=1, corrected thin foam=0.145, empty foam preserves water; states restored");
        } finally {
            ShaderFoamBlend.end(); OceanShaderPass.set(0); OceanShaderPass.resetMaterials();
            glUseProgram(0); glBindFramebuffer(GL_FRAMEBUFFER, 0);
            for (int texture : textures) glDeleteTextures(texture);
            glDeleteFramebuffers(fbo); glDeleteVertexArrays(vao); glDeleteProgram(p);
        }
    }

    private static void foamFadeCheck() throws Exception {
        String body = "// Super Duper Vanilla v1.3.8\n#ifdef VERTEX\nflat out float vertexAlpha;\n"
                + "void main(){ vertexAlpha = gl_Color.a; gl_Position=gl_Vertex; }\n#endif\n"
                + "#ifdef FRAGMENT\nflat in float vertexAlpha;\nstruct Material { vec4 albedo; }; out vec4 color;\n"
                + "void main(){ Material material; material.albedo=vec4(1,1,1,0.5);\n"
                + "if(vertexAlpha >= 0.24 && vertexAlpha < 0.255) material.albedo.a *= vertexAlpha;\ncolor=material.albedo; }\n#endif\n";
        checkFoamFade("/world0/gbuffers_entities.fsh", body);
        String block = "// Super Duper Vanilla v1.3.8\n#ifdef VERTEX\nout vec3 vertexColor;\n"
                + "void main(){ vertexColor = gl_Color.rgb; gl_Position=gl_Vertex; }\n#endif\n"
                + "#ifdef FRAGMENT\nin vec3 vertexColor;\nstruct Material { vec4 albedo; }; out vec4 color;\n"
                + "uniform int blockEntityId; void getPBR(out Material material, int id){ material.albedo=vec4(1,1,1,0.5); }\n"
                + "void main(){ Material material; getPBR(material, blockEntityId); color=material.albedo; }\n#endif\n";
        checkFoamFade("/world0/gbuffers_block.fsh", block);
    }

    private static void checkFoamFade(String path, String body) throws Exception {
        String patched = SdvMarineShader.patch(path, body);
        int p = program(preprocess("#version 330 compatibility\n#define VERTEX\n" + patched),
                preprocess("#version 330 compatibility\n#define FRAGMENT\n" + patched));
        glBindFramebuffer(GL_FRAMEBUFFER, 0); glViewport(0, 0, 16, 1); glUseProgram(p); glDisable(GL_BLEND);
        for (int pass : new int[]{1, 0}) {
            glClearColor(0, 0, 0, 0); glClear(GL_COLOR_BUFFER_BIT);
            glUniform1i(glGetUniformLocation(p, "sableseasSurfacePass"), pass);
            org.lwjgl.opengl.GL11.glBegin(org.lwjgl.opengl.GL11.GL_QUADS);
            org.lwjgl.opengl.GL11.glColor4f(1, 1, 1, 0); org.lwjgl.opengl.GL11.glVertex2f(-1, -1);
            org.lwjgl.opengl.GL11.glColor4f(1, 1, 1, 1); org.lwjgl.opengl.GL11.glVertex2f(1, -1);
            org.lwjgl.opengl.GL11.glColor4f(1, 1, 1, 1); org.lwjgl.opengl.GL11.glVertex2f(1, 1);
            org.lwjgl.opengl.GL11.glColor4f(1, 1, 1, 0); org.lwjgl.opengl.GL11.glVertex2f(-1, 1);
            org.lwjgl.opengl.GL11.glEnd();
            for (int x : new int[]{3, 12}) {
                var pixel = BufferUtils.createFloatBuffer(4); glReadPixels(x, 0, 1, 1, GL_RGBA, GL_FLOAT, pixel);
                float expected = pass == 1 ? ShaderFoamMath.coveredAlpha(0.5f, (x + 0.5f) / 16) : 0.5f;
                if (Math.abs(pixel.get(3) - expected) > 0.02) throw new AssertionError("Flat foam fade / affected entity: " + pixel.get(3));
            }
        }
        glUseProgram(0); glDeleteProgram(p);
        System.out.println("PASS bounded foam coverage and unchanged native alpha: " + path);
    }

    private static void foamChecks() throws Exception {
        // An actual NEW_ENTITY BufferBuilder rejects missing normals/overlay/light attributes.
        try (var bytes = new com.mojang.blaze3d.vertex.ByteBufferBuilder(4096)) {
            var builder = new com.mojang.blaze3d.vertex.BufferBuilder(bytes,
                    com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY);
            var consumer = new ShaderFoamConsumer().bind(builder, com.toin.piratesableseas.ocean.FoamSettings.DEFAULT,
                    0, 1, 0, 8, 0.05, 0, 0);
            for (int i = 0; i < 4; i++) consumer.addVertex(i & 1, 0, i >> 1)
                    .setColor(255, 255, 255, 200).setUv(0, 0).setLight(0x400020);
            try (var mesh = builder.buildOrThrow()) {
                if (mesh.drawState().vertexCount() != 4) throw new AssertionError("Incomplete native foam quad");
            }
        }
        java.awt.image.BufferedImage image;
        try (var stream = SdvMarineGlCheck.class.getResourceAsStream("/assets/sableseas/textures/ocean/foam.png")) {
            image = javax.imageio.ImageIO.read(stream);
        }
        var pixels = BufferUtils.createByteBuffer(image.getWidth() * image.getHeight() * 4).order(ByteOrder.nativeOrder());
        for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
            pixels.putInt(ShaderFoamMath.texturePixel(image.getRGB(x, y) >> 16 & 255, 2.25));
        }
        pixels.flip(); int texture = texture(0, image.getWidth(), image.getHeight(), pixels);
        int levels = 31 - Integer.numberOfLeadingZeros(Math.max(image.getWidth(), image.getHeight()));
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, levels);
        glGenerateMipmap(GL_TEXTURE_2D);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR);
        var mip = BufferUtils.createByteBuffer(4);
        glGetTexImage(GL_TEXTURE_2D, levels, GL_RGBA, GL_UNSIGNED_BYTE, mip);
        if ((mip.get(0) & 255) != 255 || (mip.get(3) & 255) == 0 || (mip.get(3) & 255) == 255)
            throw new AssertionError("Foam mip lost white albedo or lace coverage");
        if (glGetError() != GL_NO_ERROR) throw new AssertionError("Foam GL error");
        glDeleteTextures(texture);
        System.out.println("PASS native foam vertex layout and real texture mip chain");
    }

    private static int texture(int unit, int width, int height, ByteBuffer data) {
        glActiveTexture(GL_TEXTURE0 + unit);
        int id = glGenTextures(); glBindTexture(GL_TEXTURE_2D, id);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        return id;
    }

    private static void maskChecks() throws Exception {
        int actualFallback = program(resource("/assets/sableseas/shaders/core/marine_view.vsh"),
                resource("/assets/sableseas/shaders/core/marine_view.fsh"));
        glDeleteProgram(actualFallback);
        int fallback = program("#version 150\nout vec2 screenUv; void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);screenUv=p;gl_Position=vec4(p*2-1,0,1);}",
                resource("/assets/sableseas/shaders/core/marine_view.fsh"));
        String helper;
        try (var stream = SdvMarineGlCheck.class.getResourceAsStream("/assets/sableseas/shaders/compat/sdv_marine.glsl")) {
            helper = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        int p = program("#version 330 core\nvoid main(){ vec2 v=vec2((gl_VertexID<<1)&2, gl_VertexID&2); gl_Position=vec4(v*2-1,0,1); }",
                "#version 330 core\n" + helper + "\nuniform vec3 endpoint; uniform vec3 oceanEndpoint; uniform bool earlyPass; out vec4 result; void main(){ vec2 path=earlyPass ? sableseasWaterRay(endpoint, vec3(0), false) : sableseasWaterRay(endpoint, oceanEndpoint); result=vec4(path.x>0.001 ? 1:0, path, 1); }");
        int vao = glGenVertexArrays(); glBindVertexArray(vao);
        int fbo = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        int target = glGenTextures(); glBindTexture(GL_TEXTURE_2D, target);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 1, 1, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target, 0);
        if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw new AssertionError("FBO incomplete");
        ByteBuffer boxes = BufferUtils.createByteBuffer(256 * 4).order(ByteOrder.nativeOrder());
        boxes.putInt(0xff000000).putInt(0xff000000).putInt(0xffffffff).putInt(0xffffffff).position(0);
        // A glass pane on the front boundary of the dry test hull.
        boxes.position(16);
        boxes.putInt(MarineViewMath.pack(0, 0, 0, true)).putInt(MarineViewMath.pack(0, 0, 0, false));
        int paneDepth = MarineViewMath.encode(0.125, 4);
        boxes.putInt(MarineViewMath.pack(65535, 65535, paneDepth, true))
                .putInt(MarineViewMath.pack(65535, 65535, paneDepth, false)).position(0);
        int b = texture(0, 256, 1, boxes);
        ByteBuffer waves = BufferUtils.createByteBuffer(33 * 66 * 4).order(ByteOrder.nativeOrder());
        int height = MarineViewMath.encode(64, 128);
        for (int i = 0; i < 33 * 66; i++) waves.putInt(0xffff0000 | (height & 255) << 8 | height >> 8);
        waves.flip(); int w = texture(1, 33, 66, waves);
        int depth = texture(3, 1, 1, BufferUtils.createByteBuffer(4).putInt(0xff808080).flip());
        int oceanDepth = texture(4, 1, 1, BufferUtils.createByteBuffer(4).putInt(0xff808080).flip());
        glUseProgram(p); glViewport(0, 0, 1, 1);
        glUniform1i(glGetUniformLocation(p, "sableseasHullBoxes"), 0);
        glUniform1i(glGetUniformLocation(p, "sableseasWaveField"), 1);
        glUniform1i(glGetUniformLocation(p, "depthtex1"), 3);
        glUniform1i(glGetUniformLocation(p, "sableseasOceanDepth"), 4);
        glUniform1i(glGetUniformLocation(p, "sableseasBoxCount"), 1);
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 1);
        glUniform3f(glGetUniformLocation(p, "sableseasHullSize"), 4, 4, 4);
        glUniform3f(glGetUniformLocation(p, "sableseasHullCamera"), 2, 2, 2);
        glUniform2f(glGetUniformLocation(p, "sableseasGridOrigin"), -64, -64);
        glUniformMatrix4fv(glGetUniformLocation(p, "sableseasToHull"), false,
                new org.joml.Matrix4f().get(BufferUtils.createFloatBuffer(16)));
        glUniform4f(glGetUniformLocation(p, "sableseasMarine"), 1, 63, 0, 61);
        ray(p, 0, 0, -20, true, "exterior submerged ray");
        ray(p, 0, 0, -1, false, "dry wall/hand ray");
        ray(p, 0, 20, 0, false, "above-water window ray");
        glUniform4f(glGetUniformLocation(p, "sableseasMarine"), 1, 63, 0, 65);
        ray(p, 0, -10, -20, true, "camera above sea looking into water through aperture");
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 0);
        ray(p, 0, -10, -20, false, "same seabed ray through open hole has no marine effect");
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 1);
        ray(p, 20, -10, 0, false, "seabed ray missing glass has no marine effect");
        ray(p, 0, -2, -20, false, "camera above sea viewing wave surface");
        ray(p, 0, 10, -20, false, "camera above sea viewing air");
        // Same camera and glass: high crests cover the horizontal seabed view.
        waveField(w, waves, MarineViewMath.encode(68, 128)); // sea 63 + crest 4
        ray(p, 0, 0, -20, true, "below crest through glass with camera above mean sea");
        ray(p, 0, 1, -20, true, "upward seabed ray under high crest");
        oceanPixel(oceanDepth, 64);
        glUniform3f(glGetUniformLocation(p, "oceanEndpoint"), 0, 2, -8);
        ray(p, 0, 1, -20, true, "transparent underside preserves underwater seabed view");
        glUniform3f(glGetUniformLocation(p, "oceanEndpoint"), 0, 2, -4);
        ray(p, 0, 0, -20, true, "horizontal underwater ray is not rejected by mesh depth");
        glUniform3f(glGetUniformLocation(p, "oceanEndpoint"), 0, -2, -8);
        waveField(w, waves, height);
        ray(p, 0, -10, -20, false, "wave top approached from air stays unchanged");
        waveField(w, waves, MarineViewMath.encode(68, 128));
        oceanPixel(oceanDepth, 128);
        ray(p, 0, 0, -20, true, "adjacent seabed pixel keeps marine optics");
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 0);
        ray(p, 0, 0, -20, false, "high crest through open hole stays excluded");
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 1);
        waveField(w, waves, height);
        ray(p, 0, 0, -20, false, "crest recedes above horizontal view");
        glUniform4f(glGetUniformLocation(p, "sableseasMarine"), 1, 63, 0, 61);
        oceanPixel(oceanDepth, 0); // Stale depth must never influence deferred.
        glUniform3f(glGetUniformLocation(p, "oceanEndpoint"), 0, 10, -1);
        glUniform1i(glGetUniformLocation(p, "earlyPass"), 1);
        ray(p, 0, 0, -20, true, "deferred underwater window ignores stale ocean depth");
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 0);
        ray(p, 0, 0, -20, false, "deferred preserves open aperture");
        glUniform1i(glGetUniformLocation(p, "sableseasGlassCount"), 1);
        glUniform1i(glGetUniformLocation(p, "earlyPass"), 0);
        oceanPixel(oceanDepth, 255);
        glActiveTexture(GL_TEXTURE3); glBindTexture(GL_TEXTURE_2D, depth);
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,1,1,GL_RGBA,GL_UNSIGNED_BYTE,
                BufferUtils.createByteBuffer(4).putInt(0xffffffff).flip());
        ray(p, 0, 0, -20, true, "submerged sky through glass retains native marine optics");
        ray(p, 0, 20, 0, false, "above-water sky stays unchanged");
        glActiveTexture(GL_TEXTURE3); glBindTexture(GL_TEXTURE_2D, depth);
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,1,1,GL_RGBA,GL_UNSIGNED_BYTE,
                BufferUtils.createByteBuffer(4).putInt(0xff808080).flip());
        oceanPixel(oceanDepth, 128);
        glUniform4f(glGetUniformLocation(p, "sableseasMarine"), 0, 63, 0, 61);
        ray(p, 0, 0, -20, false, "disabled path");
        glUniform4f(glGetUniformLocation(p, "sableseasMarine"), 1, 63, 0, 61);
        waves.clear();
        for (int i = 0; i < 33 * 66; i++) waves.putInt(0xff000000 | (height & 255) << 8 | height >> 8);
        waves.flip(); glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, w);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, waves);
        ray(p, 0, 0, -20, false, "non-ocean column");
        // Restore the ocean field and exercise the standalone fallback on the same driver.
        waves.clear();
        for (int i = 0; i < 33 * 66; i++) waves.putInt(0xffff0000 | (height & 255) << 8 | height >> 8);
        waves.flip(); glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, waves);
        int color = texture(2, 1, 1, BufferUtils.createByteBuffer(4).putInt(0xff808080).flip());
        glUseProgram(fallback);
        glUniform1i(glGetUniformLocation(fallback, "SceneColor"), 2);
        glUniform1i(glGetUniformLocation(fallback, "SceneDepth"), 3);
        glUniform1i(glGetUniformLocation(fallback, "OceanDepth"), 4);
        glUniform1i(glGetUniformLocation(fallback, "HullBoxes"), 0);
        glUniform1i(glGetUniformLocation(fallback, "WaveField"), 1);
        glUniform1i(glGetUniformLocation(fallback, "BoxCount"), 1);
        glUniform1i(glGetUniformLocation(fallback, "GlassCount"), 1);
        glUniform3f(glGetUniformLocation(fallback, "HullSize"), 4, 4, 4);
        glUniform3f(glGetUniformLocation(fallback, "HullCamera"), 2, 2, 2);
        glUniform3f(glGetUniformLocation(fallback, "CameraPosition"), 0, 65, 0);
        glUniform3f(glGetUniformLocation(fallback, "WaterColor"), 0.02f, 0.12f, 0.22f);
        glUniform2f(glGetUniformLocation(fallback, "GridOrigin"), -64, -64);
        glUniform1f(glGetUniformLocation(fallback, "SeaLevel"), 63);
        glUniform1f(glGetUniformLocation(fallback, "ViewDepth"), 1);
        glUniformMatrix4fv(glGetUniformLocation(fallback, "ToHull"), false,
                new org.joml.Matrix4f().get(BufferUtils.createFloatBuffer(16)));
        fallbackRay(fallback, -10, true);
        glUniform1i(glGetUniformLocation(fallback, "GlassCount"), 0);
        fallbackRay(fallback, -10, false);
        glUniform1i(glGetUniformLocation(fallback, "GlassCount"), 1);
        fallbackRay(fallback, -2, false);
        fallbackRay(fallback, 10, false);
        waveField(w, waves, MarineViewMath.encode(68, 128));
        fallbackRay(fallback, 0, true);
        fallbackRay(fallback, 1, true);
        oceanPixel(oceanDepth, 64);
        fallbackRay(fallback, 0, true); // Transparent underside must not suppress seabed optics.
        oceanPixel(oceanDepth, 128);
        fallbackRay(fallback, 0, true);
        glUniform1i(glGetUniformLocation(fallback, "GlassCount"), 0);
        fallbackRay(fallback, 0, false);
        glUniform1i(glGetUniformLocation(fallback, "GlassCount"), 1);
        waveField(w, waves, height);
        fallbackRay(fallback, 0, false);
        glDeleteTextures(oceanDepth);
        glDeleteTextures(color); glDeleteTextures(depth); glDeleteProgram(fallback);
        if (glGetError() != GL_NO_ERROR) throw new AssertionError("OpenGL error");
        glDeleteTextures(b); glDeleteTextures(w); glDeleteTextures(target);
        glDeleteFramebuffers(fbo); glDeleteVertexArrays(vao); glDeleteProgram(p);
    }

    private static void waveField(int texture, ByteBuffer waves, int height) {
        waves.clear();
        for (int i = 0; i < 33 * 66; i++) waves.putInt(0xffff0000 | (height & 255) << 8 | height >> 8);
        waves.flip(); glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, texture);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 33, 66, GL_RGBA, GL_UNSIGNED_BYTE, waves);
    }

    private static void oceanPixel(int texture, int depth) {
        glActiveTexture(GL_TEXTURE4); glBindTexture(GL_TEXTURE_2D, texture);
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE,
                BufferUtils.createByteBuffer(4).putInt(0xff000000 | depth << 16 | depth << 8 | depth).flip());
    }

    private static void fallbackRay(int program, float y, boolean wet) {
        glUniformMatrix4fv(glGetUniformLocation(program, "InverseView"), false,
                new org.joml.Matrix4f().translation(0, y, -20).get(BufferUtils.createFloatBuffer(16)));
        glDrawArrays(GL_TRIANGLES, 0, 3);
        var pixel = BufferUtils.createFloatBuffer(4);
        glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, pixel);
        boolean affected = Math.abs(pixel.get(0) - 128f / 255f) > 0.01;
        if (affected != wet) throw new AssertionError("Fallback above-sea ray y=" + y + " red=" + pixel.get(0));
        System.out.println("PASS fallback above-sea ray y=" + y);
    }

    private static void ray(int program, float x, float y, float z, boolean wet, String name) {
        glUniform3f(glGetUniformLocation(program, "endpoint"), x, y, z);
        glDrawArrays(GL_TRIANGLES, 0, 3);
        var pixel = BufferUtils.createFloatBuffer(4);
        glReadPixels(0, 0, 1, 1, GL_RGBA, GL_FLOAT, pixel);
        if ((pixel.get(0) > 0.5f) != wet || !Float.isFinite(pixel.get(1))) throw new AssertionError(name + "=" + pixel.get(0));
        System.out.println("PASS mask " + name);
    }
}
