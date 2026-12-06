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

out vec2 faceUv;
flat out int face;
flat out vec4 c1;
flat out vec3 c2;
flat out int style;
flat out float T;
flat out vec3 prm;

vec3 rgb565(int v) {
    v = v & 65535;
    return vec3(float((v >> 11) & 31) / 31.0, float((v >> 5) & 63) / 63.0, float(v & 31) / 31.0);
}

// UV0.x = face * 2 + u, UV1 = (style, colour2 565), UV2 = time*20 (low 15 bits, high bits), Normal = (opacity, intensity, horizon fade)
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    face = int(floor(UV0.x / 2.0 + 0.25));
    faceUv = vec2(UV0.x - float(face) * 2.0, UV0.y);
    c1 = Color;
    c2 = rgb565(UV1.y);
    style = UV1.x;
    T = float((UV2.x & 32767) + (UV2.y & 32767) * 32768) / 20.0;
    prm = Normal;
}
