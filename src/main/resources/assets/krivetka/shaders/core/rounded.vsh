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

out vec4 vertexColor;
out vec2 localPos;
flat out vec2 halfSize;
flat out float radius;
flat out float param;
flat out int mode;

// UV0 = position relative to the rectangle centre (GUI px)
// UV2 = half size * 4, UV1.x = radius * 4, UV1.y = mode * 8192 + param * 4
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    localPos = UV0;
    halfSize = vec2(UV2) / 4.0;
    radius = float(UV1.x) / 4.0;
    mode = UV1.y / 8192;
    param = float(UV1.y - mode * 8192) / 4.0;
}
