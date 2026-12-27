#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location=0) in vec3 Position;
layout(location=1) in vec4 Color;
layout(location=2) in vec2 UV0;
layout(location=3) in ivec2 UV1;
layout(location=4) in ivec2 UV2;
layout(location=5) in vec3 Normal;

layout(location=0) out vec4 light;
layout(location=1) out vec2 at;
layout(location=2) out vec4 struck;
layout(location=3) out float slant;

void main() {
    vec3 p = Position + ModelOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(p, 1.0);
    light = Color;
    at = UV0;
    // Where it was struck and how long ago; what it has left.
    struck = vec4(vec2(UV1) / 256.0, float(UV2.x) / 16.0, float(UV2.y) / 240.0);
    slant = 1.0 - abs(dot(normalize(p), normalize(Normal)));
}
