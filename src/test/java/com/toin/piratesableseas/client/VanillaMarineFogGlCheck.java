package com.toin.piratesableseas.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;

/** Actual vanilla compositor pixel checks; does not launch Minecraft. */
public final class VanillaMarineFogGlCheck {
    private static int texture(int unit, int width, int height, ByteBuffer data) {
        int id = glGenTextures(); glActiveTexture(GL_TEXTURE0 + unit); glBindTexture(GL_TEXTURE_2D, id);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, width, height, 0, GL_RGBA, GL_UNSIGNED_BYTE, data);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        return id;
    }
    private static ByteBuffer pixel(int rgba) {
        return BufferUtils.createByteBuffer(4).order(ByteOrder.nativeOrder()).putInt(rgba).flip();
    }
    public static void main(String[] args) throws Exception {
        if (!glfwInit()) throw new AssertionError("GLFW unavailable");
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3); glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        long window = glfwCreateWindow(16, 16, "Vanilla marine fog verification", 0, 0);
        if (window == 0) throw new AssertionError("OpenGL unavailable");
        try {
            glfwMakeContextCurrent(window); GL.createCapabilities();
            // Reuse the existing test compiler without editing the M8 harness.
            var compiler = SdvMarineGlCheck.class.getDeclaredMethod("program", String.class, String.class);
            compiler.setAccessible(true);
            String fragment;
            try (var stream = VanillaMarineFogGlCheck.class.getResourceAsStream("/assets/sableseas/shaders/core/marine_view.fsh")) {
                fragment = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            var parser = Class.forName("io.github.ocelot.glslprocessor.api.GlslParser");
            var tree = parser.getMethod("preprocessParse", String.class, java.util.Map.class).invoke(null, fragment, new java.util.HashMap<>());
            String roundTrip = (String) tree.getClass().getMethod("toSourceString").invoke(tree);
            java.nio.file.Files.createDirectories(java.nio.file.Path.of("build/qa/m7"));
            java.nio.file.Files.writeString(java.nio.file.Path.of("build/qa/m7/marine_view-veil.fsh"), roundTrip);
            int veilProgram = (int) compiler.invoke(null,
                    "#version 150\nout vec2 screenUv; void main(){vec2 p=vec2((gl_VertexID<<1)&2,gl_VertexID&2);screenUv=p;gl_Position=vec4(p*2-1,0,1);}", roundTrip);
            int program = veilProgram;
            int vao = glGenVertexArrays(); glBindVertexArray(vao);
            int fbo = glGenFramebuffers(), target = glGenTextures();
            glBindFramebuffer(GL_FRAMEBUFFER, fbo); glBindTexture(GL_TEXTURE_2D, target);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 1, 1, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, target, 0);
            if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw new AssertionError("FBO incomplete");
            ByteBuffer boxes = BufferUtils.createByteBuffer(1024).order(ByteOrder.nativeOrder());
            boxes.putInt(0xff000000).putInt(0xff000000).putInt(0xffffffff).putInt(0xffffffff);
            int pane = MarineViewMath.encode(0.125, 4);
            boxes.putInt(MarineViewMath.pack(0,0,0,true)).putInt(MarineViewMath.pack(0,0,0,false));
            boxes.putInt(MarineViewMath.pack(65535,65535,pane,true)).putInt(MarineViewMath.pack(65535,65535,pane,false)).position(0);
            int b = texture(0,256,1,boxes);
            ByteBuffer waves = BufferUtils.createByteBuffer(33*66*4).order(ByteOrder.nativeOrder());
            int height = MarineViewMath.encode(64,128);
            for (int i=0;i<33*66;i++) waves.putInt(0xffff0000 | (height & 255)<<8 | height>>8);
            int w = texture(1,33,66,waves.flip()), c = texture(2,1,1,pixel(0xff808080));
            int d = texture(3,1,1,pixel(0xff808080)), o = texture(4,1,1,pixel(0xff808080));
            glUseProgram(program); glViewport(0,0,1,1); glDisable(GL_BLEND);
            for (int i=0;i<5;i++) glUniform1i(glGetUniformLocation(program,new String[]{"HullBoxes","WaveField","SceneColor","SceneDepth","OceanDepth"}[i]),i);
            glUniform1i(glGetUniformLocation(program,"BoxCount"),1); glUniform1i(glGetUniformLocation(program,"GlassCount"),1);
            glUniform3f(glGetUniformLocation(program,"HullSize"),4,4,4); glUniform3f(glGetUniformLocation(program,"HullCamera"),2,2,2);
            glUniform3f(glGetUniformLocation(program,"CameraPosition"),0,61,0);
            glUniform3f(glGetUniformLocation(program,"WaterColor"),.02f,.12f,.22f);
            glUniform2f(glGetUniformLocation(program,"GridOrigin"),-64,-128);
            glUniform1f(glGetUniformLocation(program,"SeaLevel"),63); glUniform1f(glGetUniformLocation(program,"ViewDepth"),1);
            glUniformMatrix4fv(glGetUniformLocation(program,"ToHull"),false,new Matrix4f().get(BufferUtils.createFloatBuffer(16)));
            float previousError = Float.MAX_VALUE;
            for (float distance : new float[]{4,12,24,48,96}) {
                float[] result = draw(program,distance);
                float error = Math.abs(result[0]-.038f)+Math.abs(result[1]-.21f)+Math.abs(result[2]-.364f);
                if (error >= previousError) throw new AssertionError("Fog did not converge with water distance: "+distance);
                previousError = error;
                if (distance==96 && error>.01) throw new AssertionError("Far colour differs from submerged-camera fog");
            }
            assertUnchanged(draw(program,1),"room wall");
            glUniform1i(glGetUniformLocation(program,"GlassCount"),0); assertUnchanged(draw(program,24),"open aperture");
            glUniform1i(glGetUniformLocation(program,"GlassCount"),1);
            glUniform3f(glGetUniformLocation(program,"CameraPosition"),0,65,0); assertUnchanged(draw(program,24),"air above sea");
            glUniform3f(glGetUniformLocation(program,"CameraPosition"),0,61,0);
            for (int id : new int[]{d,o}) { glActiveTexture(id==d?GL_TEXTURE3:GL_TEXTURE4); glBindTexture(GL_TEXTURE_2D,id); glTexSubImage2D(GL_TEXTURE_2D,0,0,0,1,1,GL_RGBA,GL_UNSIGNED_BYTE,pixel(0xffffffff)); }
            float[] sky = draw(program,96);
            if (Math.abs(sky[1]-.21f)>.01) throw new AssertionError("Submerged sky beyond scenery remains unfogged");
            if (glGetError()!=GL_NO_ERROR) throw new AssertionError("OpenGL error");
            for (int id : new int[]{b,w,c,d,o,target}) glDeleteTextures(id);
            glDeleteFramebuffers(fbo); glDeleteVertexArrays(vao); glDeleteProgram(program);
            System.out.println("PASS Veil-rewritten vanilla marine fog: 5 distance colours, dry wall, open aperture, above-water air and submerged sky");
        } finally { glfwDestroyWindow(window); glfwTerminate(); }
    }
    private static float[] draw(int program,float distance) {
        glUniformMatrix4fv(glGetUniformLocation(program,"InverseView"),false,new Matrix4f().translation(0,0,-distance).get(BufferUtils.createFloatBuffer(16)));
        glDrawArrays(GL_TRIANGLES,0,3);
        var value=BufferUtils.createFloatBuffer(4); glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,value);
        return new float[]{value.get(0),value.get(1),value.get(2),value.get(3)};
    }
    private static void assertUnchanged(float[] value,String name) {
        for (int i=0;i<3;i++) if (Math.abs(value[i]-128f/255f)>.0001) throw new AssertionError("Tint leaked into "+name);
    }
}
