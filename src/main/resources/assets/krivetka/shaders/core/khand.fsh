#version 330

uniform sampler2D InSampler;   // scene before the first-person hand
uniform sampler2D HandSampler; // scene with the hand / held item

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;  // mode, opacity, glow intensity, time
    vec3 ModelOffset;     // glow colour
    mat4 TextureMat;      // [0] metal, brightness, glow radius px, cosmic speed  [1] cosmic colour 1 + stars  [2] cosmic colour 2  [3] texel
};

in vec2 texCoord;
out vec4 fragColor;

float hash(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float fbm(vec2 p) { float v = 0.0, a = 0.5; for (int i = 0; i < 5; i++) { v += a * noise(p); p = p * 2.03 + 1.7; a *= 0.5; } return v; }

float maskAt(vec2 uv) {
    vec3 a = texture(InSampler, uv).rgb, b = texture(HandSampler, uv).rgb;
    vec3 d = abs(b - a);
    return smoothstep(0.006, 0.035, max(d.r, max(d.g, d.b)));
}

void main() {
    int mode = int(ColorModulator.x + 0.5);
    vec3 before = texture(InSampler, texCoord).rgb;
    vec3 hand = texture(HandSampler, texCoord).rgb;
    float m = maskAt(texCoord);
    float opacity = ColorModulator.y;
    float glowK = ColorModulator.z;
    float time = ColorModulator.w;
    float metal = TextureMat[0].x, bright = TextureMat[0].y, gr = TextureMat[0].z, cspeed = TextureMat[0].w;
    vec2 texel = TextureMat[3].xy;
    vec3 col = hand * bright;
    float lum = dot(hand, vec3(0.299, 0.587, 0.114));

    if (mode == 3) { // metallic
        float bands = 0.5 + 0.5 * sin((texCoord.x * 2.0 - texCoord.y * 5.0) * 6.0 + lum * 9.0 + time * 0.8);
        vec3 chrome = mix(vec3(0.18, 0.2, 0.24), vec3(1.0), smoothstep(0.15, 0.95, lum * 0.8 + bands * 0.45));
        chrome += pow(bands, 12.0) * 0.6;
        col = mix(col, chrome * mix(vec3(1.0), hand / max(lum, 0.05), 0.25) * bright, metal);
    } else if (mode == 5) { // cosmic
        vec2 p = texCoord * vec2(3.2, 1.8) * 2.0 + vec2(time * 0.03, time * 0.01) * cspeed;
        vec2 q = vec2(fbm(p), fbm(p + 5.2));
        float n = fbm(p + 3.0 * q + time * 0.02 * cspeed);
        vec3 neb = mix(TextureMat[1].rgb * 0.25, TextureMat[1].rgb, n * n * 1.8) + TextureMat[2].rgb * pow(q.x, 3.0) * 1.5;
        vec2 sp = texCoord * vec2(320.0, 180.0);
        float st = step(1.0 - TextureMat[1].w * 0.08, hash(floor(sp))) * (0.6 + 0.4 * sin(time * 3.0 + hash(floor(sp)) * 30.0));
        neb += vec3(st);
        col = neb * (0.35 + lum * 1.2) * bright;
    }

    vec3 outc = col;
    float a = m;
    if (mode == 1 || mode == 2) a = m * opacity;      // transparent / semi-transparent
    else a = m * max(opacity, 0.0);
    vec3 res = mix(before, outc, a);

    if (mode == 4 || mode == 5) { // glow around the hand
        float acc = 0.0, wsum = 0.0;
        for (int i = 0; i < 16; i++) {
            float ang = float(i) * 0.3927;
            vec2 dir = vec2(cos(ang), sin(ang)) * texel;
            for (int k = 1; k <= 3; k++) {
                float r = gr * float(k) / 3.0;
                float w = 1.0 / float(k);
                acc += maskAt(texCoord + dir * r) * w;
                wsum += w;
            }
        }
        float g = acc / wsum;
        float halo = g * (1.0 - m);
        vec3 gc = mode == 5 ? mix(ModelOffset, TextureMat[2].rgb, 0.5) : ModelOffset;
        res += gc * halo * glowK * 1.6;
        if (mode == 4) res = mix(res, res + gc * 0.25 * glowK, m);
    }
    fragColor = vec4(res, 1.0);
}
