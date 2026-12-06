#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 uv;
flat in vec4 c1;
flat in vec3 c2;
flat in vec3 c3;
flat in int style;
flat in float T;
flat in vec3 prm;
flat in float inten;

out vec4 fragColor;

float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) { v += a * noise(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }
    return v;
}
float stars(vec2 p, float density) {
    vec2 g = floor(p), f = fract(p);
    float h = hash(g);
    if (h > density) return 0.0;
    vec2 c = vec2(hash(g + 3.1), hash(g + 7.7));
    float d = length(f - c);
    float tw = 0.6 + 0.4 * sin(T * (1.0 + h * 3.0) + h * 40.0);
    return smoothstep(0.08, 0.0, d) * tw;
}
float contour(float f, float lw) {
    float g = abs(fract(f - 0.5) - 0.5) / max(fwidth(f), 0.0001);
    return 1.0 - min(g / lw, 1.0);
}

void main() {
    float sc = exp2(prm.x);
    float sp = exp2(prm.y * 2.0);
    float lw = 0.6 + max(prm.z, 0.0) * 2.5;
    float t = T * sp;
    vec2 p = uv * sc;
    vec3 col = c3;
    float alpha = 1.0;

    if (style == 0 || style == 1) {           // Topography / Topography Neon
        vec2 q = p * 1.6 + vec2(t * 0.020, t * 0.013);
        float h = fbm(q + 0.6 * vec2(fbm(q * 0.7 + t * 0.01), fbm(q * 0.7 + 4.0)));
        float f = h * 16.0;
        float l = contour(f, lw);
        float major = contour(f / 5.0, lw * 1.2);
        if (style == 0) {
            col = c3 * (0.85 + 0.4 * h);
            col = mix(col, c1.rgb, l * 0.55 * inten + major * 0.35 * inten);
        } else {
            vec3 lc = mix(c1.rgb, c2, smoothstep(0.3, 0.75, h));
            float g = abs(fract(f - 0.5) - 0.5) / max(fwidth(f), 0.0001);
            col = c3 * 0.6 + lc * (l * 0.9 + exp(-g * 0.25) * 0.35) * inten + lc * major * 0.5 * inten;
        }
    } else if (style == 2) {                  // Flow waves
        float f = uv.y * 14.0 * sc + sin(uv.x * 3.0 + t * 0.5) * 0.9 + fbm(uv * 2.0 + t * 0.05) * 2.5;
        float l = contour(f, lw);
        vec3 lc = mix(c1.rgb, c2, uv.x / 1.8);
        col = c3 * (0.8 + 0.3 * uv.y) + lc * l * 0.7 * inten;
    } else if (style == 3) {                  // Aurora
        col = mix(c3 * 1.4, c3 * 0.4, uv.y);
        col += vec3(stars(uv * 90.0, 0.08)) * 0.8 * (1.0 - uv.y);
        for (int i = 0; i < 3; i++) {
            float fi = float(i);
            float x = uv.x * (1.2 + fi * 0.3) / sc + fi * 3.7;
            float cy = 0.38 + fi * 0.08 + 0.12 * sin(x * 2.0 + t * 0.25 + fi) + 0.10 * (fbm(vec2(x * 2.5, t * 0.06 + fi)) - 0.5);
            float d = uv.y - cy;
            float band = exp(-d * d * 60.0) * (d < 0.0 ? 1.0 : exp(-d * 8.0));
            float rays = 0.55 + 0.45 * noise(vec2(x * 30.0, t * 0.4 + fi * 9.0));
            vec3 ac = mix(c1.rgb, c2, clamp(-d * 5.0 + 0.5, 0.0, 1.0));
            col += ac * band * rays * 0.75 * inten;
        }
    } else if (style == 4) {                  // Nebula
        vec2 q = vec2(fbm(p * 1.3 + t * 0.02), fbm(p * 1.3 + vec2(5.2, 1.3) - t * 0.015));
        float n = fbm(p * 1.3 + 3.5 * q);
        col = c3 * 0.5 + c1.rgb * n * n * 1.7 * inten + c2 * pow(q.x, 3.0) * 1.4 * inten;
        col += vec3(stars(uv * 110.0, 0.06) + stars(uv * 47.0 + 3.0, 0.03)) * 0.9;
    } else if (style == 5) {                  // Galaxy
        vec2 c = uv - vec2(0.889, 0.5);
        float r = length(c) / sc;
        float a = atan(c.y, c.x);
        float arms = pow(0.5 + 0.5 * cos(2.0 * a - log(r + 0.001) * 5.0 + t * 0.12), 3.0);
        float dust = fbm(vec2(a * 2.0 + t * 0.05, r * 6.0));
        float g = arms * exp(-r * 3.0) * (0.5 + dust);
        col = c3 * 0.35 + mix(c2, c1.rgb, clamp(r * 2.5, 0.0, 1.0)) * g * 1.6 * inten;
        col += vec3(1.0, 0.92, 0.8) * exp(-r * 18.0) * 1.2 * inten;
        col += vec3(stars(uv * 120.0, 0.05)) * 0.7;
    } else if (style == 6) {                  // Synthwave grid
        float hz = 0.56;
        if (uv.y < hz) {
            col = mix(c3 * 0.5, c1.rgb * 0.45, uv.y / hz);
            vec2 sc2 = uv - vec2(0.889, hz - 0.17);
            float sd = length(sc2);
            float sun = smoothstep(0.205, 0.2, sd);
            float stripes = step(0.5, fract((uv.y - hz) * 40.0)) + step(uv.y, hz - 0.25);
            col = mix(col, mix(c2, c1.rgb, (uv.y - (hz - 0.37)) / 0.37), sun * clamp(stripes, 0.0, 1.0));
            col += c2 * exp(-sd * 6.0) * 0.25 * inten;
            col += vec3(stars(uv * 80.0, 0.05)) * 0.6 * (1.0 - sun);
        } else {
            float d = uv.y - hz + 0.001;
            vec2 g = vec2((uv.x - 0.889) / d * 0.25, 0.25 / d + t * 0.6);
            float lx = contour(g.x * 2.0 * sc, lw), ly = contour(g.y * sc, lw);
            col = c3 * 0.3 + c1.rgb * max(lx, ly) * inten * smoothstep(0.0, 0.08, d) + c2 * exp(-d * 30.0) * 0.6;
        }
    } else if (style == 7) {                  // Caustics (shrimp reef)
        vec2 q = p * 5.0 - 250.0;
        vec2 i = q;
        float c = 1.0;
        for (int n = 0; n < 4; n++) {
            float tt = t * 0.35 * (1.0 - (3.5 / float(n + 1)));
            i = q + vec2(cos(tt - i.x) + sin(tt + i.y), sin(tt - i.y) + cos(tt + i.x));
            c += 1.0 / length(vec2(q.x / (sin(i.x + tt) / 0.005), q.y / (cos(i.y + tt) / 0.005)));
        }
        c /= 4.0;
        c = 1.17 - pow(c, 1.4);
        float v = pow(abs(c), 8.0);
        col = mix(c3 * 1.3, c3 * 0.35, uv.y) + c1.rgb * clamp(v, 0.0, 1.5) * 0.55 * inten * (1.0 - uv.y * 0.6);
        float rays = pow(max(0.0, sin(uv.x * 9.0 + sin(t * 0.3) * 0.5 + uv.y * 2.0)), 6.0) * (1.0 - uv.y);
        col += c2 * rays * 0.15 * inten;
    } else if (style == 8) {                  // Plasma
        float v = sin(p.x * 4.0 + t) + sin(p.y * 5.0 - t * 0.7) + sin((p.x + p.y) * 3.0 + t * 0.5) + sin(length(p - vec2(0.9, 0.5)) * 8.0 - t);
        v = v * 0.25 + 0.5;
        col = mix(mix(c3, c1.rgb, smoothstep(0.2, 0.6, v)), c2, smoothstep(0.6, 1.0, v));
        col = mix(c3, col, inten);
    } else if (style == 9) {                  // Hex pulse
        vec2 q = p * 9.0;
        vec2 r = vec2(1.0, 1.7320508);
        vec2 h = r * 0.5;
        vec2 a = mod(q, r) - h, b = mod(q - h, r) - h;
        vec2 gv = dot(a, a) < dot(b, b) ? a : b;
        vec2 id = q - gv;
        float edge = 0.5 - max(abs(gv.x) * 0.866 + abs(gv.y) * 0.5, abs(gv.y));
        float pulse = 0.5 + 0.5 * sin(length(id) * 0.6 - t * 1.5 + hash(floor(id * 10.0)) * 2.0);
        float l = smoothstep(0.06 * lw, 0.0, edge);
        col = c3 + mix(c1.rgb, c2, pulse) * (l * 0.6 + pulse * 0.12) * inten;
    } else if (style == 10) {                 // Warp starfield
        vec2 c = (uv - vec2(0.889, 0.5));
        col = c3 * 0.4;
        for (int i = 0; i < 4; i++) {
            float fi = float(i);
            float z = fract(t * 0.08 + fi * 0.25);
            float s = stars(c * mix(40.0, 4.0, z) * sc + fi * 13.0, 0.15);
            col += mix(c1.rgb, c2, fi / 3.0) * s * smoothstep(0.0, 0.4, z) * (1.0 - z) * 2.0 * inten;
        }
        col += c1.rgb * exp(-length(c) * 4.0) * 0.15;
    } else if (style == 11) {                 // Halftone dots
        vec2 q = p * 28.0;
        vec2 g = fract(q) - 0.5;
        vec2 id = floor(q);
        float w = 0.5 + 0.5 * sin(id.x * 0.25 + id.y * 0.18 - t * 1.2) * cos(id.y * 0.12 + t * 0.4);
        float d = length(g);
        float dot1 = smoothstep(0.42 * w + 0.03, 0.40 * w, d);
        col = c3 + mix(c1.rgb, c2, uv.x / 1.8) * dot1 * 0.65 * inten;
    } else if (style == 12) {                 // Space horizon (loading)
        col = c3 * 0.25 + vec3(stars(uv * 130.0, 0.06) + stars(uv * 60.0 + 5.0, 0.03)) * 0.9;
        vec2 ec = vec2(0.889, 2.25);
        float R = 1.85;
        float d = length(uv - ec) - R;
        float rim = exp(-abs(d) * 28.0);
        float halo = exp(-max(d, 0.0) * 7.0);
        vec3 atm = mix(c1.rgb, c2, clamp((uv.x - 0.2) / 1.4, 0.0, 1.0));
        if (d < 0.0) {
            float land = fbm(uv * 9.0 + vec2(t * 0.01, 0.0));
            col = mix(vec3(0.01, 0.015, 0.03), atm * 0.12, exp(d * 9.0)) + vec3(1.0, 0.75, 0.4) * step(0.72, land) * 0.08 * exp(d * 6.0);
        }
        col += atm * (rim * 1.3 + halo * 0.35) * inten;
        float sunx = 0.889 + 0.5 * sin(t * 0.03);
        col += vec3(1.0, 0.9, 0.75) * exp(-length((uv - vec2(sunx, 0.41)) * vec2(1.0, 6.0)) * 9.0) * 0.6 * inten;
    } else {                                  // 13 Liquid gradient
        vec2 b1 = vec2(0.5 + 0.4 * sin(t * 0.21), 0.3 + 0.25 * cos(t * 0.17));
        vec2 b2 = vec2(1.3 + 0.35 * cos(t * 0.19), 0.7 + 0.2 * sin(t * 0.23));
        vec2 b3 = vec2(0.9 + 0.5 * sin(t * 0.13 + 2.0), 0.5 + 0.35 * sin(t * 0.11));
        float w1 = exp(-length(uv - b1) * 3.0 / sc), w2 = exp(-length(uv - b2) * 3.0 / sc), w3 = exp(-length(uv - b3) * 4.0 / sc);
        col = c3 * 0.6 + (c1.rgb * w1 + c2 * w2 + mix(c1.rgb, c2, 0.5) * w3 * 0.8) * inten;
        col += (hash(uv * 900.0 + fract(T)) - 0.5) * 0.03;
    }
    fragColor = vec4(clamp(col, 0.0, 1.0), alpha * c1.a) * ColorModulator;
}
