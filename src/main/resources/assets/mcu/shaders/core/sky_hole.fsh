#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// A hole torn in the sky, in three passes over the same box: HOLE what is seen through it, CLOUD the storm that turns around it,
// BEAM the light that keeps it open. Everything is counted from the eye; up is +y.
// ModelOffset: the middle of the hole. ColorModulator: how bright the sky is, a flash of lightning, where it strikes (radians),
// 1 if depth goes from 0 to 1.
// TextureMat[0]: radius of the hole, time in seconds, how wide the storm is, how thick.
// TextureMat[2].w: how far below the machine is. TextureMat[3]: how much of the beam is there, how much is gone from below, its strength.
uniform sampler2D Sampler0;

layout(location=0) in vec3 toward;

layout(location=0) out vec4 fragColor;

const float TAU = 6.2831853;

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float depthOf(vec3 p) {
    vec4 clip = ProjMat * ModelViewMat * vec4(p, 1.0);
    float z = clip.z / max(clip.w, 1e-4);
    return clamp(ColorModulator.a > 0.5 ? z : z * 0.5 + 0.5, 0.0, 1.0);
}

vec4 smoke(vec2 at) {
    return textureLod(Sampler0, at, 0.0);
}

// The edge is torn, not drawn with a compass.
float torn(float angle, float time) {
    float u = angle / TAU;
    return 1.0 + 0.10 * (smoke(vec2(u * 2.0 + time * 0.010, 0.31)).r - 0.5) + 0.05 * (smoke(vec2(u * 7.0 - time * 0.021, 0.77)).g - 0.5);
}

#ifdef HOLE
vec3 stars(vec3 d) {
    vec3 light = vec3(0.0);
    for (int layer = 0; layer < 3; layer++) {
        float scale = 42.0 + 46.0 * float(layer);
        vec3 p = d * scale, cell = floor(p);
        float h = hash(cell + float(layer) * 91.7);
        if (h > 0.955) {
            vec3 at = cell + 0.3 + 0.4 * vec3(hash(cell + 3.1), hash(cell + 7.7), hash(cell + 13.3));
            float bright = fract(h * 731.0);
            light += mix(vec3(1.0, 0.84, 0.72), vec3(0.70, 0.84, 1.0), fract(h * 1931.0)) * smoothstep(0.30, 0.0, length(p - at)) * (0.5 + bright * bright * bright * 3.2);
        }
    }
    return light;
}

vec3 nebula(vec3 d) {
    vec2 a = d.xz / (0.35 + abs(d.y)) * 0.22;
    float wide = smoke(a + 0.13).r, fine = smoke(a * 2.7 + 0.4).g, veins = smoke(a * 1.6 + 0.7).b;
    vec3 colour = vec3(0.006, 0.008, 0.028);
    colour += vec3(0.16, 0.07, 0.34) * pow(smoothstep(0.42, 0.80, wide), 1.5);
    colour += vec3(0.03, 0.20, 0.34) * smoothstep(0.50, 0.85, fine * 0.6 + wide * 0.4);
    colour += vec3(0.30, 0.16, 0.42) * pow(veins, 5.0) * smoothstep(0.4, 0.7, wide);
    return colour * 1.15;
}

float capsule(vec3 p, vec3 a, vec3 b, float r) {
    vec3 pa = p - a, ba = b - a;
    return length(pa - ba * clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0)) - r;
}

// The ship they come from, in its own units: a long spine, ribs that close like a claw, a keel hanging below.
float mothership(vec3 p) {
    float spine = length(vec3(p.x, p.y * 1.5, max(abs(p.z) - 0.86, 0.0))) - 0.115 * (1.15 - 0.55 * abs(p.z));
    float cell = 0.235, k = clamp(floor(p.z / cell + 0.5), -3.0, 3.0);
    vec3 q = vec3(abs(p.x), p.y, p.z - k * cell);
    float span = 0.64 - 0.052 * k * k;
    float ring = length(vec2(length(q.xy - vec2(0.0, -0.04)) - span * 0.72, q.z - 0.10 * q.x)) - 0.030;
    ring = max(ring, -(q.y + 0.16));
    float claw = capsule(q, vec3(span * 0.70, -0.12, 0.0), vec3(span * 0.42, -0.50, 0.10), 0.022);
    float keel = max(length(vec2(p.x * 2.2, p.y + 0.16)) - 0.20, abs(p.z + 0.08) - 0.46);
    return min(min(spine, keel), min(ring, claw));
}

