package ir.amiraligrr.motionx.engine.three.effects

/**
 * GLES 3.0 shader sources for the 3D studio renderer: PBR scene pass, procedural
 * background/grid, shadow map, post effect library, SSAO and FXAA display.
 */
object EffectShaders {

    const val VERTEX_FULLSCREEN = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    /** Background/grid quad placed at far depth. */
    const val VERTEX_BACKGROUND = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vNdc;
void main() {
    vNdc = aPos;
    gl_Position = vec4(aPos, 1.0, 1.0);
}
"""

    const val VERTEX_MESH = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUv;
uniform mat4 uViewProj;
uniform mat4 uModel;
uniform mat3 uNormalMat;
out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;
void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(uNormalMat * aNormal);
    vUv = aUv;
    gl_Position = uViewProj * wp;
}
"""

    const val VERTEX_SHADOW = """#version 300 es
layout(location = 0) in vec3 aPos;
uniform mat4 uLightViewProj;
uniform mat4 uModel;
void main() {
    gl_Position = uLightViewProj * uModel * vec4(aPos, 1.0);
}
"""

    const val FRAG_SHADOW = """#version 300 es
precision highp float;
out vec4 fragColor;
void main() {
    fragColor = vec4(1.0);
}
"""

    const val FRAG_OUTLINE = """#version 300 es
precision highp float;
uniform vec4 uOutlineColor;
out vec4 fragColor;
void main() {
    fragColor = uOutlineColor;
}
"""

