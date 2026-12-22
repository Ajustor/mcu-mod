#version 330
#extension GL_ARB_separate_shader_objects : require

// The other side was rendered at the size of the screen, through the same lens: each pixel shows its twin.
uniform sampler2D Sampler0;

layout(location=0) out vec4 fragColor;

void main() {
    fragColor = vec4(texelFetch(Sampler0, ivec2(gl_FragCoord.xy), 0).rgb, 1.0);
}