// Their ships: far enough to be far, near enough to slide over the stars when one walks.
vec3 fleet(vec3 o, vec3 d, vec3 colour, float time) {
    vec3 at = vec3(48.0, 400.0, -60.0);
    float size = 170.0, along = dot(at - o, d), miss = length(at - o - d * along);
    if (along > 0.0 && miss < size * 1.05) {
        float c = cos(0.6 + time * 0.004), s = sin(0.6 + time * 0.004);
        vec3 ro = o - at, rd = d;
        ro = vec3(c * ro.x - s * ro.z, ro.y, s * ro.x + c * ro.z) / size;
        rd = vec3(c * rd.x - s * rd.z, rd.y, s * rd.x + c * rd.z);
        // Tilted towards those who look up.
        ro = vec3(ro.x, 0.80 * ro.y - 0.60 * ro.z, 0.60 * ro.y + 0.80 * ro.z);
        rd = vec3(rd.x, 0.80 * rd.y - 0.60 * rd.z, 0.60 * rd.y + 0.80 * rd.z);
        float t = max(along / size - 1.1, 0.0), end = along / size + 1.1;
        for (int i = 0; i < 56 && t < end; i++) {
            vec3 p = ro + rd * t;
            float far = mothership(p);
            if (far < 0.003) {
                vec2 e = vec2(0.004, 0.0);
                vec3 n = normalize(vec3(mothership(p + e.xyy) - far, mothership(p + e.yxy) - far, mothership(p + e.yyx) - far));
                float plate = 0.7 + 0.5 * smoke(p.xz * 1.7 + p.y).g;
                vec3 lit = vec3(0.13, 0.13, 0.19) * plate * (0.35 + 1.3 * max(dot(n, normalize(vec3(0.7, 0.35, -0.5))), 0.0));
                lit += vec3(0.10, 0.28, 0.50) * max(-dot(n, normalize(at)), 0.0) * 0.5;
                // Edges catch the light of the stars; a few windows, and engines at the far end.
                lit += vec3(0.30, 0.26, 0.46) * pow(1.0 - max(dot(n, -rd), 0.0), 3.0);
                lit += vec3(0.35, 0.72, 1.0) * step(0.986, hash(floor(p * 70.0))) * 0.8 + vec3(0.30, 0.62, 1.0) * smoothstep(0.80, 0.98, p.z) * 1.2;
                colour = mix(colour, lit, smoothstep(1.06, 0.98, miss / size));
                break;
            }
            t += max(far * 0.8, 0.003);
        }
    }
    for (int i = 0; i < 16; i++) {
        vec3 seed = vec3(float(i), 4.7, 9.2);
        float loop = fract(hash(seed) + time * (0.010 + 0.008 * hash(seed + 1.0)));
        // They gather, then dive towards the hole.
        vec3 ship = vec3((hash(seed + 2.0) - 0.5) * 300.0, 380.0 - 330.0 * loop, (hash(seed + 3.0) - 0.5) * 300.0);
        ship.xz *= 1.0 - 0.72 * loop;
        float to = dot(ship - o, d);
        if (to <= 0.0) continue;
        vec3 gap = ship - o - d * to;
        float body = length(gap * vec3(1.0, 1.0, 2.2)) / 2.4, seen = smoothstep(0.0, 0.08, loop) * smoothstep(1.0, 0.9, loop);
        colour = mix(colour, vec3(0.05, 0.05, 0.08), smoothstep(1.0, 0.6, body) * seen);
        colour += vec3(0.35, 0.65, 1.0) * exp(-length(gap) * 1.1) * 1.3 * seen;
    }
    return colour;
}

