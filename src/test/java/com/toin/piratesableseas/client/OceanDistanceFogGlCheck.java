package com.toin.piratesableseas.client;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;

/** Standalone driver regression for the actual horizon shader, not an in-game test. */
public final class OceanDistanceFogGlCheck {
    private static String resource(String name) throws Exception {
        try (var stream = OceanDistanceFogGlCheck.class.getResourceAsStream("/assets/sableseas/shaders/core/" + name)) {
            return new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static int shader(int type, String source) {
        int id = glCreateShader(type);
        glShaderSource(id, source);
        glCompileShader(id);
        if (glGetShaderi(id, GL_COMPILE_STATUS) == 0) throw new AssertionError(glGetShaderInfoLog(id));
        return id;
    }

    public static void main(String[] args) throws Exception {
        if (!glfwInit()) throw new AssertionError("GLFW unavailable");
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        long window = glfwCreateWindow(16, 16, "Ocean horizon regression", 0, 0);
        if (window == 0) throw new AssertionError("OpenGL context unavailable");
        try {
            glfwMakeContextCurrent(window);
            GL.createCapabilities();
            int v = shader(GL_VERTEX_SHADER, resource("ocean_horizon.vsh"));
            int f = shader(GL_FRAGMENT_SHADER, resource("ocean_horizon.fsh"));
            int program = glCreateProgram();
            glAttachShader(program, v); glAttachShader(program, f); glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) == 0) throw new AssertionError(glGetProgramInfoLog(program));
            glDeleteShader(v); glDeleteShader(f);
            int vao = glGenVertexArrays(), buffer = glGenBuffers(), texture = glGenTextures(), fbo = glGenFramebuffers();
            glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, buffer);
            glBufferData(GL_ARRAY_BUFFER, new float[]{-1,-1,0, 1,-1,0, 1,1,0, -1,-1,0, 1,1,0, -1,1,0}, GL_STATIC_DRAW);
            int position = glGetAttribLocation(program, "Position");
            glVertexAttribPointer(position, 3, GL_FLOAT, false, 12, 0L); glEnableVertexAttribArray(position);
            glBindTexture(GL_TEXTURE_2D, texture);
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, 1, 1, 0, GL_RGBA, GL_FLOAT, (ByteBuffer) null);
            glBindFramebuffer(GL_FRAMEBUFFER, fbo);
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0);
            if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) throw new AssertionError("Incomplete target");
            glViewport(0, 0, 1, 1); glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST);
            glUseProgram(program);
            glUniform3f(glGetUniformLocation(program, "HazeColour"), 0.2f, 0.4f, 0.6f);
            FloatBuffer matrix = BufferUtils.createFloatBuffer(16), pixel = BufferUtils.createFloatBuffer(4);
            // x/y/z = ray direction; expected alpha -1 means the sky must remain untouched.
            float[][] cases = {{1,1,0,128,100,-1}, {1,0,0,128,100,-1},
                    {0,-1,0,128,100,0}, {1,-1,0,128,100,1},
                    {1,-1,0,256,100,0.03729017f}, {1,-1,0,32,100,1},
                    {1,-0.00001f,0,128,100,1}, {1,-1,0,128,10000,1}};
            for (float[] c : cases) {
                glClearColor(0.9f,0.1f,0.3f,0.7f); glClear(GL_COLOR_BUFFER_BIT);
                matrix.clear(); new Matrix4f().zero().m30(c[0]).m31(c[1]).m32(c[2]).m33(1).get(matrix);
                glUniformMatrix4fv(glGetUniformLocation(program, "InverseView"), false, matrix);
                glUniform1f(glGetUniformLocation(program, "Radius"), c[3]);
                glUniform1f(glGetUniformLocation(program, "Height"), c[4]);
                glDrawArrays(GL_TRIANGLES, 0, 6);
                pixel.clear(); glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,pixel);
                if (c[5] < 0) {
                    if (Math.abs(pixel.get(0)-0.9f)>0.0001f) throw new AssertionError("Fog escaped above sea plane");
                } else if (Math.abs(pixel.get(0)-0.2f)>0.0001f || Math.abs(pixel.get(3)-c[5])>0.0001f) {
                    throw new AssertionError("Ray coverage: expected "+c[5]+", got "+pixel.get(3));
                }
            }
            // Compare the actual water fragment shader with the background:
            // after convergence a missing mesh cannot expose a different colour.
            String fog;
            try (var zip = new java.util.zip.ZipFile("build/moddev/artifacts/neoforge-21.1.244-client-extra-aka-minecraft-resources.jar")) {
                fog = new String(zip.getInputStream(zip.getEntry("assets/minecraft/shaders/include/fog.glsl")).readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                fog = fog.replaceAll("(?m)^#version[^\\r\\n]*", "");
            }
            String waterVertex = "#version 150\nin vec3 Position; uniform float SampleDistance; out float vertexDistance; out float oceanDistance; out vec4 vertexColor; out vec2 texCoord0;"
                    + "void main(){ gl_Position=vec4(Position,1); vertexDistance=SampleDistance; oceanDistance=SampleDistance; vertexColor=vec4(.6,.7,.8,.5); texCoord0=vec2(.5); }";
            int wv = shader(GL_VERTEX_SHADER, waterVertex);
            int wf = shader(GL_FRAGMENT_SHADER, resource("ocean_translucent.fsh").replace("#moj_import <fog.glsl>", fog));
            int water = glCreateProgram(); glAttachShader(water,wv); glAttachShader(water,wf); glBindAttribLocation(water,position,"Position"); glLinkProgram(water);
            if (glGetProgrami(water,GL_LINK_STATUS)==0) throw new AssertionError(glGetProgramInfoLog(water));
            glDeleteShader(wv); glDeleteShader(wf);
            int white = glGenTextures(); glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D,white);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,1,1,0,GL_RGBA,GL_FLOAT,new float[]{1,1,1,1});
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST); glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
            glUseProgram(water);
            glUniform1i(glGetUniformLocation(water,"Sampler0"),0);
            glUniform4f(glGetUniformLocation(water,"ColorModulator"),1,1,1,1);
            glUniform1f(glGetUniformLocation(water,"OceanFogRadius"),128);
            glUniform1f(glGetUniformLocation(water,"OceanHorizonEnd"),96);
            glUniform3f(glGetUniformLocation(water,"OceanFogColour"),.03f,.07f,.18f);
            glUniform3f(glGetUniformLocation(water,"OceanAirColour"),.7f,.8f,1);
            glUniform1f(glGetUniformLocation(water,"FogStart"),0); glUniform1f(glGetUniformLocation(water,"FogEnd"),1);
            glUniform4f(glGetUniformLocation(water,"FogColor"),1,0,0,1);
            for (float distance : new float[]{96,112,128,256,512}) {
                glUseProgram(program);
                matrix.clear(); new Matrix4f().zero().m30(distance/100).m31(-1).m33(1).get(matrix);
                glUniformMatrix4fv(glGetUniformLocation(program,"InverseView"),false,matrix);
                glUniform1f(glGetUniformLocation(program,"Radius"),128); glUniform1f(glGetUniformLocation(program,"Height"),100);
                glUniform3f(glGetUniformLocation(program,"HazeColour"),.7f,.8f,1);
                glDrawArrays(GL_TRIANGLES,0,6);
                pixel.clear(); glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,pixel);
                float[] background = {pixel.get(0),pixel.get(1),pixel.get(2),pixel.get(3)};
                glUseProgram(water); glUniform1f(glGetUniformLocation(water,"SampleDistance"),distance);
                glDrawArrays(GL_TRIANGLES,0,6);
                pixel.clear(); glReadPixels(0,0,1,1,GL_RGBA,GL_FLOAT,pixel);
                for (int channel=0;channel<4;channel++) if (Math.abs(background[channel]-pixel.get(channel))>.0001f)
                    throw new AssertionError("Mesh/background mismatch at "+distance+", channel "+channel);
            }
            glDeleteProgram(water); glDeleteTextures(white);
            glDeleteProgram(program); glDeleteFramebuffers(fbo); glDeleteTextures(texture);
            glDeleteBuffers(buffer); glDeleteVertexArrays(vao);
            System.out.println("PASS actual ocean shaders: 8 sky/foreground/distance/altitude cases + 5 mesh/background colour matches; " + glGetString(GL_RENDERER));
        } finally { glfwDestroyWindow(window); glfwTerminate(); }
    }
}
