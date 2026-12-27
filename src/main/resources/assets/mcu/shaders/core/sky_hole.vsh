#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location=0) in vec3 Position;

layout(location=0) out vec3 toward;

// TextureMat[1]: the middle of the box, from the eye, and how much nearer it is drawn: the picture is the same, and nothing is
// beyond what the game draws. TextureMat[2]: half its size.
void main() {
    toward = TextureMat[1].xyz + Position * TextureMat[2].xyz;
    gl_Position = ProjMat * ModelViewMat * vec4(toward * TextureMat[1].w, 1.0);
}