void main() {
    vec3 d = normalize(toward);
    float radius = TextureMat[0].x, time = TextureMat[0].y;
    if (radius < 0.3 || abs(d.y) < 1e-4) discard;
    float to = ModelOffset.y / d.y;
    if (to <= 0.0) discard;
    vec3 p = d * to - ModelOffset;
    float r = length(p.xz) / radius, angle = atan(p.z, p.x);
    float edge = torn(angle, time);
    if (r > edge) discard;
    gl_FragDepth = depthOf(d * to);

    // Behind the hole, whichever side one looks from: over there, deep is always up.
    float side = d.y > 0.0 ? 1.0 : -1.0;
    vec3 o = vec3(p.x, 0.0, p.z), way = vec3(d.x, d.y * side, d.z);
    vec3 colour = nebula(d) + stars(d);
    colour = fleet(o, way, colour, time);

    // The beam goes on into the dark.
    float flat2 = max(dot(way.xz, way.xz), 1e-6), near = clamp(-dot(o.xz, way.xz) / flat2, 0.0, 600.0);
    vec3 there = o + way * near;
    float off = length(there.xz), fades = exp(-there.y / 120.0);
    float strength = TextureMat[3].z * TextureMat[3].x;
    colour += (vec3(0.75, 0.90, 1.0) * exp(-off * off / 1.6) + vec3(0.12, 0.40, 1.0) * exp(-off / 3.4)) * fades * strength;

    // The throat: the storm goes through, and is lit from there.
    float deep = 0.62 * radius, dense = 0.0;
    vec3 gathered = vec3(0.0);
    float reach = min(deep / max(way.y, 0.02), radius * 3.0), jitter = hash(vec3(gl_FragCoord.xy, 3.0));
    for (int i = 0; i < 18 && dense < 0.98; i++) {
        float along = (float(i) + jitter) / 18.0;
        vec3 at = o + way * reach * along * along;
        float w = at.y / deep;
        if (w > 1.0) break;
        float rr = length(at.xz) / radius, wall = 0.985 - 0.30 * w + 0.10 * w * w;
        float turn = atan(at.z, at.x) / TAU + 0.10 * w + time * 0.012;
        float n = smoke(vec2(turn * 3.0, w * 0.55 + 0.2)).r * 0.65 + smoke(vec2(turn * 9.0 + 0.3, w * 1.3 - time * 0.02)).g * 0.35;
        float thick = smoothstep(wall - 0.14, wall + 0.04, rr + (n - 0.5) * 0.34) * (1.0 - smoothstep(0.45, 1.0, w + (n - 0.5) * 0.5));
        if (thick <= 0.0) continue;
        vec3 lit = mix(vec3(0.03, 0.07, 0.20), vec3(0.34, 0.62, 0.98), pow(n, 2.2) * 1.3) * (1.0 - 0.55 * w);
        lit = mix(lit, vec3(0.62, 0.84, 1.0), exp(-w * 9.0) * 0.55);
        float a = thick * 0.42 * (1.0 - dense);
        gathered += lit * a;
        dense += a;
    }
    colour = colour * (1.0 - dense) + gathered;
    // Where it is torn, it burns.
    float rim = r / edge;
    float burns = 0.25 + 1.1 * smoothstep(0.35, 0.75, smoke(vec2(angle / TAU * 5.0 + time * 0.03, time * 0.05)).g);
    colour += (vec3(0.30, 0.62, 1.0) * pow(smoothstep(0.86, 1.0, rim), 2.0) * 0.8 + vec3(0.7, 0.85, 1.0) * pow(smoothstep(0.965, 1.0, rim), 2.0) * 0.9) * burns;
    colour += vec3(0.35, 0.55, 1.0) * ColorModulator.g * 0.25;
    fragColor = vec4(colour + (hash(vec3(gl_FragCoord.xy, 1.0)) - 0.5) / 255.0, 1.0);
}
#endif

#ifdef CLOUD
// Around the hole: thick at its lip, thinner as it spreads. In units of the storm.
float density(vec3 q, float hole, float time, out float n) {
    float r = length(q.xz), lip = (r - hole - 0.17) / 0.19;
    float thick = 0.055 + 0.17 * exp(-lip * lip) + 0.05 * smoothstep(1.9, 0.6, r);
    float level = 0.05 + 0.16 * (r - hole) - 0.10 * exp(-lip * lip);
    float angle = atan(q.z, q.x);
    // Arms that wind towards the middle; it all turns together, or it would tear itself apart in a minute.
    float u = angle / TAU + 0.36 * log(r + 0.04) + time * 0.016;
    float coarse = smoke(vec2(u * 2.0, r * 0.52 + q.y * 0.55 - time * 0.006)).r;
    float fine = smoke(vec2(u * 6.0 + q.y * 0.9, r * 1.35 - q.y * 0.8 + time * 0.011)).g;
    float wisps = smoke(vec2(u * 11.0 - q.y * 1.3, r * 2.6 + q.y * 1.9)).r;
    n = coarse * 0.55 + fine * 0.30 + wisps * 0.15;
    float up = 1.0 - smoothstep(0.25, 1.0, abs(q.y - level + (coarse - 0.5) * 0.08) / thick);
    float ring = smoothstep(hole * 0.96 - 0.02, hole + 0.12, r + (fine - 0.5) * 0.10) * (1.0 - smoothstep(hole + 0.35, hole + 1.20, r + (coarse - 0.5) * 0.7));
    return up * ring * smoothstep(0.34, 0.66, n + 0.20 * exp(-lip * lip));
}

