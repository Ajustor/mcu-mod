#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:fog.glsl>

// A dome of energy, one surface at a time: NEAR the side one is in front of, FAR the other one, seen through the first or from inside.
// Everything is counted from the eye; up is +y. ModelOffset: the middle of the sphere.
layout(std140) uniform EnergyDome {
    vec4 Shape;    // radius, height of the ground, lowest height of what is gone (0 to 1), how opaque it flares
    vec4 Light;    // colour, time in seconds
    vec4 State;    // charge left, 1 if depth goes from 0 to 1, 1 if the eye is inside, how far from the surface one still sees it
    vec4 Ripples[16]; // two for each: direction from the middle and age in seconds; then strength, and for the first one what is open: which way, half its width, its height
};

layout(location=0) in vec3 toward;

layout(location=0) out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float depthOf(vec3 p) {
    vec4 clip = ProjMat * ModelViewMat * vec4(p, 1.0);
    float z = clip.z / max(clip.w, 1e-4);
    return clamp(State.y > 0.5 ? z : z * 0.5 + 0.5, 0.0, 1.0);
}

// Distance to the nearest side of a hexagon of width 1, and which hexagon.
vec3 hexagon(vec2 p) {
    const vec2 s = vec2(1.0, 1.7320508);
    vec4 c = floor(vec4(p, p - vec2(0.5, 1.0)) / s.xyxy) + 0.5;
    vec4 h = vec4(p - c.xy * s, p - (c.zw + 0.5) * s);
    vec4 near = dot(h.xy, h.xy) < dot(h.zw, h.zw) ? vec4(h.xy, c.xy) : vec4(h.zw, c.zw + 9.73);
    vec2 a = abs(near.xy);
    return vec3(0.5 - max(dot(a, s * 0.5), a.x), near.zw);
}

