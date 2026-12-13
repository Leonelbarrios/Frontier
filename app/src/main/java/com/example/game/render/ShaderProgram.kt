package com.example.game.render

import android.opengl.GLES20

/**
 * OpenGL ES 2.0 stylized PBR-lite shader program:
 * - Compact 256x256 procedural 4x4 material atlas sampling via vertex UVs
 * - Directional sun diffuse + Blinn-Phong/GGX-lite specular modulated by roughness & metallic
 * - Hemisphere sky/ground ambient + vertex ambient occlusion
 * - Subtle Fresnel rim lighting for crisp low-poly silhouette separation
 * - Atmospheric distance fog + unlit sky/emissive mode for sky domes, tracers, and fireballs
 */
class ShaderProgram {
    var programId: Int = 0
        private set

    var aPosition = -1
    var aNormal = -1
    var aColor = -1
    var aMaterial = -1 // x = roughness (0..1), y = metallic (0..1), z = ao/emissive (>1 = emissive boost)
    var aTexCoord = -1

    var uMvpMatrix = -1
    var uModelMatrix = -1
    var uSunDir = -1
    var uSunColor = -1
    var uSkyAmbient = -1
    var uGroundAmbient = -1
    var uFogColor = -1
    var uFogRange = -1
    var uCameraPos = -1
    var uTintColor = -1
    var uWeatherFactor = -1
    var uRimStrength = -1
    var uUnlitMode = -1
    var uAtlasTex = -1
    var uUseTexAtlas = -1

    private val vertexShaderCode = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        attribute vec3 aMaterial;
        attribute vec2 aTexCoord;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec3 vMaterial;
        varying vec2 vTexCoord;

