#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 faceUv;
flat in int face;
flat in vec4 c1;
flat in vec3 c2;
flat in int style;
flat in float T;
flat in vec3 prm;

out vec4 fragColor;

vec3 faceDir(int f, vec2 uv) {
    vec2 a = uv * 2.0 - 1.0;
    if (f == 0) return vec3(1.0, a.y, a.x);
    if (f == 1) return vec3(-1.0, a.y, -a.x);
    if (f == 2) return vec3(a.x, 1.0, a.y);
    if (f == 3) return vec3(a.x, -1.0, -a.y);
    if (f == 4) return vec3(-a.x, a.y, 1.0);
    return vec3(a.x, a.y, -1.0);
}
float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float hash3(vec3 p) { p = fract(p * 0.3183099 + 0.1); p *= 17.0; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
float noise3(vec3 x) {
    vec3 i = floor(x), f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash3(i), hash3(i + vec3(1, 0, 0)), f.x), mix(hash3(i + vec3(0, 1, 0)), hash3(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash3(i + vec3(0, 0, 1)), hash3(i + vec3(1, 0, 1)), f.x), mix(hash3(i + vec3(0, 1, 1)), hash3(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
float fbm3(vec3 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise3(p); p = p * 2.02 + 3.1; a *= 0.5; } return v; }
float noise2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float fbm2(vec2 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise2(p); p = p * 2.03 + 1.7; a *= 0.5; } return v; }
float stars(vec2 uv, float n, float density) {
    vec2 p = uv * n + float(face) * 137.0;
    vec2 g = floor(p), f = fract(p);
    float h = hash(g);
    if (h > density) return 0.0;
    vec2 c = vec2(hash(g + 3.1), hash(g + 7.7)) * 0.8 + 0.1;
    float tw = 0.65 + 0.35 * sin(T * (1.0 + h * 3.0) + h * 50.0);
    return smoothstep(0.09, 0.0, length(f - c)) * tw * (0.5 + h / density);
}

void main() {
    vec3 d = normalize(faceDir(face, faceUv));
    float t = T;
    float inten = 0.4 + (prm.y + 1.0) * 0.8;
    vec3 A = c1.rgb, B = c2;
    vec3 col;
    float up = d.y;
    if (style == 0) { // Aurora
        col = mix(vec3(0.01, 0.015, 0.04), B * 0.35, clamp(1.0 - up, 0.0, 1.0) * 0.6);
        col += vec3(stars(faceUv, 140.0, 0.08) + stars(faceUv, 60.0, 0.03));
        if (up > 0.0) {
            vec2 p = d.xz / (up + 0.15);
            for (int i = 0; i < 3; i++) {
                float fi = float(i);
                float x = p.x * 0.7 + fi * 1.9;
                float cz = 0.6 * sin(x * 0.9 + t * 0.12 + fi) + 0.3 * (fbm2(vec2(x * 0.6, t * 0.03 + fi)) - 0.5) + fi * 0.35 - 0.3;
                float dd = p.y - cz;
                float band = exp(-dd * dd * 9.0) * smoothstep(0.0, 0.3, up);
                float rays = 0.55 + 0.45 * noise2(vec2(x * 14.0, t * 0.25 + fi * 5.0));
                col += mix(A, B, clamp(dd + 0.5, 0.0, 1.0)) * band * rays * 0.6 * inten;
            }
        }
    } else if (style == 1) { // Nebula
        vec3 q = d * 2.2 + vec3(t * 0.004);
        float n = fbm3(q + 2.0 * vec3(fbm3(q + 1.3), fbm3(q + 7.1), 0.0));
        float m = fbm3(q * 1.7 + 5.0);
        col = vec3(0.01, 0.008, 0.02) + A * pow(n, 2.5) * 1.8 * inten + B * pow(m, 3.0) * 1.4 * inten;
        col += vec3(stars(faceUv, 160.0, 0.07) + stars(faceUv, 70.0, 0.025));
    } else if (style == 2) { // Galaxy (milky way band)
        vec3 n = normalize(vec3(0.35, 0.75, 0.55));
        float bd = dot(d, n);
        float band = exp(-bd * bd * 14.0);
        float dust = fbm3(d * 6.0 + t * 0.002);
        float lanes = smoothstep(0.45, 0.75, fbm3(d * 11.0 + 9.0));
        col = vec3(0.006, 0.008, 0.02);
        col += mix(B, A, dust) * band * (0.35 + dust) * (1.0 - lanes * 0.7) * 1.1 * inten;
        col += vec3(1.0, 0.92, 0.8) * exp(-length(d - normalize(vec3(-0.6, 0.35, 0.7))) * 6.0) * band * 0.8 * inten;
        col += vec3(stars(faceUv, 180.0, 0.05 + band * 0.25) + stars(faceUv, 80.0, 0.03));
    } else if (style == 3) { // End beams
        col = mix(vec3(0.05, 0.01, 0.09), vec3(0.0, 0.0, 0.01), clamp(up * 0.8 + 0.3, 0.0, 1.0));
        float az = atan(d.z, d.x);
        float beams = pow(noise2(vec2(az * 9.0, t * 0.15)), 6.0) * 2.2 + pow(noise2(vec2(az * 23.0 + 4.0, t * 0.22)), 10.0) * 2.0;
        col += mix(A, B, noise2(vec2(az * 3.0, 1.0))) * beams * exp(-abs(up) * 2.2) * inten;
        col += A * exp(-abs(up) * 10.0) * 0.35 * inten;
        col += vec3(stars(faceUv, 120.0, 0.05)) * 0.6;
    } else if (style == 4) { // Caustics (under water)
        vec2 p = d.xz / (abs(up) + 0.25) * 2.0;
        vec2 i = p;
        float c = 1.0;
        for (int n = 0; n < 4; n++) {
            float tt = t * 0.3 * (1.0 - (3.5 / float(n + 1)));
            i = p + vec2(cos(tt - i.x) + sin(tt + i.y), sin(tt - i.y) + cos(tt + i.x));
            c += 1.0 / length(vec2(p.x / (sin(i.x + tt) / 0.005), p.y / (cos(i.y + tt) / 0.005)));
        }
        c /= 4.0;
        c = 1.17 - pow(c, 1.4);
        float v = clamp(pow(abs(c), 8.0), 0.0, 1.4);
        col = mix(B * 0.25, B * 0.9, clamp(up * 0.5 + 0.5, 0.0, 1.0)) + A * v * 0.5 * inten * smoothstep(-0.2, 0.6, up);
        col += A * pow(max(0.0, sin(atan(d.z, d.x) * 14.0 + sin(t * 0.2) * 2.0)), 8.0) * smoothstep(0.0, 1.0, up) * 0.12 * inten;
    } else if (style == 5) { // Sunset clouds
        vec3 sun = normalize(vec3(0.0, 0.08, 1.0));
        float s = max(dot(d, sun), 0.0);
        col = mix(A * 1.1, B * 0.5, clamp(up * 1.6, 0.0, 1.0)) + vec3(1.0, 0.85, 0.6) * pow(s, 60.0) * 1.2 + A * pow(s, 6.0) * 0.4;
        if (up > 0.0) {
            vec2 p = d.xz / (up + 0.1) * 0.6 + vec2(t * 0.01, 0.0);
            float cl = smoothstep(0.45, 0.8, fbm2(p * 1.4));
            col = mix(col, mix(B * 0.8, A * 1.3 + 0.2, pow(s, 3.0)), cl * smoothstep(0.0, 0.25, up) * 0.85);
        }
        col *= inten * 0.9 + 0.1;
    } else if (style == 6) { // Deep space with planet
        col = vec3(0.004, 0.005, 0.012) + A * pow(fbm3(d * 2.5), 3.0) * 0.5 * inten;
        col += vec3(stars(faceUv, 200.0, 0.06) + stars(faceUv, 90.0, 0.03) + stars(faceUv, 40.0, 0.012));
        vec3 pc = normalize(vec3(0.6, 0.35, -0.7));
        float pd = acos(clamp(dot(d, pc), -1.0, 1.0));
        float R = 0.22;
        if (pd < R) {
            float k = pd / R;
            vec3 lightDir = normalize(vec3(-0.5, 0.4, 0.3));
            float sh = clamp(1.0 - k * k, 0.0, 1.0);
            float bands = 0.5 + 0.5 * sin(dot(d, vec3(0.0, 1.0, 0.3)) * 60.0 + fbm3(d * 20.0) * 3.0);
            col = mix(B * 0.2, mix(B, A, bands), sqrt(sh)) * (0.25 + 0.75 * clamp(dot(d - pc, lightDir) * 6.0 + 0.6, 0.0, 1.0)) * inten;
        }
        col += A * exp(-abs(pd - R) * 70.0) * 0.6 * inten;
    } else { // 7 Pink dream
        col = mix(A * 1.05, B * 0.95, clamp(up * 0.8 + 0.4, 0.0, 1.0));
        if (up > -0.1) {
            vec2 p = d.xz / (abs(up) + 0.15) * 0.5 + vec2(t * 0.008, t * 0.003);
            float cl = smoothstep(0.4, 0.85, fbm2(p * 1.6));
            col = mix(col, vec3(1.0, 0.95, 0.98), cl * 0.55);
        }
        col += vec3(stars(faceUv, 90.0, 0.03)) * 0.5;
        col *= inten * 0.8 + 0.2;
    }
    float fade = prm.z > 0.0 ? smoothstep(-0.12, prm.z * 0.6, up) : 1.0;
    float op = clamp(prm.x * 0.5 + 0.5, 0.0, 1.0);
    fragColor = vec4(clamp(col, 0.0, 1.0), op * fade * c1.a) * ColorModulator;
}
