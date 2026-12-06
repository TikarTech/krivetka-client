#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};

in vec4 vertexColor;
in vec2 localPos;
flat in vec2 halfSize;
flat in float radius;
flat in float param;
flat in int mode;

out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    float d = sdRoundBox(localPos, halfSize, radius);
    float aa = max(fwidth(d), 0.0001);
    float a;
    if (mode == 0) {            // filled, anti-aliased edge
        a = clamp(0.5 - d / aa, 0.0, 1.0);
    } else if (mode == 1) {     // outline of thickness param
        a = clamp(0.5 - d / aa, 0.0, 1.0) * clamp(0.5 + (d + param) / aa, 0.0, 1.0);
    } else {                    // soft shadow / glow, param = softness
        float s = max(param, 0.5);
        a = 1.0 - smoothstep(-s, s, d);
        a = a * a;
    }
    vec4 c = vertexColor;
    c.a *= a;
    if (c.a <= 0.001) discard;
    fragColor = c * ColorModulator;
}