void main() {
    vec3 d = normalize(toward);
    float radius = Shape.x, time = Light.w;
    float b = dot(d, ModelOffset), c = dot(ModelOffset, ModelOffset) - radius * radius, det = b * b - c;
    if (det <= 0.0) discard;
    det = sqrt(det);
#ifdef NEAR
    float t = b - det;
    if (State.z > 0.5) discard;
#else
    float t = b + det;
#endif
    if (t <= 0.05) discard;
    vec3 p = d * t, n = (p - ModelOffset) / radius;
    float height = (p.y - Shape.y) / (ModelOffset.y + radius - Shape.y);
    if (height < -0.15) discard;

    // Laid out from the top: hexagons grow a little longer towards the ground, and never break.
    float down = acos(clamp(n.y, -1.0, 1.0));
    vec2 flat2 = n.xz / max(length(n.xz), 1e-5) * down * radius;
    const float SIDE = 3.4;
    vec3 cell = hexagon(flat2 / SIDE);
    float pixel = max(t * 0.0016 / max(abs(dot(n, d)), 0.12), 0.004) / SIDE;
    float side = 1.0 - smoothstep(0.012, 0.030 + pixel, cell.x), halo = exp(-cell.x * 9.0);
    // Far away the net is thinner than a pixel: it becomes a tint.
    float sharp = clamp(0.20 / pixel, 0.0, 1.0);
    side = mix(0.12, side, sharp * sharp);
    halo = mix(0.25, halo, sharp);

    // Gone above that, eaten away along the hexagons.
    float ragged = (hash(cell.yz) - 0.5) * 0.10 + (noise(flat2 * 0.35 + time * 0.6) - 0.5) * 0.05;
    float edge = Shape.z >= 1.0 ? 10.0 : Shape.z * 1.12 - 0.06 - height - ragged;
    if (Shape.z <= 0.0 || edge < 0.0) discard;
    float burning = Shape.z >= 1.0 ? 0.0 : exp(-edge * 26.0);

    // A section that gave way: an arch from the ground up, its edge torn and alight.
    vec3 gap = Ripples[1].yzw;
    if (gap.y > 0.05 && gap.z > 0.05) {
        float ahead = n.x * sin(gap.x) + n.z * cos(gap.x), across = (n.x * cos(gap.x) - n.z * sin(gap.x)) * radius;
        if (ahead > 0.0) {
            float torn = (hash(cell.yz + 3.1) - 0.5) * 0.20 + (noise(flat2 * 0.7 + time * 1.4) - 0.5) * 0.12;
            float rim = length(vec2(across / gap.y, max(p.y - Shape.y, 0.0) / gap.z)) - 1.0 - torn;
            if (rim < 0.0) discard;
            burning = max(burning, exp(-rim * 9.0) * (0.75 + 0.25 * sin(time * 7.0 + cell.y * 2.0)));
        }
    }

    float wave = 0.0, shock = 0.0;
    for (int i = 0; i < 8; i++) {
        vec4 where = Ripples[i * 2];
        float strength = Ripples[i * 2 + 1].x;
        if (strength <= 0.0) continue;
        float s = acos(clamp(dot(n, where.xyz), -1.0, 1.0)) * radius, age = where.w, reach = 3.0 + 9.0 * strength;
        float front = age * (7.0 + 4.0 * strength), wide = 0.7 + age * 1.1, fades = exp(-age * 1.6) * smoothstep(reach + 6.0, reach * 0.3, s) * min(strength, 1.6);
        float ring = (s - front) / wide;
        wave += exp(-ring * ring) * fades + 0.45 * exp(-pow((s - front * 0.55) / (wide * 0.7), 2.0)) * fades;
        shock += exp(-s * s / (0.6 + strength * 1.6)) * exp(-age * 5.0) * strength;
    }

    // From outside nothing gives it away until something touches it. From inside the whole net stays, by day too.
    float close = smoothstep(State.w, State.w * 0.12, t), slant = pow(1.0 - abs(dot(n, d)), 2.0);
    float quiet = State.z > 0.5 ? 0.62 + 0.25 * close + 0.20 * slant : 0.0;
    float drift = noise(flat2 * 0.10 + vec2(time * 0.22, -time * 0.13));
    float beat = pow(max(sin(time * 0.9 + hash(cell.yz) * 6.2831), 0.0), 12.0);
    quiet *= 0.55 + 0.9 * drift;
    float weak = 1.0 - State.x;
    quiet *= 1.0 - weak * 0.6 * step(0.5, noise(vec2(time * 9.0, cell.y + cell.z * 3.0)));

    vec3 colour = Light.rgb, deep = Light.rgb * vec3(0.42, 0.36, 0.72), pale = mix(Light.rgb, vec3(1.0), 0.62);
    colour = mix(colour, vec3(0.95, 0.38, 0.72), weak * 0.55);
    float lines = side * (quiet * 0.55 + wave * 0.95 + shock) , fill = quiet * (0.05 + 0.10 * halo + 0.16 * beat) + wave * (0.20 + 0.25 * halo) + shock * 0.8;
    float alpha = clamp(lines + fill, 0.0, 0.92);
    vec3 lit = mix(colour, pale, clamp(side * 0.35 + wave * 0.5 + shock, 0.0, 1.0));

    // While it goes or comes it is a wall of light: what changes behind it is not seen changing.
    float flare = Shape.w;
    if (flare > 0.0) {
        float cloud = noise(flat2 * 0.13 + time * 0.5) * 0.6 + noise(flat2 * 0.41 - time * 0.8) * 0.4;
        vec3 wall = mix(deep, colour, 0.25 + 0.55 * cloud) + pale * side * 0.30 + pale * wave * 0.4;
        float solid = State.z > 0.5 ? 0.30 * flare : flare;
        lit = mix(lit, wall, clamp(solid / max(max(alpha, solid), 1e-3), 0.0, 1.0));
        alpha = max(alpha, solid);
    }
    lit += pale * burning * 0.9;
    alpha = clamp(alpha + burning * 0.6, 0.0, 1.0);
    // Lost in the haze like the land around it.
    float haze = total_fog_value(t, fog_cylindrical_distance(p), FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd);
    lit = mix(lit, FogColor.rgb, haze * FogColor.a * 0.85);
    alpha *= 1.0 - 0.6 * haze;
    if (alpha < 0.004) discard;
    gl_FragDepth = depthOf(p);
    fragColor = vec4(min(lit, vec3(1.0)), alpha);
}
