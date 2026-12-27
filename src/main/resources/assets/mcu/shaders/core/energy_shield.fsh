#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

// The shield somebody carries: the same net as a dome, at arm's length. at: in blocks on its surface, x around, y up; its rim at 1 in light.a.
layout(location=0) in vec4 light;
layout(location=1) in vec2 at;
layout(location=2) in vec4 struck;
layout(location=3) in float slant;

layout(location=0) out vec4 fragColor;

vec2 hexagon(vec2 p) {
    const vec2 s = vec2(1.0, 1.7320508);
    vec4 c = floor(vec4(p, p - vec2(0.5, 1.0)) / s.xyxy) + 0.5;
    vec4 h = vec4(p - c.xy * s, p - (c.zw + 0.5) * s);
    vec4 near = dot(h.xy, h.xy) < dot(h.zw, h.zw) ? vec4(h.xy, c.xy) : vec4(h.zw, c.zw + 9.73);
    vec2 a = abs(near.xy);
    return vec2(0.5 - max(dot(a, s * 0.5), a.x), fract(sin(dot(near.zw, vec2(12.9898, 78.233))) * 43758.5453));
}

void main() {
    float time = GameTime * 1200.0, left = struck.w;
    vec2 cell = hexagon(at * 5.5);
    float pixel = max(fwidth(at.y) * 5.5, 0.01);
    float side = 1.0 - smoothstep(0.02, 0.05 + pixel, cell.x);
    float beat = pow(max(sin(time * 1.7 + cell.y * 6.2831), 0.0), 10.0);
    float age = struck.z, s = length(at - struck.xy), ring = (s - age * 4.0) / (0.12 + age * 0.35);
    float wave = age > 1.4 ? 0.0 : exp(-ring * ring) * exp(-age * 2.4) + exp(-s * s * 18.0) * exp(-age * 7.0);
    vec3 colour = mix(vec3(0.95, 0.34, 0.60), light.rgb, smoothstep(0.0, 0.55, left)), pale = mix(colour, vec3(1.0), 0.6);
    // Nearly empty, cells go out.
    float dead = step(left * 1.6 + 0.25, cell.y);
    // Its rim is brighter: that is how one sees where it ends.
    float rim = smoothstep(0.80, 1.0, 1.0 - light.a);
    float alpha = (0.10 + 0.16 * slant + 0.30 * side + 0.22 * beat) * (1.0 - dead * 0.8) + wave * 0.85 + rim * 0.45;
    if (light.a <= 0.0) discard;
    fragColor = vec4(mix(colour, pale, clamp(side * 0.4 + wave + rim * 0.5, 0.0, 1.0)), clamp(alpha, 0.0, 0.95) * ColorModulator.a);
}
