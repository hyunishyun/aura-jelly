package com.hyun.aurajelly.render

/**
 * GLSL ES 300 es shaders ported 1:1 from docs/superpowers/specs/reference/jellyfish_webgl_preview.html.
 */
object JellyShaders {

    const val BELL_VS = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNorm;
layout(location=2) in vec2 aUv;

uniform mat4 uProj;
uniform mat4 uModel;
uniform float uTime;
uniform float uPhase;
uniform float uIsInner;

out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;

void main() {
    vec3 p = aPos;
    vec3 n = aNorm;
    float v = aUv.y;
    float u = aUv.x;

    float wave = sin(uPhase - v * 2.15);
    float contr = pow(0.5 + 0.5 * wave, 1.6);

    float radialScale = mix(1.04, 0.78, contr * smoothstep(0.15, 1.0, v));
    float scallop = sin(u * 6.2831853 * 16.0) * 0.028 * smoothstep(0.55, 1.0, v);
    float silkWave = sin(u * 6.2831853 * 4.0 + uTime * 0.9) * 0.025 * smoothstep(0.45, 1.0, v);

    p.xz *= (radialScale + scallop + silkWave);
    p.y += contr * 0.14 * (1.0 - v) - contr * 0.08 * smoothstep(0.6, 1.0, v);
    p.y += sin(u * 6.2831853 * 8.0 + uTime * 1.1) * 0.018 * smoothstep(0.7, 1.0, v);

    if (uIsInner > 0.5) {
        float ruffle = sin(u * 6.2831853 * 14.0 + uTime * 1.3 + v * 6.0) * 0.045 * smoothstep(0.2, 1.0, v);
        p.xz *= (1.0 + ruffle);
    }

    vec4 wp = uModel * vec4(p, 1.0);
    vWorldPos = wp.xyz;
    vNormal = normalize(mat3(uModel) * n);
    vUv = aUv;
    gl_Position = uProj * wp;
}
"""

    const val BELL_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;

uniform vec3 uCamPos;
uniform vec3 uHeadCol;
uniform vec3 uMidCol;
uniform vec3 uCoreCol;
uniform float uTime;
uniform float uPhase;
uniform float uAlpha;
uniform float uIsInner;

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    float ndv = abs(dot(N, V));
    float fresnel = pow(1.0 - ndv, 2.35);

    float u = vUv.x;
    float v = vUv.y;

    if (uIsInner > 0.5) {
        float n1 = noise(vec2(u * 18.0, v * 8.0 - uTime * 0.25));
        float n2 = noise(vec2(u * 36.0 + 3.1, v * 16.0 + uTime * 0.18));
        float cloud = smoothstep(0.28, 0.85, n1 * 0.65 + n2 * 0.35);
        float pulse = 0.82 + 0.18 * sin(uPhase - 0.6);
        float edgeMask = smoothstep(0.05, 0.35, v) * smoothstep(1.0, 0.62, v);
        float intensity = (0.14 + 0.52 * cloud + 0.45 * fresnel) * edgeMask * pulse;
        vec3 col = mix(uMidCol, uCoreCol, 0.65 + 0.35 * cloud);
        float a = intensity * 0.36 * uAlpha;
        fragColor = vec4(col * a, a);
        return;
    }

    float ribAngle = u * 6.2831853 * 24.0;
    float fineRibs = pow(0.5 + 0.5 * cos(ribAngle + sin(v * 8.0) * 0.35), 4.0);
    float majorRibs = pow(0.5 + 0.5 * cos(u * 6.2831853 * 8.0), 6.0);
    float ribMask = smoothstep(0.12, 0.65, v) * (1.0 - 0.15 * smoothstep(0.92, 1.0, v));

    float rimBand = smoothstep(0.76, 0.96, v) * smoothstep(1.02, 0.94, v);
    float doubleRim = smoothstep(0.88, 0.97, v);
    float speck = pow(noise(vec2(u * 68.0, v * 32.0 + uTime * 0.08)), 6.0) * smoothstep(0.85, 0.15, v);

    vec3 L = normalize(vec3(0.45, 0.85, 0.55));
    vec3 H = normalize(L + V);
    float spec = pow(max(dot(N, H), 0.0), 46.0) * smoothstep(0.9, 0.1, v);

    float body = 0.045 + 0.78 * fresnel + 0.24 * fineRibs * ribMask + 0.18 * majorRibs * ribMask;
    body += 0.34 * rimBand + 0.28 * doubleRim + 0.55 * speck + 0.42 * spec;

    vec3 col = mix(uHeadCol, uMidCol, smoothstep(0.45, 1.0, v) * 0.42);
    col = mix(col, vec3(1.0), clamp(spec * 0.85 + fresnel * 0.32 + speck * 0.6, 0.0, 1.0));

    float alpha = clamp(body * 0.48 * uAlpha, 0.0, 0.95);
    fragColor = vec4(col * alpha, alpha);
}
"""