    const val VERTEX_OUTLINE = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
uniform mat4 uViewProj;
uniform mat4 uModel;
uniform float uExpand;
void main() {
    vec3 p = aPos + normalize(aNormal) * uExpand;
    gl_Position = uViewProj * uModel * vec4(p, 1.0);
}
"""

    const val FRAG_BACKGROUND = """#version 300 es
precision highp float;
in vec2 vNdc;
out vec4 fragColor;
uniform mat4 uInvViewProj;
uniform vec3 uCameraPos;
uniform vec3 uTopColor;
uniform vec3 uBottomColor;
uniform vec3 uFloorColor;
uniform int uShowGrid;
uniform int uShowFloor;
uniform int uShowAxes;

vec3 skyColor(vec3 dir) {
    float t = smoothstep(-0.35, 0.75, dir.y);
    vec3 c = mix(uBottomColor, uTopColor, t);
    // Soft horizon glow and subtle studio vignette in the sky.
    float horizon = exp(-abs(dir.y) * 6.0);
    c += uTopColor * 0.18 * horizon;
    return c;
}

void main() {
    vec4 pFar = uInvViewProj * vec4(vNdc, 1.0, 1.0);
    vec3 farPoint = pFar.xyz / max(abs(pFar.w), 1e-5) * sign(pFar.w);
    vec3 dir = normalize(farPoint - uCameraPos);
    vec3 sky = skyColor(dir);
    vec3 color = sky;
    if (uShowFloor == 1 && dir.y < -0.0005) {
        float t = -uCameraPos.y / dir.y;
        if (t > 0.0) {
            vec3 hit = uCameraPos + dir * t;
            vec3 floorCol = uFloorColor;
            float fade = exp(-t * 0.022);
            if (uShowGrid == 1) {
                vec2 g = hit.xz;
                vec2 d = max(fwidth(g), vec2(1e-5));
                vec2 grid = abs(fract(g - 0.5) - 0.5) / d;
                float minor = 1.0 - min(min(grid.x, grid.y), 1.0);
                vec2 g5 = g / 5.0;
                vec2 d5 = d / 5.0;
                vec2 grid5 = abs(fract(g5 - 0.5) - 0.5) / d5;
                float major = 1.0 - min(min(grid5.x, grid5.y), 1.0);
                floorCol = mix(floorCol, floorCol * 1.9 + vec3(0.04), minor * 0.55 * fade + major * 0.55 * fade);
                if (uShowAxes == 1) {
                    float xAxis = 1.0 - min(abs(hit.z) / d.y * 0.35, 1.0);
                    float zAxis = 1.0 - min(abs(hit.x) / d.x * 0.35, 1.0);
                    floorCol = mix(floorCol, vec3(0.95, 0.28, 0.36), clamp(xAxis, 0.0, 1.0) * 0.75 * fade);
                    floorCol = mix(floorCol, vec3(0.25, 0.55, 0.98), clamp(zAxis, 0.0, 1.0) * 0.75 * fade);
                }
            }
            color = mix(sky, floorCol, fade);
            // Horizon haze blending.
            color = mix(color, sky, smoothstep(80.0, 180.0, t));
        }
    }
    fragColor = vec4(color, 1.0);
}
"""

    const val FRAG_PBR = """#version 300 es
precision highp float;
precision highp sampler2D;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;
out vec4 fragColor;

uniform vec3 uCameraPos;
uniform vec4 uBaseColor;
uniform float uMetallic;
uniform float uRoughness;
uniform float uEmission;
uniform vec3 uEmissionColor;
uniform float uOpacity;
uniform int uHasBaseTex;
uniform int uHasNormalTex;
uniform int uHasRoughTex;
uniform int uHasMetalTex;
uniform int uHasEmissionTex;
uniform sampler2D uBaseTex;
uniform sampler2D uNormalTex;
uniform sampler2D uRoughTex;
uniform sampler2D uMetalTex;
uniform sampler2D uEmissionTex;

uniform vec3 uAmbientSky;
uniform vec3 uAmbientGround;
uniform float uAmbientIntensity;
uniform float uExposure;
uniform float uReflectionIntensity;
uniform int uLightingLevel;
uniform int uReflectionLevel;
uniform int uShadowEnabled;
uniform int uPcfRadius;
uniform int uShadowLightIndex;
uniform float uShadowSoftness;
uniform mat4 uLightViewProj;
uniform sampler2D uShadowMap;
uniform float uShadowTexel;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uPremultiply;
uniform int uUnlit; // text billboards use soft unlit fallback when needed

uniform int uLightCount;
uniform int uLightType[8];
uniform vec3 uLightPos[8];
uniform vec3 uLightDir[8];
uniform vec3 uLightColor[8];
uniform float uLightRange[8];
uniform vec2 uLightCone[8];

const float PI = 3.14159265;

vec3 toLinear(vec3 c) { return pow(max(c, vec3(0.0)), vec3(2.2)); }
vec3 toSrgb(vec3 c) { return pow(max(c, vec3(0.0)), vec3(1.0 / 2.2)); }

float distributionGGX(float NdotH, float roughness) {
    float a = roughness * roughness;
    float a2 = a * a;
    float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
    return a2 / max(PI * denom * denom, 1e-5);
}

float geometrySchlickGGX(float NdotV, float roughness) {
    float r = roughness + 1.0;
    float k = (r * r) / 8.0;
    return NdotV / max(NdotV * (1.0 - k) + k, 1e-5);
}

float geometrySmith(float NdotV, float NdotL, float roughness) {
    return geometrySchlickGGX(NdotV, roughness) * geometrySchlickGGX(NdotL, roughness);
}

vec3 fresnelSchlick(float cosTheta, vec3 F0) {
    return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

vec3 fresnelSchlickRoughness(float cosTheta, vec3 F0, float roughness) {
    return F0 + (max(vec3(1.0 - roughness), F0) - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

vec3 envColor(vec3 R, float roughness, int level) {
    vec3 sky = mix(uAmbientGround, uAmbientSky, smoothstep(-0.25, 0.65, R.y));
    // Studio style overhead softbox highlight.
    vec3 boxDir = normalize(vec3(0.35, 0.85, 0.4));
    float box = pow(max(dot(R, boxDir), 0.0), mix(48.0, 4.0, roughness));
    sky += vec3(1.0, 0.96, 0.92) * box * mix(1.4, 0.25, roughness);
    if (level >= 2) {
        // Roughness-aware second lobe (broad bounce from below).
        vec3 bounce = mix(uAmbientGround, uAmbientSky, smoothstep(-0.6, 0.2, R.y));
        sky = mix(sky, sky * 0.75 + bounce * 0.35, roughness * 0.55);
    }
    if (level >= 3) {
        // Extra soft strip highlight for glossy chrome surfaces.
        vec3 stripDir = normalize(vec3(-0.75, 0.25, 0.6));
        float strip = pow(max(dot(R, stripDir), 0.0), mix(24.0, 2.0, roughness));
        sky += vec3(0.7, 0.8, 1.0) * strip * 0.55 * (1.0 - roughness * 0.5);
    }
    return sky;
}

vec3 cotangentNormal(vec3 N, vec3 p, vec2 uv, vec3 mapN) {
    vec3 dp1 = dFdx(p);
    vec3 dp2 = dFdy(p);
    vec2 duv1 = dFdx(uv);
    vec2 duv2 = dFdy(uv);
    vec3 dp2perp = cross(dp2, N);
    vec3 dp1perp = cross(N, dp1);
    vec3 T = dp2perp * duv1.x + dp1perp * duv2.x;
    vec3 B = dp2perp * duv1.y + dp1perp * duv2.y;
    float invmax = inversesqrt(max(dot(T, T), dot(B, B)) + 1e-8);
    mat3 TBN = mat3(T * invmax, B * invmax, N);
    return normalize(TBN * mapN);
}

float shadowFactor(vec3 worldPos, vec3 N, vec3 L) {
    if (uShadowEnabled == 0) return 1.0;
    vec4 lp = uLightViewProj * vec4(worldPos + N * 0.025, 1.0);
    vec3 proj = lp.xyz * 0.5 + 0.5;
    if (proj.x <= 0.0 || proj.x >= 1.0 || proj.y <= 0.0 || proj.y >= 1.0 || proj.z >= 1.0) return 1.0;
    float bias = 0.0015 + 0.0035 * (1.0 - max(dot(N, L), 0.0));
    float sum = 0.0;
    float count = 0.0;
    int r = clamp(uPcfRadius, 0, 2);
    float radius = float(r) * (0.75 + 0.35 * uShadowSoftness);
    for (int x = -2; x <= 2; x++) {
        for (int y = -2; y <= 2; y++) {
            if (x < -r || x > r || y < -r || y > r) continue;
            vec2 off = vec2(float(x), float(y)) * uShadowTexel * radius;
            float depth = texture(uShadowMap, proj.xy + off).r;
            sum += (proj.z - bias <= depth) ? 1.0 : 0.0;
            count += 1.0;
        }
    }
    return sum / max(count, 1.0);
}

void main() {
    bool front = gl_FrontFacing;
    vec3 N = normalize(vNormal);
    if (!front) N = -N;

    vec4 baseSample = vec4(1.0);
    if (uHasBaseTex == 1) baseSample = texture(uBaseTex, vUv);
    vec4 baseColor = uBaseColor * baseSample;
    float alpha = clamp(baseColor.a * uOpacity, 0.0, 1.0);
    if (alpha < 0.01) discard;

    if (uHasNormalTex == 1) {
        vec3 mapN = texture(uNormalTex, vUv).xyz * 2.0 - 1.0;
        N = cotangentNormal(N, vWorldPos, vUv, mapN);
    }

    float roughness = clamp(uRoughness, 0.035, 1.0);
    if (uHasRoughTex == 1) roughness = clamp(roughness * texture(uRoughTex, vUv).g, 0.035, 1.0);
    float metallic = clamp(uMetallic, 0.0, 1.0);
    if (uHasMetalTex == 1) metallic = clamp(metallic * texture(uMetalTex, vUv).b, 0.0, 1.0);

    vec3 albedo = toLinear(baseColor.rgb);
    vec3 emission = toLinear(uEmissionColor) * max(uEmission, 0.0);
    if (uHasEmissionTex == 1) emission *= toLinear(texture(uEmissionTex, vUv).rgb);

    vec3 V = normalize(uCameraPos - vWorldPos);
    float NdotV = max(dot(N, V), 0.001);

    if (uUnlit == 1) {
        vec3 outColor = toSrgb(albedo * (0.85 + 0.15 * max(N.y, 0.0)) + emission);
        outColor *= uExposure;
        vec3 finalRgb = clamp(outColor, 0.0, 1.0);
        fragColor = uPremultiply > 0.5 ? vec4(finalRgb * alpha, alpha) : vec4(finalRgb, alpha);
        return;
    }

    vec3 lighting = vec3(0.0);

    if (uLightingLevel <= 1) {
        // Fast Lambert path for low preview presets.
        vec3 ambient = mix(uAmbientGround, uAmbientSky, N.y * 0.5 + 0.5) * uAmbientIntensity;
        lighting = albedo * ambient;
        for (int i = 0; i < 8; i++) {
            if (i >= uLightCount) break;
            int type = uLightType[i];
            vec3 L;
            float attenuation = 1.0;
            if (type == 0) {
                L = normalize(-uLightDir[i]);
            } else {
                vec3 toLight = uLightPos[i] - vWorldPos;
                float dist = length(toLight);
                L = toLight / max(dist, 1e-4);
                float range = max(uLightRange[i], 0.1);
                attenuation = clamp(1.0 - dist / range, 0.0, 1.0);
                attenuation *= attenuation;
                if (type == 2) {
                    float theta = dot(-L, normalize(uLightDir[i]));
                    attenuation *= smoothstep(uLightCone[i].y, uLightCone[i].x, theta);
                }
            }
            float NdotL = max(dot(N, L), 0.0);
            lighting += albedo * uLightColor[i] * NdotL * attenuation;
        }
        lighting += albedo * emission;
    } else {
        vec3 F0 = mix(vec3(0.04), albedo, metallic);
        vec3 Lo = vec3(0.0);
        float shadow = 1.0;
        for (int i = 0; i < 8; i++) {
            if (i >= uLightCount) break;
            int type = uLightType[i];
            vec3 L;
            float attenuation = 1.0;
            if (type == 0) {
                L = normalize(-uLightDir[i]);
                if (i == uShadowLightIndex) shadow = shadowFactor(vWorldPos, N, L);
            } else {
                vec3 toLight = uLightPos[i] - vWorldPos;
                float dist = length(toLight);
                L = toLight / max(dist, 1e-4);
                float range = max(uLightRange[i], 0.1);
                float ratio = clamp(dist / range, 0.0, 1.0);
                attenuation = (1.0 - ratio * ratio) * (1.0 - ratio * ratio) / (1.0 + dist * dist * 0.18);
                if (type == 2) {
                    float theta = dot(-L, normalize(uLightDir[i]));
                    attenuation *= smoothstep(uLightCone[i].y, uLightCone[i].x, theta);
                }
            }
            float NdotL = max(dot(N, L), 0.0);
            if (NdotL <= 0.0) continue;
            vec3 H = normalize(V + L);
            float NdotH = max(dot(N, H), 0.0);
            float HdotV = max(dot(H, V), 0.0);
            float D = distributionGGX(NdotH, roughness);
            float G = geometrySmith(NdotV, NdotL, roughness);
            vec3 F = fresnelSchlick(HdotV, F0);
            vec3 numerator = D * G * F;
            float denom = max(4.0 * NdotV * NdotL, 1e-4);
            vec3 specular = numerator / denom;
            vec3 kS = F;
            vec3 kD = (vec3(1.0) - kS) * (1.0 - metallic);
            vec3 radiance = uLightColor[i] * attenuation;
            if (type == 0 && i == uShadowLightIndex) radiance *= shadow;
            Lo += (kD * albedo / PI + specular) * radiance * NdotL;
        }

        vec3 ambient = mix(uAmbientGround, uAmbientSky, N.y * 0.5 + 0.5) * uAmbientIntensity;
        vec3 ambientTerm = (uLightingLevel >= 3 ? ambient * 1.05 : ambient) * albedo * (1.0 - metallic * 0.5);

        vec3 reflection = vec3(0.0);
        if (uReflectionLevel > 0) {
            vec3 R = reflect(-V, N);
            vec3 env = envColor(R, roughness, uReflectionLevel);
            vec3 F = fresnelSchlickRoughness(NdotV, F0, roughness);
            float glossy = mix(1.0, 0.35, roughness);
            reflection = env * F * glossy * uReflectionIntensity;
            if (uLightingLevel >= 3) {
                // Energy conserving ambient specular boost for metallic surfaces.
                reflection += env * F0 * metallic * (1.0 - roughness) * 0.35 * uReflectionIntensity;
            }
        }

        lighting = ambientTerm + Lo + reflection + emission;
        // Soft filmic shoulder.
        lighting = lighting / (lighting + vec3(0.85));
        lighting *= 1.85;
    }

    if (uFogDensity > 0.0) {
        float dist = length(uCameraPos - vWorldPos);
        float fog = 1.0 - exp(-dist * uFogDensity * 0.12);
        lighting = mix(lighting, toLinear(uFogColor), clamp(fog, 0.0, 1.0));
    }

    vec3 finalRgb = clamp(toSrgb(lighting) * uExposure, 0.0, 1.0);
    if (uPremultiply > 0.5) {
        fragColor = vec4(finalRgb * alpha, alpha);
    } else {
        fragColor = vec4(finalRgb, alpha);
    }
}
"""

    const val VERTEX_PARTICLES = """#version 300 es
precision highp float;
uniform mat4 uViewProj;
uniform float uTime;
uniform int uCount;
out vec4 fragColor;

float hash(float n) { return fract(sin(n) * 43758.5453123); }
vec3 particlePos(float i) {
    float a = hash(i * 1.13 + 1.0);
    float b = hash(i * 2.71 + 7.0);
    float c = hash(i * 4.19 + 13.0);
    return vec3((a - 0.5) * 12.0, 0.3 + b * 4.5 + sin(uTime * 25.0 + a * 20.0) * 0.12, (c - 0.5) * 12.0);
}

void main() {
    int idx = gl_VertexID;
    if (idx >= uCount) { gl_Position = vec4(2.0, 2.0, 2.0, 1.0); gl_PointSize = 0.0; return; }
    float fi = float(idx);
    vec3 world = particlePos(fi);
    vec4 clip = uViewProj * vec4(world, 1.0);
    gl_Position = clip;
    gl_PointSize = clamp(120.0 / max(clip.w, 0.5) * (0.6 + hash(fi * 8.3) * 0.7), 1.5, 6.0);
}
"""

    const val FRAG_PARTICLES = """#version 300 es
precision highp float;
uniform vec3 uColorA;
uniform vec3 uColorB;
out vec4 fragColor;
void main() {
    vec2 p = gl_PointCoord - 0.5;
    float d = length(p);
    if (d > 0.5) discard;
    float glow = smoothstep(0.5, 0.0, d);
    fragColor = vec4(uColorA * glow, glow * 0.55);
}
"""

    const val FRAG_COPY = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform float uWeight;
uniform int uAdditive;
void main() {
    vec4 c = texture(uTex, vUv);
    if (uAdditive == 1) {
        fragColor = vec4(c.rgb * uWeight, c.a * uWeight);
    } else {
        fragColor = c;
    }
}
"""

    /** Final on-screen/encoder presentation pass with optional FXAA. */
    const val FRAG_DISPLAY = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform int uFxaa;
uniform int uDisplayAlpha;

float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

void main() {
    vec4 center = texture(uTex, vUv);
    vec3 color = center.rgb;
    if (uFxaa == 1) {
        vec3 rgbM = center.rgb;
        vec3 rgbNW = texture(uTex, vUv + vec2(-1.0, -1.0) * uTexel).rgb;
        vec3 rgbNE = texture(uTex, vUv + vec2(1.0, -1.0) * uTexel).rgb;
        vec3 rgbSW = texture(uTex, vUv + vec2(-1.0, 1.0) * uTexel).rgb;
        vec3 rgbSE = texture(uTex, vUv + vec2(1.0, 1.0) * uTexel).rgb;
        float lumaM = luma(rgbM);
        float lumaNW = luma(rgbNW);
        float lumaNE = luma(rgbNE);
        float lumaSW = luma(rgbSW);
        float lumaSE = luma(rgbSE);
        float lumaMin = min(lumaM, min(min(lumaNW, lumaNE), min(lumaSW, lumaSE)));
        float lumaMax = max(lumaM, max(max(lumaNW, lumaNE), max(lumaSW, lumaSE)));
        float range = lumaMax - lumaMin;
        if (range > max(0.0312, lumaMax * 0.125)) {
            vec2 dir = vec2(
                -((lumaNW + lumaNE) - (lumaSW + lumaSE)),
                ((lumaNW + lumaSW) - (lumaNE + lumaSE))
            );
            float dirReduce = max((lumaNW + lumaNE + lumaSW + lumaSE) * 0.25 * 0.125, 0.0078125);
            float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
            dir = clamp(dir * rcpDirMin, vec2(-8.0), vec2(8.0)) * uTexel;
            vec3 rgbA = 0.5 * (
                texture(uTex, vUv + dir * (1.0 / 3.0 - 0.5)).rgb +
                texture(uTex, vUv + dir * (2.0 / 3.0 - 0.5)).rgb);
            vec3 rgbB = rgbA * 0.5 + 0.25 * (
                texture(uTex, vUv + dir * -0.5).rgb +
                texture(uTex, vUv + dir * 0.5).rgb);
            float lumaB = luma(rgbB);
            color = (lumaB < lumaMin || lumaB > lumaMax) ? rgbA : rgbB;
        }
    }
    // Display/encoder targets are opaque; alpha is discarded.
    fragColor = vec4(color, 1.0);
}
"""

    const val FRAG_SSAO = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform sampler2D uDepthTex;
uniform vec2 uTexel;
uniform int uSamples;
uniform float uNear;
uniform float uFar;
uniform float uStrength;

float linearDepth(float d) {
    float z = d * 2.0 - 1.0;
    return (2.0 * uNear * uFar) / max(uFar + uNear - z * (uFar - uNear), 1e-5);
}

void main() {
    vec4 color = texture(uTex, vUv);
    float raw = texture(uDepthTex, vUv).r;
    if (raw >= 0.9999) {
        fragColor = vec4(color.rgb, 1.0);
        return;
    }
    float center = linearDepth(raw);
    float radius = clamp(center * 0.06, 0.08, 0.65);
    float bias = 0.025;
    float occ = 0.0;
    float count = 0.0;
    // Golden-angle spiral kernel, sample count driven by the preview budget.
    for (int i = 0; i < 8; i++) {
        if (i >= uSamples) break;
        float fi = float(i) + 0.5;
        float angle = fi * 2.399963;
        float r = sqrt(fi / float(max(uSamples, 1))) * radius;
        vec2 off = vec2(cos(angle), sin(angle)) * r / max(center, 0.1) * 0.35;
        float d = texture(uDepthTex, vUv + off).r;
        if (d >= 0.9999) continue;
        float sampleDepth = linearDepth(d);
        if (sampleDepth + bias < center) occ += 1.0;
        count += 1.0;
    }
    float ao = 1.0 - clamp(occ / max(count, 1.0), 0.0, 1.0) * uStrength;
    fragColor = vec4(color.rgb * ao, 1.0);
}
"""

    /** Separable blur used by Gaussian blur, bloom and glow helper passes. */
    const val FRAG_BLUR_SEPARABLE = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform vec2 uPassDir;
uniform float uRadius;
uniform float uPx;
uniform int uKeepAlphaOpaque;
void main() {
    vec4 center = texture(uTex, vUv);
    if (uRadius <= 0.01) { fragColor = center; return; }
    int samples = int(clamp(uRadius * 1.5, 2.0, 24.0));
    vec2 stepUv = uPassDir * uTexel * (uRadius * uPx / float(samples)) * 1.6;
    vec4 sum = vec4(0.0);
    float total = 0.0;
    for (int i = -24; i <= 24; i++) {
        if (i < -samples || i > samples) continue;
        float x = float(i) / float(samples);
        float w = exp(-x * x * 3.2);
        sum += texture(uTex, vUv + stepUv * float(i)) * w;
        total += w;
    }
    vec4 result = sum / total;
    if (uKeepAlphaOpaque == 1) result.a = 1.0;
    fragColor = result;
}
"""

    /** Bright-pass downsample used by bloom/glow. */
    const val FRAG_THRESHOLD = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform float uThreshold;
void main() {
    vec3 c = texture(uTex, vUv).rgb;
    // 4-tap box downsample for stable bright regions.
    c += texture(uTex, vUv + vec2(uTexel.x, uTexel.y)).rgb;
    c += texture(uTex, vUv + vec2(-uTexel.x, uTexel.y)).rgb;
    c += texture(uTex, vUv + vec2(uTexel.x, -uTexel.y)).rgb;
    c += texture(uTex, vUv + vec2(-uTexel.x, -uTexel.y)).rgb;
    c *= 0.2;
    float brightness = max(c.r, max(c.g, c.b));
    float knee = max(uThreshold * 0.5, 1e-4);
    float soft = clamp(brightness - uThreshold + knee, 0.0, 2.0 * knee);
    soft = soft * soft / (4.0 * knee + 1e-4);
    float contribution = max(soft, brightness - uThreshold) / max(brightness, 1e-4);
    fragColor = vec4(c * clamp(contribution, 0.0, 1.0), 1.0);
}
"""

    /** Bloom/glow combine: base + colored blurred highlights. */
    const val FRAG_BLOOM_COMBINE = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uBaseTex;
uniform sampler2D uBloomTex;
uniform float uIntensity;
uniform vec3 uTint;
uniform float uBlend;
uniform int uIsGlow;
float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
void main() {
    vec4 src = texture(uBaseTex, vUv);
    float a = src.a;
    vec3 col = a > 0.0001 ? src.rgb / a : vec3(0.0);
    vec3 bloom = texture(uBloomTex, vUv).rgb;
    vec3 add = bloom * uTint * uIntensity;
    if (uIsGlow == 1) {
        // Glow keeps highlight structure and adds a saturated colored halo.
        col = col + add * (0.65 + 0.35 * luma(col)) + add * 0.35 * luma(col);
        col = mix(col, max(col, uTint * luma(add) * 0.9), 0.25);
    } else {
        col += add;
    }
    float outA = uIsGlow == 1 ? max(a, min(1.0, luma(add) * 0.9)) : max(a, min(1.0, luma(add) * 0.6));
    vec4 result = vec4(col * outA, outA);
    vec4 straightSrc = vec4(src.rgb, src.a);
    fragColor = mix(straightSrc, result, clamp(uBlend, 0.0, 1.0));
}
"""

    const val VERTEX_EFFECT = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

    private const val EFFECT_HEADER = """#version 300 es
precision highp float;
precision highp sampler2D;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform vec2 uResolution;
uniform float uPx;
uniform float uP[12];
uniform vec3 uColor;
uniform vec2 uPassDir;
uniform float uQuality;
uniform float uBlend;

float luma(vec3 c) { return dot(c, vec3(0.2126, 0.7152, 0.0722)); }
vec3 rgb2hsv(vec3 c) {
    vec4 K = vec4(0.0, -1.0 / 3.0, 2.0 / 3.0, -1.1);
    vec4 p = mix(vec4(c.bg, K.wz), vec4(c.gb, K.xy), step(c.b, c.g));
    vec4 q = mix(vec4(p.xyw, c.r), vec4(c.r, p.yzx), step(p.x, c.r));
    float d = q.x - min(q.w, q.y);
    float e = 1.0e-10;
    return vec3(abs(q.z + (q.w - q.y) / (6.0 * d + e)), d / (q.x + e), q.x);
}
vec3 hsv2rgb(vec3 c) {
    vec4 K = vec4(1.0, 2.0 / 3.0, 1.0 / 3.0, 3.0);
    vec3 p = abs(fract(c.xxx + K.xyz) * 6.0 - K.www);
    return c.z * mix(K.xxx, clamp(p - K.xxx, 0.0, 1.0), c.y);
}
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float vnoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}
float fbm(vec2 p) {
    float v = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 4; i++) {
        v += amp * vnoise(p);
        p = p * 2.03 + vec2(17.1, 9.2);
        amp *= 0.5;
    }
    return v;
}
vec2 rotVec(vec2 v, float angle) {
    float c = cos(angle);
    float s = sin(angle);
    return vec2(c * v.x - s * v.y, s * v.x + c * v.y);
}
vec3 straightColor(vec4 s) { return s.a > 0.0001 ? s.rgb / s.a : vec3(0.0); }
vec4 premul(vec3 rgb, float alpha) { float a = clamp(alpha, 0.0, 1.0); return vec4(rgb * a, a); }
"""

    const val FRAG_EFFECT_GAUSSIAN = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform float uPx;
uniform float uP[12];
uniform vec2 uPassDir;
void main() {
    vec4 src = texture(uTex, vUv);
    float radius = uP[0] * (uPassDir.x > 0.5 ? uP[1] : uP[2]);
    if (radius <= 0.01) { fragColor = src; return; }
    int samples = int(clamp(radius * max(1.0, uP[3]) * 0.5, 2.0, 32.0));
    vec2 stepUv = normalize(uPassDir + vec2(1e-5, 0.0)) * uTexel * (radius * uPx / float(samples));
    vec4 sum = vec4(0.0);
    float total = 0.0;
    for (int i = -32; i <= 32; i++) {
        if (i < -samples || i > samples) continue;
        float x = float(i) / float(samples);
        float w = exp(-x * x * 3.6);
        sum += texture(uTex, vUv + stepUv * float(i)) * w;
        total += w;
    }
    vec4 blurred = sum / total;
    fragColor = mix(src, blurred, clamp(uP[4], 0.0, 1.0));
}
"""

    /** All single-pass effects with their own tuned GLSL implementation. */
    private val SINGLE_PASS_BODIES: Map<String, String> = mapOf(
        "mx3d.motionBlur" to """
    float ang = radians(uP[1]);
    vec2 dir = vec2(cos(ang), sin(ang));
    int n = int(clamp(uP[2] * max(1.0, uP[4]) * uQuality * 0.4, 2.0, 32.0));
    vec2 stepUv = dir * uTexel * uP[0] * uP[3] * uPx;
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = float(i) / float(max(n - 1, 1)) - 0.5;
        sum += texture(uTex, vUv + stepUv * t);
    }
    fragColor = mix(src, sum / float(n), clamp(uP[5], 0.0, 1.0));
""",
        "mx3d.directionalBlur" to """
    float ang = radians(uP[1]);
    vec2 dir = vec2(cos(ang), sin(ang));
    int n = int(clamp(uP[2] * uQuality * 0.5, 2.0, 32.0));
    vec2 stepUv = dir * uTexel * uP[0] * uPx;
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = float(i) / float(max(n - 1, 1)) - 0.5;
        sum += texture(uTex, vUv + stepUv * t);
    }
    fragColor = mix(src, sum / float(n), clamp(uP[3], 0.0, 1.0));
""",
        "mx3d.radialBlur" to """
    vec2 center = vec2(uP[1], uP[2]);
    int n = int(clamp(uP[3] * uQuality * 0.5, 2.0, 32.0));
    vec2 delta = vUv - center;
    vec2 dir = length(delta) > 1e-5 ? normalize(delta) : vec2(0.0);
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = float(i) / float(max(n - 1, 1)) - 0.5;
        sum += texture(uTex, vUv + dir * delta * uP[0] * t * 6.0);
    }
    fragColor = mix(src, sum / float(n), clamp(uP[4], 0.0, 1.0));
""",
        "mx3d.zoomBlur" to """
    vec2 center = vec2(uP[1], uP[2]);
    int n = int(clamp(uP[3] * uQuality * 0.5, 2.0, 32.0));
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = float(i) / float(max(n - 1, 1));
        vec2 uv = center + (vUv - center) * (1.0 - t * uP[0]);
        sum += texture(uTex, uv);
    }
    fragColor = mix(src, sum / float(n), clamp(uP[4], 0.0, 1.0));
""",
        "mx3d.rotationalBlur" to """
    vec2 center = vec2(uP[1], uP[2]);
    int n = int(clamp(uP[3] * uQuality * 0.5, 2.0, 32.0));
    float totalAngle = radians(uP[0]);
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = float(i) / float(max(n - 1, 1)) - 0.5;
        vec2 uv = center + rotVec(vUv - center, totalAngle * t);
        sum += texture(uTex, uv);
    }
    fragColor = mix(src, sum / float(n), clamp(uP[4], 0.0, 1.0));
""",
        "mx3d.swirlBlur" to """
    vec2 center = vec2(uP[2], uP[3]);
    float radius = max(uP[1], 0.001);
    int n = int(clamp(uP[4] * uQuality * 0.5, 2.0, 32.0));
    vec4 sum = vec4(0.0);
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = float(i) / float(max(n - 1, 1)) - 0.5;
        vec2 delta = vUv - center;
        float dist = length(delta * vec2(uResolution.x / uResolution.y, 1.0));
        float fall = clamp(1.0 - dist / radius, 0.0, 1.0);
        vec2 uv = center + rotVec(delta, uP[0] * fall * t);
        sum += texture(uTex, uv);
    }
    fragColor = mix(src, sum / float(n), clamp(uP[5], 0.0, 1.0));
""",
        "mx3d.brightness" to """
    col += uP[0];
    fragColor = premul(col, resultA);
""",
        "mx3d.contrast" to """
    col = (col - 0.5) * (1.0 + uP[0]) + 0.5;
    fragColor = premul(mix(col, straightColor(src), 0.0), resultA);
""",
        "mx3d.saturation" to """
    col = mix(vec3(luma(col)), col, 1.0 + uP[0]);
    fragColor = premul(col, resultA);
""",
        "mx3d.hue" to """
    vec3 hsv = rgb2hsv(clamp(col, 0.0, 1.0));
    hsv.x = fract(hsv.x + uP[0] / 360.0);
    col = hsv2rgb(hsv);
    fragColor = premul(col, resultA);
""",
        "mx3d.exposure" to """
    col *= pow(2.0, uP[0]);
    fragColor = premul(col, resultA);
""",
        "mx3d.gamma" to """
    col = pow(max(col, vec3(0.0)), vec3(1.0 / max(0.05, uP[0])));
    fragColor = premul(col, resultA);
""",
        "mx3d.temperature" to """
    col.r += uP[0] * 0.16;
    col.g += uP[0] * 0.035;
    col.b -= uP[0] * 0.16;
    fragColor = premul(col, resultA);
""",
        "mx3d.colorBalance" to """
    col.r += uP[0] * 0.35;
    col.g += uP[1] * 0.35;
    col.b += uP[2] * 0.35;
    col = mix(col, col * (0.85 + 0.3 * luma(col)), 0.25);
    fragColor = premul(col, resultA);
""",
        "mx3d.colorCorrection" to """
    col *= uP[2];
    col += uP[0] * (1.0 - luma(col));
    col.r += uP[1] * 0.08;
    col.b -= uP[1] * 0.08;
    fragColor = premul(col, resultA);
""",
        "mx3d.vignette" to """
    vec2 p = vUv - 0.5;
    float d = length(p) * 1.4142;
    float v = smoothstep(uP[1], uP[1] + max(uP[2], 0.02), d);
    col = mix(col, uColor, clamp(v * uP[0], 0.0, 1.0));
    fragColor = premul(col, resultA);
""",
        "mx3d.lensEffects" to """
    float streak = uP[1];
    float ghostAmt = uP[2];
    vec3 add = vec3(0.0);
    // Anamorphic horizontal streak from bright pixels.
    vec3 sAcc = vec3(0.0);
    for (int i = 1; i <= 8; i++) {
        float o = float(i) * 0.035 * streak;
        vec3 a = texture(uTex, vUv + vec2(o, 0.0)).rgb;
        vec3 b = texture(uTex, vUv - vec2(o, 0.0)).rgb;
        float wa = smoothstep(0.62, 1.0, luma(a));
        float wb = smoothstep(0.62, 1.0, luma(b));
        sAcc += a * wa + b * wb;
    }
    add += sAcc / 8.0 * uColor * 0.9 * streak;
    // Mirrored ghost reflections through the lens center.
    vec2 mirrored = 0.5 + (vUv - 0.5) * -0.45;
    vec3 g1 = texture(uTex, clamp(mirrored, 0.0, 1.0)).rgb * smoothstep(0.65, 1.0, luma(texture(uTex, clamp(mirrored, 0.0, 1.0)).rgb));
    vec2 mirrored2 = 0.5 + (vUv - 0.5) * -0.8;
    vec3 g2 = texture(uTex, clamp(mirrored2, 0.0, 1.0)).rgb * smoothstep(0.65, 1.0, luma(texture(uTex, clamp(mirrored2, 0.0, 1.0)).rgb));
    add += (g1 * 0.55 + g2 * 0.35) * ghostAmt * uColor * 0.8 * smoothstep(0.5, 1.0, luma(straightColor(src)) + 0.25);
    // Halo ring highlight.
    float ring = smoothstep(0.35, 0.5, length(vUv - 0.5)) * smoothstep(0.62, 0.5, length(vUv - 0.5));
    add += uColor * ring * ghostAmt * 0.12 * luma(src.rgb);
    add *= uP[0];
    col += add;
    float outA = max(resultA, min(1.0, luma(add) * 0.85));
    fragColor = mix(src, vec4(col * outA, outA), clamp(uP[3], 0.0, 1.0));
""",
        "mx3d.lightRays" to """
    vec2 center = vec2(uP[4], uP[5]);
    int n = int(clamp(12.0 * uQuality, 6.0, 26.0));
    vec2 delta = (center - vUv) * uP[2] / float(n);
    vec2 uv = vUv;
    float decay = 1.0;
    vec3 rays = vec3(0.0);
    for (int i = 0; i < 26; i++) {
        if (i >= n) break;
        uv += delta;
        vec3 s = texture(uTex, clamp(uv, 0.001, 0.999)).rgb;
        float bright = max(max(s.r, s.g), s.b) - uP[1];
        rays += s * max(bright, 0.0) * decay;
        decay *= uP[3];
    }
    rays /= float(n);
    vec3 add = rays * uP[0];
    col += add;
    float outA = max(resultA, min(1.0, luma(add) * 0.9));
    fragColor = mix(src, vec4(col * outA, outA), clamp(uP[6], 0.0, 1.0));
""",
        "mx3d.wave" to """
    float ang = radians(uP[3]);
    vec2 dir = vec2(cos(ang), sin(ang));
    float phase = dot(vUv, dir) * uP[1] * uP[2] + uP[4];
    vec2 uv = vUv + dir * sin(phase) * uP[0];
    vec4 sampled = texture(uTex, uv);
    fragColor = mix(src, sampled, clamp(uP[5], 0.0, 1.0));
""",
        "mx3d.ripple" to """
    vec2 center = vec2(uP[3], uP[4]);
    vec2 delta = vUv - center;
    float dist = length(delta * vec2(uResolution.x / uResolution.y, 1.0));
    float wave = sin(dist * uP[1] - uP[2]) * uP[0];
    vec2 dir = dist > 1e-5 ? delta / dist : vec2(0.0);
    vec4 sampled = texture(uTex, vUv + dir * wave * 0.35);
    fragColor = mix(src, sampled, clamp(uP[5], 0.0, 1.0));
""",
        "mx3d.displacement" to """
    float freq = uP[1] * uP[2];
    vec2 n = vec2(
        fbm(vUv * freq + vec2(uP[3], 0.0)),
        fbm(vUv * freq + vec2(23.1 + uP[3], 7.7))
    );
    vec2 uv = vUv + (n - 0.5) * uP[0] * 2.4;
    fragColor = mix(src, texture(uTex, uv), clamp(uP[4], 0.0, 1.0));
""",
        "mx3d.twirl" to """
    vec2 center = vec2(uP[2], uP[3]);
    vec2 delta = vUv - center;
    vec2 scaled = delta * vec2(uResolution.x / uResolution.y, 1.0);
    float dist = length(scaled);
    float fall = smoothstep(uP[1], 0.0, dist);
    vec2 uv = center + rotVec(delta, uP[0] * fall * fall);
    fragColor = mix(src, texture(uTex, uv), clamp(uP[4], 0.0, 1.0));
""",
        "mx3d.turbulence" to """
    float freq = uP[1] / max(0.1, uP[2]);
    vec2 p = vUv * freq;
    float evo = uP[3];
    vec2 q = vec2(fbm(p + vec2(0.0, evo)), fbm(p + vec2(5.2, 1.3 + evo)));
    vec2 r = vec2(fbm(p + 4.0 * q + vec2(1.7, 9.2) + evo), fbm(p + 4.0 * q + vec2(8.3, 2.8) - evo));
    vec2 uv = vUv + (r - 0.5) * uP[0] * 3.2;
    fragColor = mix(src, texture(uTex, uv), clamp(uP[4], 0.0, 1.0));
""",
        "mx3d.outline" to """
    float l0 = luma(straightColor(src));
    float edge = 0.0;
    float thick = max(1.0, uP[0]);
    for (int i = 0; i < 8; i++) {
        float ang = float(i) * 0.785398;
        vec2 off = vec2(cos(ang), sin(ang)) * uTexel * thick * uPx;
        float l = luma(straightColor(texture(uTex, vUv + off)));
        edge = max(edge, abs(l - l0));
    }
    float strength = smoothstep(uP[1], uP[1] * 2.2 + 0.001, edge);
    col = mix(col, uColor * uP[2], clamp(strength, 0.0, 1.0));
    fragColor = mix(src, premul(col, max(resultA, strength)), clamp(uP[3], 0.0, 1.0));
""",
        "mx3d.edgeDetection" to """
    vec2 e = uTexel * uPx;
    float tl = luma(straightColor(texture(uTex, vUv + vec2(-e.x, -e.y))));
    float t  = luma(straightColor(texture(uTex, vUv + vec2(0.0, -e.y))));
    float tr = luma(straightColor(texture(uTex, vUv + vec2(e.x, -e.y))));
    float ml = luma(straightColor(texture(uTex, vUv + vec2(-e.x, 0.0))));
    float mr = luma(straightColor(texture(uTex, vUv + vec2(e.x, 0.0))));
    float bl = luma(straightColor(texture(uTex, vUv + vec2(-e.x, e.y))));
    float b  = luma(straightColor(texture(uTex, vUv + vec2(0.0, e.y))));
    float br = luma(straightColor(texture(uTex, vUv + vec2(e.x, e.y))));
    float gx = -tl - 2.0 * ml - bl + tr + 2.0 * mr + br;
    float gy = -tl - 2.0 * t - tr + bl + 2.0 * b + br;
    float g = clamp(length(vec2(gx, gy)) * uP[0], 0.0, 1.0);
    g = smoothstep(uP[1], uP[1] + 0.35, g);
    fragColor = mix(src, vec4(vec3(g) * resultA, resultA), clamp(uP[2], 0.0, 1.0));
""",
        "mx3d.pixelation" to """
    float block = max(1.0, floor(uP[0] * uPx));
    vec2 uv = (floor(vUv * uResolution / block) + 0.5) * block / uResolution;
    fragColor = mix(src, texture(uTex, uv), clamp(uP[1], 0.0, 1.0));
""",
        "mx3d.chromaticAberration" to """
    float ang = radians(uP[1]);
    vec2 dir = vec2(cos(ang), sin(ang));
    vec2 off = (dir * 0.6 + (vUv - 0.5) * 1.2) * uP[0];
    vec4 cr = texture(uTex, vUv + off);
    vec4 cb = texture(uTex, vUv - off);
    vec3 rC = straightColor(cr);
    vec3 bC = straightColor(cb);
    col.r = rC.r;
    col.b = bC.b;
    float a = max(resultA, max(cr.a, cb.a));
    fragColor = mix(src, premul(col, resultA), clamp(uP[2], 0.0, 1.0));
""",
        "mx3d.posterization" to """
    float levels = max(2.0, floor(uP[0]));
    vec3 q = floor(max(col, vec3(0.0)) * levels + 0.5) / levels;
    col = mix(col, q, clamp(uP[1], 0.0, 1.0));
    fragColor = premul(col, resultA);
""",
        "mx3d.noise" to """
    vec2 pixel = vUv * uResolution;
    float scale = max(0.2, uP[1] * uPx);
    vec2 cell = floor(pixel / scale);
    float n1 = hash12(cell + vec2(uP[2] * 13.7, uP[2] * 7.3));
    float n2 = hash12(cell + vec2(uP[2] * 3.1 + 17.0, uP[2] * 11.9 + 5.0));
    float n3 = hash12(cell + vec2(uP[2] * 9.2 + 41.0, uP[2] * 2.3 + 29.0));
    vec3 noise = mix(vec3(n1), vec3(n1, n2, n3), 1.0 - clamp(uP[3], 0.0, 1.0));
    vec3 noisy = col + (noise - 0.5) * uP[0] * 1.4;
    vec3 blended = mix(col, noisy, clamp(uP[4], 0.0, 1.0));
    fragColor = premul(blended, resultA);
""",
        "mx3d.grain" to """
    float size = max(0.3, uP[1] * uPx);
    vec2 p = vUv * uResolution / size;
    float evo = uP[2];
    float n = vnoise(p + vec2(evo * 13.0, evo * 7.0)) * 0.6 + vnoise(p * 1.9 + vec2(evo * 5.0, 19.0)) * 0.4;
    float shadowWeight = 1.0 - clamp(luma(col), 0.0, 1.0) * 0.55;
    col += (n - 0.5) * uP[0] * 1.2 * shadowWeight;
    col = mix(col, col, clamp(uP[3], 0.0, 1.0));
    fragColor = premul(col, resultA);
""",
        "mx3d.proceduralTexture" to """
    float pattern = uP[0];
    float scale = max(0.5, uP[1]);
    float contrast = max(0.1, uP[3]);
    float evo = uP[4];
    vec2 p = vUv * vec2(uResolution.x / uResolution.y, 1.0) * scale;
    float value;
    if (pattern < 0.5) {
        value = mod(floor(p.x) + floor(p.y), 2.0);
    } else if (pattern < 1.5) {
        value = fbm(p + vec2(evo, evo * 0.6));
    } else {
        vec2 ip = floor(p);
        vec2 fp = fract(p);
        float md = 8.0;
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec2 g = vec2(float(x), float(y));
                vec2 o = vec2(hash12(ip + g), hash12(ip + g + 17.3));
                vec2 r = g + o - fp;
                md = min(md, dot(r, r));
            }
        }
        value = clamp(sqrt(md) * 1.4, 0.0, 1.0);
    }
    value = clamp((value - 0.5) * contrast + 0.5, 0.0, 1.0);
    vec3 pat = mix(uColor * value * 1.4, vec3(value), 0.15);
    vec3 result = mix(col, pat, clamp(uP[2], 0.0, 1.0));
    result = mix(col, result, clamp(uP[5], 0.0, 1.0));
    fragColor = premul(result, resultA);
""",
    )

    private val blurStyleTypes = setOf(
        "mx3d.motionBlur", "mx3d.directionalBlur", "mx3d.radialBlur", "mx3d.zoomBlur",
        "mx3d.rotationalBlur", "mx3d.swirlBlur", "mx3d.wave", "mx3d.ripple",
        "mx3d.displacement", "mx3d.twirl", "mx3d.turbulence", "mx3d.pixelation",
    )

    fun usesGenericBlend(typeId: String): Boolean = !blurStyleTypes.contains(typeId)

    /** Number of uP array elements the generated shader actually references. */
    fun usedParamCount(typeId: String, definedParams: Int): Int =
        if (usesGenericBlend(typeId)) (definedParams - 1).coerceAtLeast(1) else definedParams.coerceAtLeast(1)

    fun singlePassFragment(typeId: String): String? {
        val rawBody = SINGLE_PASS_BODIES[typeId] ?: return null
        val body = rawBody.replace("fragColor =", "return")
        return if (usesGenericBlend(typeId)) {
            EFFECT_HEADER +
                "vec4 effectBody(vec4 src, vec3 col, float resultA) {\n" + body + "\n    return src;\n}\n" +
                "void main() {\n" +
                "    vec4 src = texture(uTex, vUv);\n" +
                "    vec3 col = straightColor(src);\n" +
                "    float resultA = src.a;\n" +
                "    fragColor = mix(src, effectBody(src, col, resultA), clamp(uBlend, 0.0, 1.0));\n" +
                "}\n"
        } else {
            EFFECT_HEADER +
                "vec4 effectBody(vec4 src) {\n" + body + "\n    return src;\n}\n" +
                "void main() {\n" +
                "    vec4 src = texture(uTex, vUv);\n" +
                "    fragColor = effectBody(src);\n" +
                "}\n"
        }
    }

    fun hasSinglePass(typeId: String): Boolean = SINGLE_PASS_BODIES.containsKey(typeId)
}
