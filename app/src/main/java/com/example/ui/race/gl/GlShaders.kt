package com.example.ui.race.gl

import android.opengl.GLES30
import android.util.Log

/**
 * Compiles and manages OpenGL ES 3.00 shader programs for:
 * 1) PBR Clear-Coat Automotive & Multi-Material Meshes (cars, wheels, traffic, props)
 * 2) Normal-Mapped Asphalt Road with Wet Reflections & Live Headlights
 * 3) Animated Ocean Water with Wave Normals & Sun Glint
 * 4) Atmospheric Sky Dome & Volumetric Sun Corona
 * 5) Textured Soft Particles, Clouds & Lens Flares
 * 6) Post-Processing FBO Pipeline (Bright-Pass Blur Bloom, ACES Color Grading, Vignette, Heat Haze, Radial Nitro Blur, FXAA)
 */
object GlShaderCompiler {
    private const val TAG = "GlShaderCompiler"

    fun buildProgram(vertexSrc: String, fragmentSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES30.glGetProgramInfoLog(program)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}

object RaceShaders {

    // -------------------------------------------------------------------------
    // 1. PBR MULTI-MATERIAL MESH SHADER (Clear-coat paint, glass, chrome, lights)
    // -------------------------------------------------------------------------
    const val PBR_MESH_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in float aMatId;

uniform mat4 uMvp;
uniform mat4 uModel;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out float vMatId;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    vMatId = aMatId;
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