    const val ARM_VS = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNorm;
layout(location=2) in vec2 aUv;

uniform mat4 uProj;
out vec3 vWorldPos;
out vec3 vNormal;
out vec2 vUv;

void main() {
    vWorldPos = aPos;
    vNormal = normalize(aNorm);
    vUv = aUv;
    gl_Position = uProj * vec4(aPos, 1.0);
}
"""

    const val ARM_FS = """#version 300 es
precision highp float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec2 vUv;

uniform vec3 uCamPos;
uniform vec3 uHeadCol;
uniform vec3 uMidCol;
uniform vec3 uTailCol;
uniform float uTime;
uniform float uAlpha;

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

void main() {
    vec3 N = normalize(vNormal);
    vec3 V = normalize(uCamPos - vWorldPos);
    float foldGlow = pow(1.0 - abs(dot(N, V)), 1.75);

    float w = abs(vUv.x);
    float t = vUv.y;

    float laceNoise = noise(vec2(t * 42.0 - uTime * 0.4, vUv.x * 6.0));
    float microLace = noise(vec2(t * 95.0, vUv.x * 14.0));
    float laceCut = 0.96 - 0.14 * laceNoise - 0.06 * microLace;
    if (w > laceCut) discard;

    float distToEdge = clamp((laceCut - w) / 0.24, 0.0, 1.0);
    float frillHighlight = pow(1.0 - distToEdge, 2.8);

    float silkVeins = 0.5 + 0.5 * sin(w * 18.0 + t * 24.0 + laceNoise * 3.5);
    float spineGlow = exp(-w * w * 14.0) * 0.26 * (1.0 - t * 0.5);
    float lengthFade = smoothstep(0.0, 0.07, t) * pow(1.0 - smoothstep(0.58, 1.0, t), 1.35);

    vec3 gradCol = mix(uHeadCol, uMidCol, smoothstep(0.06, 0.44, t));
    gradCol = mix(gradCol, uTailCol, smoothstep(0.36, 0.88, t));

    vec3 col = mix(gradCol, vec3(1.0, 0.97, 1.0), clamp(frillHighlight * 0.48 + foldGlow * 0.30, 0.0, 0.72));

    float density = (0.07 + 0.11 * silkVeins + spineGlow + 0.52 * foldGlow + 0.82 * frillHighlight) * lengthFade;
    float alpha = clamp(density * 0.44 * uAlpha, 0.0, 0.92);
    fragColor = vec4(col * alpha, alpha);
}
"""

    const val TENTACLE_VS = """#version 300 es
precision highp float;
layout(location=0) in vec3 aPos;
layout(location=1) in vec2 aUv;

uniform mat4 uProj;
out vec2 vUv;

void main() {
    vUv = aUv;
    gl_Position = uProj * vec4(aPos, 1.0);
}
"""

    const val TENTACLE_FS = """#version 300 es
precision highp float;
in vec2 vUv;

uniform vec3 uHeadCol;
uniform vec3 uMidCol;
uniform vec3 uTailCol;
uniform float uAlpha;

out vec4 fragColor;

void main() {
    float w = abs(vUv.x);
    float t = vUv.y;

    float core = exp(-w * w * 5.2);
    float lengthFade = smoothstep(0.0, 0.05, t) * pow(1.0 - t, 1.45);

    vec3 col = mix(uHeadCol, uMidCol, smoothstep(0.08, 0.45, t));
    col = mix(col, uTailCol, smoothstep(0.40, 0.92, t));
    col = mix(col, vec3(1.0), core * 0.25);

    float a = core * lengthFade * 0.42 * uAlpha;
    fragColor = vec4(col * a, a);
}
"""

    const val QUAD_VS = """#version 300 es
precision highp float;
const vec2 POS[4] = vec2[4](vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(-1.0, 1.0), vec2(1.0, 1.0));
out vec2 vUv;
void main() {
    vUv = POS[gl_VertexID] * 0.5 + 0.5;
    gl_Position = vec4(POS[gl_VertexID], 0.0, 1.0);
}
"""

    const val BLUR_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uTex;
uniform vec2 uDir;
out vec4 fragColor;
void main() {
    const float W[5] = float[5](0.227027, 0.1945946, 0.1216216, 0.054054, 0.016216);
    vec4 sum = texture(uTex, vUv) * W[0];
    for (int i = 1; i < 5; i++) {
        vec2 off = uDir * float(i) * 2.2;
        sum += texture(uTex, vUv + off) * W[i];
        sum += texture(uTex, vUv - off) * W[i];
    }
    fragColor = sum;
}
"""

    const val COMPOSITE_FS = """#version 300 es
precision highp float;
in vec2 vUv;
uniform sampler2D uScene;
uniform sampler2D uBloom;
out vec4 fragColor;
void main() {
    vec4 s = texture(uScene, vUv);
    vec4 b = texture(uBloom, vUv);
    vec3 rgb = s.rgb + b.rgb * 0.72;
    rgb = rgb / (1.0 + rgb * 0.32);
    float lum = max(rgb.r, max(rgb.g, rgb.b));
    float a = clamp(max(lum, max(s.a, b.a * 0.65)), 0.0, 1.0);
    fragColor = vec4(rgb, a);
}
"""
}
