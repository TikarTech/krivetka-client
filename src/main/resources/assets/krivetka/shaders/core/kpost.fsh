#version 330

uniform sampler2D InSampler;

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec2 texCoord;
out vec4 fragColor;

// ColorModulator: xy = blur direction, z = radius (blur) or alpha (overlay), w = mode
// mode 0 = copy, 1 = separable gaussian blur, 2 = overlay with alpha z
void main() {
    int mode = int(ColorModulator.w + 0.5);
    if (mode == 0) {
        fragColor = vec4(texture(InSampler, texCoord).rgb, 1.0);
        return;
    }
    if (mode == 2) {
        fragColor = vec4(texture(InSampler, texCoord).rgb, ColorModulator.z);
        return;
    }
    if (mode == 3) {
        // colour grade: x = filter, y = strength, z = vignette
        vec3 c = texture(InSampler, texCoord).rgb;
        vec3 g = c;
        float l = dot(c, vec3(0.299, 0.587, 0.114));
        int f = int(ColorModulator.x + 0.5);
        if (f == 1) g = vec3(l);
        else if (f == 2) g = vec3(l * 1.07, l * 0.87, l * 0.62) + vec3(0.06, 0.03, 0.0);
        else if (f == 3) g = c * vec3(1.10, 1.0, 0.85);
        else if (f == 4) g = c * vec3(0.88, 0.98, 1.12);
        else if (f == 5) g = mix(vec3(l), c, 1.6);
        else if (f == 6) { float k = clamp((l - 0.5) * 1.8 + 0.5, 0.0, 1.0); g = vec3(k); }
        else if (f == 7) g = mix(c, vec3(1.0), 0.18) + 0.04 * sin(texCoord.y * 3.14159);
        g = mix(c, clamp(g, 0.0, 1.0), ColorModulator.y);
        vec2 d = texCoord - 0.5;
        float v = 1.0 - ColorModulator.z * smoothstep(0.25, 0.75, length(d) * 1.2);
        fragColor = vec4(g * v, 1.0);
        return;
    }
    vec2 texel = 1.0 / vec2(textureSize(InSampler, 0));
    vec2 dir = ColorModulator.xy * texel;
    float radius = max(ColorModulator.z, 0.5);
    float sigma = max(radius * 0.5, 0.6);
    int r = int(ceil(radius));
    vec3 sum = vec3(0.0);
    float wsum = 0.0;
    for (int i = -r; i <= r; i++) {
        float o = float(i);
        float w = exp(-(o * o) / (2.0 * sigma * sigma));
        sum += texture(InSampler, texCoord + dir * o).rgb * w;
        wsum += w;
    }
    fragColor = vec4(sum / wsum, 1.0);
}