    const val PBR_MESH_FRAG = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in float vMatId;

uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyTop;
uniform vec3 uSkyHorizon;
uniform vec3 uFogColor;
uniform float uFogDensity;

uniform vec3 uBaseColor;
uniform vec3 uRimColor;
uniform float uIsMatte;
uniform float uBrakeBoost;
uniform float uHeadlightOn;
uniform float uEmissiveMult;
uniform float uAlpha;

out vec4 fragColor;

vec3 sampleEnvReflection(vec3 R) {
    float up = clamp(R.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 sky = mix(uSkyHorizon, uSkyTop, pow(clamp(R.y, 0.0, 1.0), 0.7));
    vec3 ground = mix(vec3(0.10, 0.11, 0.13), uSkyHorizon * 0.55, smoothstep(-0.35, 0.02, R.y));
    vec3 env = mix(ground, sky, smoothstep(-0.04, 0.08, R.y));
    float sunSpec = pow(max(dot(R, normalize(uSunDir)), 0.0), 48.0);
    return env + uSunColor * sunSpec * 1.4;
}

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(uSunDir);
    vec3 H = normalize(L + V);
    vec3 R = reflect(-V, N);

    float ndotl = max(dot(N, L), 0.0);
    float ndotv = max(dot(N, V), 0.05);
    float ndoth = max(dot(N, H), 0.0);

    // Hemisphere ambient lighting + subtle ground contact AO
    float skyFactor = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 ambient = mix(vec3(0.11, 0.12, 0.14), uSkyHorizon * 0.65 + uSkyTop * 0.25, skyFactor);
    float contactAo = smoothstep(0.0, 0.35, max(vWorldPos.y, 0.0) + 0.18);
    ambient *= mix(0.68, 1.0, contactAo);

    vec3 envRefl = sampleEnvReflection(R);
    vec3 color = vec3(0.0);
    int matId = int(vMatId + 0.5);

    if (matId == 0) {
        // Glossy Clear-Coat Paint vs Matte Paint
        float fresnel = pow(1.0 - ndotv, 4.2);
        vec3 diffuse = uBaseColor * (ambient * 0.85 + uSunColor * ndotl * 0.92);
        if (uIsMatte > 0.5) {
            float broadSpec = pow(ndoth, 18.0) * 0.14;
            color = diffuse + uSunColor * broadSpec + envRefl * (0.04 + fresnel * 0.10);
        } else {
            float clearCoatSpec = pow(ndoth, 96.0) * 1.15;
            float baseSpec = pow(ndoth, 28.0) * 0.28;
            float reflWeight = mix(0.12, 0.68, fresnel);
            color = diffuse + (uBaseColor * baseSpec + uSunColor * clearCoatSpec) + envRefl * reflWeight;
        }
    } else if (matId == 1) {
        // Black Tinted Glass with crisp sky/horizon Fresnel reflection
        float fresnel = pow(1.0 - ndotv, 3.2);
        vec3 glassBase = vec3(0.03, 0.04, 0.06);
        float spec = pow(ndoth, 140.0) * 1.3;
        color = mix(glassBase, envRefl, 0.25 + fresnel * 0.68) + uSunColor * spec;
    } else if (matId == 2) {
        // Chrome Trim / Alloy Rim Spokes
        float spec = pow(ndoth, 72.0) * 1.2;
        color = uRimColor * (ambient * 0.45 + uSunColor * ndotl * 0.55) + envRefl * 0.72 * uRimColor + uSunColor * spec;
    } else if (matId == 3) {
        // Carbon Fiber / Rubber Tire / Matte Trim
        float spec = pow(ndoth, 20.0) * 0.14;
        vec3 baseDark = vec3(0.09, 0.10, 0.12);
        color = baseDark * (ambient * 0.9 + uSunColor * ndotl * 0.8) + uSunColor * spec;
    } else if (matId == 4) {
        // Headlight Lens (warm-white LED housing)
        float boost = mix(0.75, 2.1, uHeadlightOn);
        color = vec3(1.0, 0.97, 0.88) * boost + envRefl * 0.25;
    } else if (matId == 5) {
        // Taillight & Brake Light Glow
        float boost = mix(0.95, 2.35, uBrakeBoost);
        color = vec3(1.0, 0.14, 0.10) * boost;
    } else {
        // Racing Orange-Red Caliper / 12-o'clock Marker
        color = vec3(1.0, 0.27, 0.09) * (ambient + uSunColor * ndotl * 0.9);
    }

    color *= uEmissiveMult;

    // Distance atmospheric exponential fog
    float dist = length(uCamPos - vWorldPos);
    float fogFactor = clamp(1.0 - exp(-dist * uFogDensity), 0.0, 0.92);
    color = mix(color, uFogColor, fogFactor);

    fragColor = vec4(color, uAlpha);
}
"""

    // -------------------------------------------------------------------------
    // 2. NORMAL-MAPPED ASPHALT ROAD SHADER (with wet reflections & headlights)
    // -------------------------------------------------------------------------
    const val ROAD_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
layout(location = 3) in float aMatId;

uniform mat4 uMvp;
uniform mat4 uModel;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
out float vMatId;

void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * aNormal);
    vUv = aUv;
    vMatId = aMatId;
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

    const val ROAD_FRAG = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
in float vMatId;

uniform sampler2D uAlbedoTex;
uniform sampler2D uNormalTex;
uniform float uUseNormalMap;

uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyTop;
uniform vec3 uSkyHorizon;
uniform vec3 uFogColor;
uniform float uFogDensity;

uniform vec3 uRoadTint;
uniform vec3 uShoulderColor;
uniform float uWetness;
uniform float uHeadlightStrength;
uniform vec3 uPlayerHeadlightPos;

out vec4 fragColor;

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(uSunDir);

    vec3 baseColor;
    float specPower = 24.0;
    float specStrength = 0.22;

    if (vMatId < 0.5) {
        // Road Asphalt Surface
        vec3 texColor = texture(uAlbedoTex, vUv).rgb;
        baseColor = texColor * uRoadTint;

        if (uUseNormalMap > 0.5) {
            vec3 nSample = texture(uNormalTex, vUv * vec2(1.0, 2.0)).xyz * 2.0 - 1.0;
            N = normalize(vec3(N.x + nSample.x * 0.28, N.y, N.z + nSample.y * 0.28));
        }

        // Wet puddle reflection masks when raining
        if (uWetness > 0.05) {
            float puddleNoise = sin(vWorldPos.x * 0.65) * cos(vUv.y * 3.14159 * 2.0);
            float puddle = smoothstep(-0.15, 0.55, puddleNoise) * uWetness;
            specPower = mix(28.0, 96.0, puddle);
            specStrength = mix(0.25, 0.92, puddle);
            baseColor *= mix(1.0, 0.72, puddle);
            vec3 R = reflect(-V, N);
            float fresnel = pow(1.0 - max(dot(N, V), 0.05), 3.0);
            vec3 skyRefl = mix(uSkyHorizon, uSkyTop, clamp(R.y * 1.4, 0.0, 1.0));
            baseColor += skyRefl * puddle * fresnel * 0.52;
        }
    } else if (vMatId < 1.5) {
        // Curb Rumble Strip (red/white alternating)
        float seg = step(0.5, fract(vUv.y * 2.0));
        baseColor = mix(vec3(0.88, 0.89, 0.91), vec3(0.76, 0.16, 0.12), seg);
        specStrength = 0.15;
    } else {
        // Terrain Shoulder / Ground
        baseColor = uShoulderColor * (0.85 + 0.15 * sin(vWorldPos.x * 0.4 + vUv.y * 6.0));
        specStrength = 0.05;
    }

    float ndotl = max(dot(N, L), 0.0);
    vec3 H = normalize(L + V);
    float spec = pow(max(dot(N, H), 0.0), specPower) * specStrength;
    vec3 ambient = mix(vec3(0.14, 0.15, 0.18), uSkyHorizon * 0.7, 0.65);

    vec3 color = baseColor * (ambient + uSunColor * ndotl * 0.85) + uSunColor * spec;

    // Live projected warm-white headlights onto asphalt ahead of player
    if (uHeadlightStrength > 0.01 && vWorldPos.z > uPlayerHeadlightPos.z) {
        float dz = vWorldPos.z - uPlayerHeadlightPos.z;
        float dx = abs(vWorldPos.x - uPlayerHeadlightPos.x);
        float coneWidth = 1.2 + dz * 0.24;
        float lateralMask = 1.0 - smoothstep(coneWidth * 0.45, coneWidth, dx);
        float distMask = exp(-dz * 0.052);
        color += vec3(1.0, 0.94, 0.78) * lateralMask * distMask * uHeadlightStrength * 0.82;
    }

    // Distance atmospheric fog
    float dist = length(uCamPos - vWorldPos);
    float fogFactor = clamp(1.0 - exp(-dist * uFogDensity), 0.0, 0.94);
    color = mix(color, uFogColor, fogFactor);

    fragColor = vec4(color, 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 3. ANIMATED OCEAN SHADER (Scrolling wave normals, reflections & sun glint)
    // -------------------------------------------------------------------------
    const val OCEAN_FRAG = """#version 300 es
precision highp float;

in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;

uniform sampler2D uWaveNormalTex;
uniform float uTime;
uniform vec3 uCamPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyTop;
uniform vec3 uSkyHorizon;
uniform vec3 uFogColor;
uniform float uFogDensity;

out vec4 fragColor;

void main() {
    vec2 uv1 = vUv * 2.2 + vec2(uTime * 0.04, uTime * 0.07);
    vec2 uv2 = vUv * 3.7 + vec2(-uTime * 0.05, uTime * 0.03);
    vec3 n1 = texture(uWaveNormalTex, uv1).xyz * 2.0 - 1.0;
    vec3 n2 = texture(uWaveNormalTex, uv2).xyz * 2.0 - 1.0;
    vec3 N = normalize(vec3((n1.x + n2.x) * 0.28, 1.0, (n1.y + n2.y) * 0.28));

    vec3 V = normalize(uCamPos - vWorldPos);
    vec3 L = normalize(uSunDir);
    vec3 R = reflect(-V, N);
    vec3 H = normalize(L + V);

    float fresnel = pow(1.0 - max(dot(N, V), 0.04), 3.6);
    vec3 deepWater = vec3(0.02, 0.22, 0.39);
    vec3 shallowWater = vec3(0.06, 0.42, 0.58);
    float shoreFactor = 1.0 - smoothstep(10.0, 26.0, vWorldPos.x);
    vec3 waterBase = mix(deepWater, shallowWater, shoreFactor);

    vec3 skyRefl = mix(uSkyHorizon, uSkyTop, pow(clamp(R.y, 0.0, 1.0), 0.65));
    float sunGlint = pow(max(dot(N, H), 0.0), 160.0) * 2.4;
    float sunShimmer = pow(max(dot(R, L), 0.0), 28.0) * 0.55;

    // Gentle shoreline foam waves
    float foamWave = sin(vWorldPos.z * 0.25 + uTime * 2.2 + n1.x * 2.5);
    float foam = smoothstep(13.5, 10.2, vWorldPos.x) * smoothstep(0.35, 0.85, foamWave);

    vec3 color = mix(waterBase, skyRefl, 0.22 + fresnel * 0.72);
    color += uSunColor * (sunGlint + sunShimmer);
    color = mix(color, vec3(0.92, 0.96, 0.99), foam * 0.65);

    float dist = length(uCamPos - vWorldPos);
    float fogFactor = clamp(1.0 - exp(-dist * uFogDensity), 0.0, 0.94);
    color = mix(color, uFogColor, fogFactor);

    fragColor = vec4(color, 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 4. REALISTIC SKY DOME SHADER
    // -------------------------------------------------------------------------
    const val SKY_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
uniform mat4 uViewProjNoTrans;
out vec3 vDir;
void main() {
    vDir = aPos;
    vec4 pos = uViewProjNoTrans * vec4(aPos, 1.0);
    gl_Position = pos.xyww;
}
"""

    const val SKY_FRAG = """#version 300 es
precision highp float;
in vec3 vDir;
uniform vec3 uSkyTop;
uniform vec3 uSkyHorizon;
uniform vec3 uSunColor;
uniform vec3 uSunDir;
uniform float uSunIntensity;
out vec4 fragColor;
void main() {
    vec3 d = normalize(vDir);
    float h = clamp(d.y, 0.0, 1.0);
    vec3 sky = mix(uSkyHorizon, uSkyTop, pow(h, 0.58));

    // Sun disc + Mie scattering corona
    float sunDot = max(dot(d, normalize(uSunDir)), 0.0);
    float halo = pow(sunDot, 12.0) * 0.35 * uSunIntensity;
    float corona = pow(sunDot, 90.0) * 0.85 * uSunIntensity;
    float disc = smoothstep(0.9985, 0.9994, sunDot) * 2.2 * uSunIntensity;

    vec3 color = sky + uSunColor * (halo + corona + disc);
    fragColor = vec4(color, 1.0);
}
"""

    // -------------------------------------------------------------------------
    // 5. SOFT BILLBOARD PARTICLE / CLOUD / LENS FLARE / SHADOW BLOB SHADER
    // -------------------------------------------------------------------------
    const val SPRITE_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec3 aPos;
layout(location = 2) in vec2 aUv;
uniform mat4 uMvp;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

    const val SPRITE_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uSpriteTex;
uniform vec4 uColor;
out vec4 fragColor;
void main() {
    float mask = texture(uSpriteTex, vUv).a;
    fragColor = vec4(uColor.rgb, uColor.a * mask);
}
"""

    // -------------------------------------------------------------------------
    // 6. FULLSCREEN POST-PROCESSING SHADERS (Bloom Blur + ACES Grading + FXAA)
    // -------------------------------------------------------------------------
    const val QUAD_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    const val BRIGHT_BLUR_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uSourceTex;
uniform vec2 uTexelOffset;
uniform float uIsFirstPass;
out vec4 fragColor;

void main() {
    float weights[5] = float[](0.227027, 0.1945946, 0.1216216, 0.054054, 0.016216);
    vec3 acc = vec3(0.0);
    for (int i = -4; i <= 4; i++) {
        vec2 uv = clamp(vUv + uTexelOffset * float(i), vec2(0.001), vec2(0.999));
        vec3 s = texture(uSourceTex, uv).rgb;
        if (uIsFirstPass > 0.5) {
            float lum = dot(s, vec3(0.2126, 0.7152, 0.0722));
            s *= smoothstep(0.78, 1.15, lum);
        }
        acc += s * weights[abs(i)];
    }
    fragColor = vec4(acc, 1.0);
}
"""

    const val COMPOSITE_FXAA_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;

uniform sampler2D uSceneTex;
uniform sampler2D uBloomTex;
uniform vec2 uTexelSize;
uniform float uTime;
uniform float uBloomStrength;
uniform float uNitroBlur;
uniform float uHeatHaze;
uniform float uSaturation;
uniform float uContrast;
uniform vec3 uColorGradeTint;
uniform float uVignetteStrength;

out vec4 fragColor;

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

vec3 acesToneMap(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec2 uv = vUv;

    // Subtle horizon heat haze shimmer at high speed on sunny tracks
    if (uHeatHaze > 0.005) {
        float horizonMask = smoothstep(0.35, 0.75, uv.y) * (1.0 - smoothstep(0.75, 0.95, uv.y));
        uv.x += sin(uv.y * 42.0 + uTime * 15.0) * 0.0022 * uHeatHaze * horizonMask;
        uv.y += cos(uv.x * 30.0 + uTime * 11.0) * 0.0014 * uHeatHaze * horizonMask;
    }

    // Fast FXAA Edge Anti-Aliasing
    vec3 rgbM = texture(uSceneTex, uv).rgb;
    vec3 rgbNW = texture(uSceneTex, uv + vec2(-1.0, -1.0) * uTexelSize).rgb;
    vec3 rgbNE = texture(uSceneTex, uv + vec2(1.0, -1.0) * uTexelSize).rgb;
    vec3 rgbSW = texture(uSceneTex, uv + vec2(-1.0, 1.0) * uTexelSize).rgb;
    vec3 rgbSE = texture(uSceneTex, uv + vec2(1.0, 1.0) * uTexelSize).rgb;

    float lumaM = luma(rgbM);
    float lumaMin = min(lumaM, min(min(luma(rgbNW), luma(rgbNE)), min(luma(rgbSW), luma(rgbSE))));
    float lumaMax = max(lumaM, max(max(luma(rgbNW), luma(rgbNE)), max(luma(rgbSW), luma(rgbSE))));
    float lumaRange = lumaMax - lumaMin;

    vec3 sceneCol = rgbM;
    if (lumaRange > 0.06) {
        vec2 dir;
        dir.x = -((luma(rgbNW) + luma(rgbNE)) - (luma(rgbSW) + luma(rgbSE)));
        dir.y = ((luma(rgbNW) + luma(rgbSW)) - (luma(rgbNE) + luma(rgbSE)));
        float dirReduce = max((luma(rgbNW) + luma(rgbNE) + luma(rgbSW) + luma(rgbSE)) * 0.03125, 0.0078125);
        float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
        dir = clamp(dir * rcpDirMin, vec2(-4.0), vec2(4.0)) * uTexelSize;

        vec3 aaA = 0.5 * (texture(uSceneTex, uv + dir * 0.33).rgb + texture(uSceneTex, uv - dir * 0.33).rgb);
        vec3 aaB = aaA * 0.5 + 0.25 * (texture(uSceneTex, uv + dir * 0.65).rgb + texture(uSceneTex, uv - dir * 0.65).rgb);
        float lumaB = luma(aaB);
        sceneCol = (lumaB < lumaMin || lumaB > lumaMax) ? aaA : aaB;
    }

    // Radial Nitro Motion Blur
    if (uNitroBlur > 0.01) {
        vec2 toCenter = vec2(0.5, 0.52) - uv;
        float radialDist = length(toCenter);
        vec2 stepVec = toCenter * (0.018 * uNitroBlur * radialDist);
        vec3 blurAcc = sceneCol * 0.40;
        blurAcc += texture(uSceneTex, clamp(uv + stepVec, 0.001, 0.999)).rgb * 0.28;
        blurAcc += texture(uSceneTex, clamp(uv + stepVec * 2.0, 0.001, 0.999)).rgb * 0.20;
        blurAcc += texture(uSceneTex, clamp(uv + stepVec * 3.0, 0.001, 0.999)).rgb * 0.12;
        sceneCol = blurAcc;
    }

    // Soft Bloom Composite
    vec3 bloom = texture(uBloomTex, uv).rgb * uBloomStrength;
    vec3 hdr = sceneCol + bloom;

    // ACES Tone Mapping + Cinematic Color Grading
    vec3 col = acesToneMap(hdr * 1.08);
    float gray = luma(col);
    col = mix(vec3(gray), col, uSaturation);
    col = ((col - 0.5) * uContrast + 0.5) * uColorGradeTint;

    // Subtle Edge Vignette
    vec2 vigUv = (uv - 0.5) * vec2(1.0, 0.92);
    float vig = 1.0 - dot(vigUv, vigUv) * uVignetteStrength;
    col *= clamp(vig, 0.55, 1.0);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}
"""
}
