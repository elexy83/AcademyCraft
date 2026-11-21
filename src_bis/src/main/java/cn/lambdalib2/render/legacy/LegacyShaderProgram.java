package cn.lambdalib2.render.legacy;

import cn.lambdalib2.util.Debug;
import cn.lambdalib2.util.ResourceUtils;
import com.google.common.base.Throwables;
import net.minecraft.util.Identifier;
import org.apache.commons.io.IOUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.opengl.GL11.GL_FALSE;
import static org.lwjgl.opengl.GL20.*;

/**
 * Port of LambdaLib2 LegacyShaderProgram (client only).
 * <p>
 * The original GLSL 1.20 sources (using the fixed function built-ins gl_Vertex, gl_Color, gl_ModelViewProjectionMatrix,
 * gl_FragColor...) are upgraded to GLSL 150 core when linked: built-ins are mapped to attributes bound to the
 * POSITION_TEXTURE_COLOR layout and to the ModelViewMat / ProjMat uniforms fed by the {@link GL11} emulation.
 * Everything else (uniforms, texture units, logic) is the original shader code.
 */
public class LegacyShaderProgram {

    private boolean compiled = false;
    private boolean valid = false;
    private int programID;
    private List<Integer> attachedShaders = new ArrayList<>();

    public LegacyShaderProgram() {
        programID = glCreateProgram();
    }

    public void linkShader(Identifier location, int type) {
        try {
            boolean loaded;
            String str = IOUtils.toString(ResourceUtils.getResourceStream(location), StandardCharsets.UTF_8);
            str = upgradeSource(str, type);
            int shaderID = glCreateShader(type);
            glShaderSource(shaderID, str);
            glCompileShader(shaderID);

            int successful = glGetShaderi(shaderID, GL_COMPILE_STATUS);
            if (successful == GL_FALSE) {
                String log = glGetShaderInfoLog(shaderID, glGetShaderi(shaderID, GL_INFO_LOG_LENGTH));
                Debug.error("Error when linking shader '" + location + "'. code: " + successful + ", Error string: \n" + log);
                loaded = false;
            } else {
                loaded = true;
            }

            if (loaded) {
                attachedShaders.add(shaderID);
                glAttachShader(programID, shaderID);
            }
        } catch (IOException e) {
            Debug.error("Didn't find shader " + location, e);
            Throwables.propagate(e);
        }
    }

    public int getProgramID() {
        return programID;
    }

    public void useProgram() {
        if (compiled && valid) {
            GL20.glUseProgram(programID);
        } else if (!compiled) {
            Debug.error("Trying to use a uncompiled program");
            throw new RuntimeException();
        } // not valid, ignore the shader usage
    }

    public int getUniformLocation(String name) {
        return glGetUniformLocation(getProgramID(), name);
    }

    public void compile() {
        if (compiled) {
            Debug.error("Trying to compile shader " + this + " twice.");
            throw new RuntimeException();
        }

        // Vertex layout of the GL11 emulation (VertexFormats.POSITION_TEXTURE_COLOR)
        glBindAttribLocation(programID, 0, "ac_Position");
        glBindAttribLocation(programID, 1, "ac_UV0");
        glBindAttribLocation(programID, 2, "ac_Color");

        glLinkProgram(programID);
        for (Integer i : attachedShaders)
            glDetachShader(programID, i);
        attachedShaders = null;

        int status = glGetProgrami(programID, GL_LINK_STATUS);
        if (status == GL_FALSE) {
            String log = glGetProgramInfoLog(programID, glGetProgrami(programID, GL_INFO_LOG_LENGTH));
            Debug.error("Error when linking program #" + programID + ". Error code: " + status + ", Error string: ");
            Debug.error(log);
            valid = false;
        } else {
            valid = true;
        }

        compiled = true;
    }

    public boolean isValid() {
        return valid;
    }

    public static Identifier getShader(String name) {
        return Identifier.of("lambdalib2:legacy_shader/" + name);
    }

    /** glAlphaFunc's comparison (func: the GL function, 0 when the alpha test is disabled). */
    static final String ALPHA_TEST_GLSL =
        "bool ac_alphaPass(float a, int func, float ref) {\n" +
        "    if (func == 512) return false;\n" +    // GL_NEVER
        "    if (func == 513) return a < ref;\n" +  // GL_LESS
        "    if (func == 514) return a == ref;\n" + // GL_EQUAL
        "    if (func == 515) return a <= ref;\n" + // GL_LEQUAL
        "    if (func == 516) return a > ref;\n" +  // GL_GREATER
        "    if (func == 517) return a != ref;\n" + // GL_NOTEQUAL
        "    if (func == 518) return a >= ref;\n" + // GL_GEQUAL
        "    return true;\n" +                      // GL_ALWAYS, or no alpha test
        "}\n";

    /**
     * Upgrades a GLSL 1.20 (fixed function) shader to GLSL 150 core.
     */
    public static String upgradeSource(String src, int type) {
        String body = src.replaceAll("(?m)^\\s*#version.*$", "");
        StringBuilder header = new StringBuilder("#version 150\n");
        if (type == GL_VERTEX_SHADER) {
            body = body
                    .replace("gl_ModelViewProjectionMatrix", "(ProjMat * ModelViewMat)")
                    .replace("gl_ModelViewMatrix", "ModelViewMat")
                    .replace("gl_ProjectionMatrix", "ProjMat")
                    .replace("ftransform()", "(ProjMat * ModelViewMat * vec4(ac_Position, 1.0))")
                    .replace("gl_Vertex", "vec4(ac_Position, 1.0)")
                    .replace("gl_MultiTexCoord0", "vec4(ac_UV0, 0.0, 1.0)")
                    .replaceAll("\\bgl_Color\\b", "ac_Color")
                    .replaceAll("\\battribute\\b", "in")
                    .replaceAll("\\bvarying\\b", "out")
                    .replaceAll("\\btexture2D\\s*\\(", "texture(");
            header.append("in vec3 ac_Position;\nin vec2 ac_UV0;\nin vec4 ac_Color;\n")
                  .append("uniform mat4 ModelViewMat;\nuniform mat4 ProjMat;\n");
        } else {
            body = body
                    .replaceAll("\\bgl_FragColor\\b", "ac_FragColor")
                    .replaceAll("gl_FragData\\[0\\]", "ac_FragColor")
                    .replaceAll("\\bvarying\\b", "in")
                    .replaceAll("\\btexture2D\\s*\\(", "texture(");
            // The fixed function alpha test of 1.12 also applied to the fragments of the programs (a per fragment
            // operation after the fragment shader): the program's main runs first, then the test (set by GL11)
            body = body.replaceFirst("\\bvoid\\s+main\\s*\\(\\s*(void)?\\s*\\)", "void ac_programMain()");
            body += "\nuniform int ac_AlphaFunc;\nuniform float ac_AlphaRef;\n" + ALPHA_TEST_GLSL +
                    "void main() {\n    ac_programMain();\n" +
                    "    if (!ac_alphaPass(ac_FragColor.a, ac_AlphaFunc, ac_AlphaRef)) discard;\n}\n";
            header.append("out vec4 ac_FragColor;\n");
        }
        return header + body;
    }

}