        void main() {
            vec4 world = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = world.xyz;
            vec3 rawN = mat3(uModelMatrix) * aNormal;
            float nLen = length(rawN);
            vNormal = nLen > 0.0001 ? rawN / nLen : vec3(0.0, 1.0, 0.0);
            vColor = aColor;
            vMaterial = aMaterial;
            vTexCoord = aTexCoord;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyAmbient;
        uniform vec3 uGroundAmbient;
        uniform vec3 uFogColor;
        uniform vec2 uFogRange;
        uniform vec3 uCameraPos;
        uniform vec4 uTintColor;
        uniform float uWeatherFactor;
        uniform float uRimStrength;
        uniform float uUnlitMode;
        uniform sampler2D uAtlasTex;
        uniform float uUseTexAtlas;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec3 vMaterial;
        varying vec2 vTexCoord;

        float hash31(vec3 p) {
            p = fract(p * 0.1031);
            p += dot(p, p.yzx + 33.33);
            return fract((p.x + p.y) * p.z);
        }

        void main() {
            if (uUnlitMode > 0.5) {
                vec3 unlitCol = clamp(vColor * uTintColor.rgb, 0.0, 1.0);
                gl_FragColor = vec4(unlitCol, uTintColor.a);
                return;
            }

            vec3 n = length(vNormal) > 0.0001 ? normalize(vNormal) : vec3(0.0, 1.0, 0.0);
            vec3 sunD = normalize(uSunDir);
            vec3 toCam = uCameraPos - vWorldPos;
            vec3 viewD = length(toCam) > 0.0001 ? normalize(toCam) : vec3(0.0, 0.0, 1.0);

            float roughness = clamp(vMaterial.x, 0.08, 1.0);
            float metallic = clamp(vMaterial.y, 0.0, 1.0);
            float ao = clamp(vMaterial.z, 0.25, 1.0);
            float emissive = max(vMaterial.z - 1.0, 0.0);

            vec3 texSample = uUseTexAtlas > 0.5
                ? mix(vec3(1.0), texture2D(uAtlasTex, vTexCoord).rgb * 1.06, 0.72)
                : vec3(1.0);

            // Soft wrap sun diffuse for crisp low-poly shading
            float ndlRaw = dot(n, sunD);
            float sunDiff = clamp((ndlRaw + 0.16) / 1.16, 0.0, 1.0);
            sunDiff = sunDiff * (0.45 + 0.55 * max(ndlRaw, 0.0));

            // Hemisphere ambient with baked vertex AO
            float hemi = n.y * 0.5 + 0.5;
            vec3 ambient = mix(uGroundAmbient, uSkyAmbient, hemi) * (0.68 * ao);

            // Subtle localized wear grit
            float grit = (hash31(floor(vWorldPos * 3.8)) - 0.5) * 0.055 * uWeatherFactor;
            vec3 albedo = clamp(vColor * uTintColor.rgb * texSample + grit, 0.0, 1.0);

            // Stylized PBR-lite Blinn-Phong specular highlight (clamp pow base > 0 to avoid Mali/Adreno NaN)
            vec3 halfRaw = sunD + viewD;
            vec3 halfVec = length(halfRaw) > 0.0001 ? normalize(halfRaw) : n;
            float shininess = mix(96.0, 6.0, roughness);
            float specBase = max(dot(n, halfVec), 0.001);
            float specPow = pow(specBase, shininess);
            float specWeight = mix(0.06, 0.85, metallic) * (1.0 - roughness * 0.72);
            vec3 specTint = mix(vec3(1.0), albedo, metallic * 0.65);
            vec3 specular = uSunColor * specPow * specWeight * specTint * max(ndlRaw + 0.1, 0.0);

            // Subtle Fresnel rim highlight to separate silhouettes cleanly
            float fresnelBase = max(1.0 - max(dot(n, viewD), 0.0), 0.001);
            float fresnel = pow(fresnelBase, 3.2);
            vec3 rim = uSkyAmbient * fresnel * uRimStrength * (0.45 + 0.55 * (1.0 - roughness));

            vec3 diffuseTerm = albedo * (1.0 - metallic * 0.35) * (ambient + uSunColor * sunDiff * 0.88);
            vec3 litColor = diffuseTerm + specular + rim + albedo * emissive;

            float dist = distance(vWorldPos, uCameraPos);
            float fogFactor = clamp((dist - uFogRange.x) / max(uFogRange.y - uFogRange.x, 1.0), 0.0, 1.0);
            vec3 finalColor = mix(litColor, uFogColor, fogFactor * fogFactor * 0.92 + fogFactor * 0.08);
            gl_FragColor = vec4(clamp(finalColor, 0.0, 1.0), uTintColor.a);
        }
    """.trimIndent()

    fun compile() {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexShaderCode)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShaderCode)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            android.util.Log.e("FrontlineShader", "Program link failed: ${GLES20.glGetProgramInfoLog(programId)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
        aMaterial = GLES20.glGetAttribLocation(programId, "aMaterial")
        aTexCoord = GLES20.glGetAttribLocation(programId, "aTexCoord")

        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(programId, "uSunColor")
        uSkyAmbient = GLES20.glGetUniformLocation(programId, "uSkyAmbient")
        uGroundAmbient = GLES20.glGetUniformLocation(programId, "uGroundAmbient")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogRange = GLES20.glGetUniformLocation(programId, "uFogRange")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uTintColor = GLES20.glGetUniformLocation(programId, "uTintColor")
        uWeatherFactor = GLES20.glGetUniformLocation(programId, "uWeatherFactor")
        uRimStrength = GLES20.glGetUniformLocation(programId, "uRimStrength")
        uUnlitMode = GLES20.glGetUniformLocation(programId, "uUnlitMode")
        uAtlasTex = GLES20.glGetUniformLocation(programId, "uAtlasTex")
        uUseTexAtlas = GLES20.glGetUniformLocation(programId, "uUseTexAtlas")
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compileStatus = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
        if (compileStatus[0] == 0) {
            android.util.Log.e("FrontlineShader", "Shader ($type) compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