void main() {
    vec3 d = normalize(toward);
    float radius = TextureMat[0].x, time = TextureMat[0].y, size = TextureMat[0].z, amount = TextureMat[0].w;
    if (amount <= 0.0) discard;
    vec3 o = -ModelOffset / size;
    float hole = radius / size;
    // Where the ray goes through the slab and the round of the storm.
    float t0 = 0.0, t1 = 1e6;
    if (abs(d.y) > 1e-5) {
        float a = (-0.40 - o.y) / d.y, b = (0.42 - o.y) / d.y;
        t0 = max(t0, min(a, b));
        t1 = min(t1, max(a, b));
    } else if (o.y < -0.40 || o.y > 0.42) discard;
    float qa = dot(d.xz, d.xz), qb = dot(o.xz, d.xz), wide = hole + 1.55, qc = dot(o.xz, o.xz) - wide * wide, det = qb * qb - qa * qc;
    if (det <= 0.0) discard;
    det = sqrt(det);
    t0 = max(t0, (-qb - det) / qa);
    t1 = min(t1, (-qb + det) / qa);
    // The hole itself is opaque.
    float through = abs(d.y) > 1e-5 ? -o.y / d.y : -1.0;
    if (through > 0.0 && radius > 0.3) {
        vec3 p = o + d * through;
        if (length(p.xz) < hole * torn(atan(p.z, p.x), time) * 0.995) t1 = min(t1, through);
    }
    if (t1 <= t0) discard;
    float day = ColorModulator.r;
    vec3 dark = mix(vec3(0.030, 0.038, 0.062), vec3(0.24, 0.27, 0.34), day), light = mix(vec3(0.11, 0.13, 0.19), vec3(0.80, 0.84, 0.90), day);
    vec3 gathered = vec3(0.0);
    float dense = 0.0, first = -1.0, jitter = hash(vec3(gl_FragCoord.xy, 7.0));
    const int STEPS = 34;
    float pace = (t1 - t0) / float(STEPS);
    // Seen edge on the way through is long: a cloud is no thicker for that.
    for (int i = 0; i < STEPS && dense < 0.97; i++) {
        float t = t0 + (float(i) + jitter) * pace, n, other;
        vec3 q = o + d * t;
        float here = density(q, hole, time, n);
        if (here <= 0.003) continue;
        float r = length(q.xz);
        // Lit from above by day; its own shadow below.
        float over = density(q + vec3(0.03, 0.07, 0.02), hole, time, other);
        float lit = clamp(0.25 + (here - over) * 0.9 + (n - 0.42) * 1.3 + q.y * 0.9, 0.0, 1.0);
        vec3 colour = mix(dark, light, lit);
        float glow = exp(-max(r - hole, 0.0) * 6.5) * step(0.004, hole);
        colour += vec3(0.13, 0.36, 0.82) * glow * (0.25 + 1.2 * n) + vec3(0.30, 0.55, 1.0) * exp(-r * 7.0) * TextureMat[3].z * TextureMat[3].x;
        float strike = exp(-pow(abs(sin((atan(q.z, q.x) - ColorModulator.b) * 0.5)) * 5.0, 2.0)) * ColorModulator.g;
        colour += vec3(0.62, 0.74, 1.0) * strike * (0.4 + n);
        float a = (1.0 - exp(-here * pace * 15.0)) * (1.0 - dense);
        gathered += colour * a;
        dense += a;
        if (first < 0.0 && dense > 0.10) first = t;
    }
    if (dense < 0.004) discard;
    gl_FragDepth = depthOf(d * (first < 0.0 ? t1 : first) * size);
    fragColor = vec4(gathered / dense, min(dense * 1.03, 1.0) * amount);
}
#endif

