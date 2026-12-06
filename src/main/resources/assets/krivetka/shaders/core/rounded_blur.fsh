#version 330

uniform sampler2D Sampler0;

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

// Rounded "frosted glass": samples the pre-blurred scene snapshot behind the fragment.
// param = downscale factor of the snapshot texture.
void main() {
    float d = sdRoundBox(localPos, halfSize, radius);
    float aa = max(fwidth(d), 0.0001);
    float a = clamp(0.5 - d / aa, 0.0, 1.0) * vertexColor.a;
    if (a <= 0.001) discard;
    vec2 uv = gl_FragCoord.xy / (vec2(textureSize(Sampler0, 0)) * max(param, 1.0));
    vec3 c = texture(Sampler0, uv).rgb;
    fragColor = vec4(c * vertexColor.rgb, a) * ColorModulator;
}
