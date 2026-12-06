#version 330

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
    mat4 TextureMat;
};
layout(std140) uniform Projection {
    mat4 ProjMat;
};

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec2 uv;
flat out vec4 c1;
flat out vec3 c2;
flat out vec3 c3;
flat out int style;
flat out float T;
flat out vec3 prm;
flat out float inten;

vec3 rgb565(int v) {
    v = v & 65535;
    return vec3(float((v >> 11) & 31) / 31.0, float((v >> 5) & 63) / 63.0, float(v & 31) / 31.0);
}

// Position.z = time (s), UV0 = position / rect height, UV1 = (style, background 565), UV2 = (colour2 565, intensity*1000)
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    uv = UV0;
    c1 = Color;
    T = Position.z;
    style = UV1.x;
    c3 = rgb565(UV1.y);
    c2 = rgb565(UV2.x);
    inten = float(UV2.y & 65535) / 1000.0;
    prm = Normal;
}