#ifdef BEAM
// Light: how near the eye passes to a line. The line shivers.
void main() {
    vec3 d = normalize(toward);
    float time = TextureMat[0].y, length_ = TextureMat[2].w, power = TextureMat[3].z;
    float bottom = ModelOffset.y - length_ * (1.0 - TextureMat[3].y), top = ModelOffset.y - length_ * (1.0 - TextureMat[3].x);
    if (power <= 0.0) discard;
    float flat2 = max(dot(d.xz, d.xz), 1e-7), t = max(dot(ModelOffset.xz, d.xz) / flat2, 0.0);
    float y = clamp(d.y * t, bottom, max(top, bottom));
    vec3 on = vec3(ModelOffset.x, y, ModelOffset.z);
    t = max(dot(on, d), 0.0);
    // Never thinner than a pixel, however far.
    // And beside the machine thin enough to see what one does there.
    float away = smoothstep(2.0, 16.0, t), wide = max(mix(0.2, 0.55, away), t * 0.0016);
    vec3 gap = d * t - on;
    float off = length(gap), run = y * 0.06 - time * 3.1;
    float beat = 0.80 + 0.35 * smoke(vec2(run * 0.11, 0.2)).r + 0.25 * sin(run * 2.0);
    float core = exp(-off * off / (wide * wide)), halo = exp(-off / (wide * 3.4)), haze = exp(-off / (wide * 9.0)) * away;
    // Two threads of lightning around it.
    float arcs = 0.0;
    vec3 aside = normalize(vec3(-d.z, 0.0, d.x) + 1e-5);
    float across = dot(gap, aside);
    for (int i = 0; i < 2; i++) {
        float line = (smoke(vec2(y * 0.021 + float(i) * 0.37, floor(time * 9.0) * 0.173 + float(i) * 0.5)).r - 0.5) * 9.0 * wide / 0.55;
        arcs += exp(-abs(across - line) / (wide * 0.22)) * smoothstep(0.45, 0.7, smoke(vec2(y * 0.013 + time * 0.7, float(i) * 0.4)).g) * exp(-off / (wide * 7.0));
    }
    if (top <= bottom) core = halo = haze = arcs = 0.0;
    vec3 colour = vec3(0.86, 0.95, 1.0) * core + vec3(0.22, 0.56, 1.0) * halo * beat * 0.95 + vec3(0.10, 0.34, 0.95) * haze * 0.34 + vec3(0.72, 0.86, 1.0) * arcs * 0.8;
    float alpha = clamp(core + halo * 0.72 * beat + haze * 0.22 + arcs * 0.7, 0.0, 1.0);
    // Where it strikes the sky, and the machine it comes from.
    vec3 head = vec3(ModelOffset.x, max(top, bottom), ModelOffset.z);
    float strikes = length(d * max(dot(head, d), 0.0) - head), burst = TextureMat[3].w;
    float spark = exp(-strikes / 2.6) * burst + exp(-strikes / 9.0) * 0.55 * burst;
    vec3 root = vec3(ModelOffset.x, ModelOffset.y - length_, ModelOffset.z);
    float home = length(d * max(dot(root, d), 0.0) - root), ember = exp(-home / 0.8) * (1.0 - TextureMat[3].y);
    colour += vec3(0.55, 0.80, 1.0) * spark + vec3(0.60, 0.85, 1.0) * ember;
    alpha = clamp(alpha + spark * 0.9 + ember * 0.9, 0.0, 1.0) * power;
    // Nothing is left of it where the box ends.
    alpha *= smoothstep(25.0, 17.0, max(abs(gap.x), abs(gap.z)));
    if (alpha < 0.004) discard;
    float where = spark > max(core, ember) ? dot(head, d) * 0.97 - 1.0 : ember > core ? dot(root, d) - 0.9 : t;
    gl_FragDepth = depthOf(d * max(where, 0.1));
    colour /= max(max(colour.r, max(colour.g, colour.b)), 1e-3);
    fragColor = vec4(mix(colour, vec3(0.90, 0.97, 1.0), clamp(core + spark * 0.5, 0.0, 0.92)), alpha);
}
#endif
