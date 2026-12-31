#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>

// Seen from the eye: ModelOffset is the middle of the Earth, the other planets are found from there (Planet.java).
// TextureMat[0]: the radius of a planet, the time in seconds, how far one has gone.
// TextureMat[1]: the way one falls and how much the air burns. TextureMat[2]: the way one goes and how much dust streams past.
// TextureMat[3]: how much of a jump is seen; 1 in the open world of Nidavellir, where its structure shows even without the sky.
// ColorModulator.a how much of what is behind this hides.
layout(location=0) in vec3 toward;

layout(location=0) out vec4 fragColor;

const vec3 SUN = vec3(0.4851, 0.7276, 0.4851);

float hash(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1, 0, 0)), f.x), mix(hash(i + vec3(0, 1, 0)), hash(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(i + vec3(0, 0, 1)), hash(i + vec3(1, 0, 1)), f.x), mix(hash(i + vec3(0, 1, 1)), hash(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float clouded(vec3 p, int octaves) {
    float sum = 0.0, part = 0.5;
    for (int i = 0; i < octaves; i++) {
        sum += noise(p) * part;
        p = p * 2.03 + 17.1;
        part *= 0.5;
    }
    return sum;
}

vec3 stars(vec3 d) {
    vec3 light = vec3(0.0);
    for (int layer = 0; layer < 2; layer++) {
        float scale = layer == 0 ? 55.0 : 120.0;
        vec3 p = d * scale, cell = floor(p);
        float h = hash(cell + float(layer) * 91.7);
        if (h > (layer == 0 ? 0.985 : 0.97)) {
            vec3 at = cell + 0.3 + 0.4 * vec3(hash(cell + 3.1), hash(cell + 7.7), hash(cell + 13.3));
            float far = length(p - at), bright = fract(h * 731.0);
            light += mix(vec3(1.0, 0.82, 0.68), vec3(0.72, 0.84, 1.0), fract(h * 1931.0)) * smoothstep(0.30, 0.0, far) * (0.7 + bright * bright * 2.2) * (layer == 0 ? 1.5 : 0.9);
        }
    }
    // The band of our galaxy.
    float band = exp(-pow(dot(d, vec3(0.36, 0.28, -0.89)) * 3.2, 2.0));
    float dust = clouded(d * 5.0, 4);
    light += band * (vec3(0.09, 0.085, 0.13) + vec3(0.13, 0.08, 0.10) * dust) * smoothstep(0.25, 0.75, dust);
    return light;
}

const int EARTH = 0, VORMIR = 1, TITAN = 2, MORAG = 3, PLANETS = 4;

vec3 middle(int planet) {
    if (planet == EARTH) return ModelOffset;
    if (planet == VORMIR) return ModelOffset + vec3(VORMIR_X, VORMIR_Y, VORMIR_Z);
    if (planet == MORAG) return ModelOffset + vec3(MORAG_X, MORAG_Y, MORAG_Z);
    return ModelOffset + vec3(TITAN_X, TITAN_Y, TITAN_Z);
}

// Near the ground, high up, and the thin line seen from space.
vec3 airLow(int planet) {
    return planet == EARTH ? vec3(0.74, 0.85, 1.0) : planet == VORMIR ? vec3(0.62, 0.38, 0.42) : planet == MORAG ? vec3(0.34, 0.47, 0.52) : vec3(0.93, 0.62, 0.36);
}

vec3 airHigh(int planet) {
    return planet == EARTH ? vec3(0.36, 0.58, 0.98) : planet == VORMIR ? vec3(0.27, 0.18, 0.36) : planet == MORAG ? vec3(0.15, 0.20, 0.31) : vec3(0.70, 0.36, 0.20);
}

vec3 airLine(int planet) {
    return planet == EARTH ? vec3(0.28, 0.55, 1.0) : planet == VORMIR ? vec3(0.62, 0.34, 0.66) : planet == MORAG ? vec3(0.24, 0.66, 0.70) : vec3(1.0, 0.52, 0.22);
}

vec3 earthly(vec3 n, float sharp, float time) {
    float land = clouded(n * 2.6 + 4.7, 6), rough = clouded(n * 11.0, sharp > 0.5 ? 6 : 4);
    float height = land + (rough - 0.5) * 0.12;
    float cold = abs(n.y * 0.25 + n.x * 0.9 + n.z * 0.35);
    vec3 sea = mix(vec3(0.012, 0.055, 0.16), vec3(0.03, 0.20, 0.32), smoothstep(0.40, 0.50, height));
    vec3 grown = mix(vec3(0.075, 0.17, 0.045), vec3(0.42, 0.33, 0.17), smoothstep(0.30, 0.85, rough + (0.35 - cold) * 0.4 + (land - 0.55) * 1.2));
    vec3 colour = mix(sea, grown, smoothstep(0.495, 0.51, height));
    colour = mix(colour, vec3(0.86, 0.90, 0.95), smoothstep(0.80, 0.90, cold + (rough - 0.5) * 0.25));
    float shine = pow(max(dot(n, SUN), 0.0), 3.0) * (1.0 - smoothstep(0.48, 0.5, height));
    colour += vec3(0.05, 0.07, 0.08) * shine;
    vec3 wind = n * 4.2 + vec3(time * 0.0012, 0.0, -time * 0.0009);
    float cloud = clouded(wind + clouded(n * 7.0, 3) * 1.3, sharp > 0.5 ? 7 : 5);
    return mix(colour, vec3(0.95), smoothstep(0.50, 0.68, cloud) * 0.92);
}

// Dunes under a dying light, needles of rock, and pools that shine.
vec3 vormir(vec3 n, float sharp) {
    float land = clouded(n * 3.1 + 9.4, 6), rough = clouded(n * 14.0 + land * 3.0, sharp > 0.5 ? 6 : 4);
    float dune = 0.5 + 0.5 * sin((n.x * 34.0 + n.z * 21.0) + 9.0 * clouded(n * 6.0, 4));
    vec3 colour = mix(vec3(0.19, 0.12, 0.22), vec3(0.52, 0.36, 0.44), smoothstep(0.32, 0.68, land + (dune - 0.5) * 0.10));
    colour *= 0.72 + 0.56 * rough;
    colour = mix(colour, vec3(0.72, 0.42, 0.34), smoothstep(0.47, 0.44, land) * smoothstep(0.42, 0.50, rough) * 0.55);
    float cloud = clouded(n * vec3(3.0, 9.0, 3.0) + 31.0, 5);
    return mix(colour, vec3(0.66, 0.48, 0.58), smoothstep(0.52, 0.75, cloud) * 0.55);
}

// Rust, dead cities, and the scars of the moon that was thrown at it.
vec3 titan(vec3 n, float sharp, float time) {
    float land = clouded(n * 2.4 + 21.0, 6), rough = clouded(n * 12.0, sharp > 0.5 ? 6 : 4);
    vec3 colour = mix(vec3(0.33, 0.15, 0.08), vec3(0.76, 0.47, 0.24), smoothstep(0.32, 0.66, land + (rough - 0.5) * 0.25));
    for (int i = 0; i < 5; i++) {
        vec3 at = normalize(vec3(hash(vec3(i, 1, 4)), hash(vec3(i, 2, 5)) * 1.4, hash(vec3(i, 3, 6))) - 0.5);
        float size = 0.10 + 0.16 * hash(vec3(i, 7, 7)), far = acos(clamp(dot(n, at), -1.0, 1.0)) / size + (rough - 0.5) * 0.3;
        colour = mix(colour, vec3(0.16, 0.08, 0.06) + 0.08 * rough, smoothstep(0.92, 0.75, far) * 0.8);
        colour = mix(colour, vec3(0.90, 0.63, 0.38), smoothstep(0.16, 0.0, abs(far - 1.0)) * 0.6);
    }
    float cloud = clouded(n * vec3(3.4, 6.0, 3.4) + vec3(time * 0.0015, 0.0, 0.0), sharp > 0.5 ? 6 : 5);
    return mix(colour, vec3(0.95, 0.70, 0.45), smoothstep(0.46, 0.72, cloud) * 0.75);
}

// Nothing but sea, a few rocks, and storms that turn; there is always lightning in one of them.
vec3 morag(vec3 n, float sharp, float time) {
    float deep = clouded(n * 2.2 + 47.0, 6), rough = clouded(n * 13.0, sharp > 0.5 ? 6 : 4);
    vec3 colour = mix(vec3(0.010, 0.045, 0.085), vec3(0.03, 0.20, 0.22), smoothstep(0.38, 0.62, deep));
    colour = mix(colour, vec3(0.13, 0.17, 0.17) * (0.6 + rough), smoothstep(0.615, 0.63, deep + (rough - 0.5) * 0.14));
    vec3 turned = n;
    for (int i = 0; i < 4; i++) {
        vec3 at = normalize(vec3(hash(vec3(i, 3, 2)), hash(vec3(i, 5, 1)) * 1.3, hash(vec3(i, 8, 4))) - 0.5);
        float far = length(n - at), turn = 2.6 * exp(-far * 5.0);
        turned = turned * cos(turn) + cross(at, turned) * sin(turn) + at * dot(at, turned) * (1.0 - cos(turn));
    }
    float cloud = clouded(turned * vec3(3.2, 5.2, 3.2) + clouded(turned * 6.0, 3) + vec3(time * 0.002, 0.0, time * 0.001), sharp > 0.5 ? 7 : 5);
    vec3 storm = mix(vec3(0.22, 0.24, 0.36), vec3(0.62, 0.74, 0.76), smoothstep(0.50, 0.80, cloud));
    colour = mix(colour, storm, smoothstep(0.44, 0.66, cloud) * 0.9);
    float beat = floor(time * 1.6), flash = hash(vec3(beat, 4.0, 9.0));
    vec3 where = normalize(vec3(hash(vec3(beat, 1, 1)), hash(vec3(beat, 2, 1)), hash(vec3(beat, 3, 1))) - 0.5);
    float lights = step(0.55, flash) * exp(-fract(time * 1.6) * 5.0) * exp(-length(n - where) * 11.0);
    return colour + vec3(0.62, 0.66, 1.0) * lights * smoothstep(0.42, 0.62, cloud) * 1.6;
}

vec3 ground(int planet, vec3 n, float sharp, float time) {
    return planet == EARTH ? earthly(n, sharp, time) : planet == VORMIR ? vormir(n, sharp) : planet == MORAG ? morag(n, sharp, time) : titan(n, sharp, time);
}

// The rings of Nidavellir, as NidavellirPlan builds them but a little thinner, so that the blocks cover the picture.
float hoop(vec3 p, float radius, float tilt, float heading, float thick) {
    float c = cos(heading), s = sin(heading);
    float u = p.x * c + p.z * s, v = -p.x * s + p.z * c;
    vec2 q = vec2(length(vec2(u * cos(tilt) + p.y * sin(tilt), v)) - radius, -u * sin(tilt) + p.y * cos(tilt));
    return length(q) - thick;
}

float rings(vec3 p) {
    float r = length(p.xz), off = r - 120.0;
    float deck = max(abs(off) - 14.5, abs(p.y + 5.0) - 0.4);
    float hull = max(length(vec2(off, (p.y + 5.0) * 1.05)) - 15.0, p.y + 5.0);
    float great = min(deck, hull);
    float angle = degrees(atan(p.z, p.x));
    great = max(great, -min(abs(angle + 128.0), abs(angle + 32.0)) * 2.0 + 13.0);
    // The vault of the forge.
    vec3 f = p - vec3(0.0, 4.0, 120.0);
    float vault = max(max(abs(f.x) - 13.0, abs(f.z) - 14.0), max(length(vec2(f.x * 0.75, f.y)) - 11.0, -f.y - 8.0));
    vault = max(vault, 8.5 - length(vec2(p.x, p.y)));
    return min(min(great, vault), min(hoop(p, 84.0, 0.62, 0.4, 1.9), hoop(p, 62.0, -0.95, 1.9, 1.5)));
}

// The star and its rings; alpha is how much of the sky they hide.
vec4 nidavellir(vec3 d, float time) {
    vec3 star = ModelOffset + vec3(NIDAVELLIR_X, NIDAVELLIR_Y, NIDAVELLIR_Z);
    float away = length(star), along = dot(d, star), miss = sqrt(max(away * away - along * along, 0.0));
    vec4 seen = vec4(0.0);
    if (along + 160.0 < 0.0) return seen;
    float shows = smoothstep(3200.0, 40.0, away);
    // The light around it.
    float glow = along > 0.0 ? exp(-max(miss - 33.0, 0.0) / 22.0) * 0.55 + exp(-max(miss - 33.0, 0.0) / 6.0) * 0.5 : 0.0;
    seen = vec4(vec3(1.0, 0.72, 0.36) * glow, 0.0);
    float hit = 1e9;
    if (along > 0.0 && miss < 33.0) {
        hit = along - sqrt(33.0 * 33.0 - miss * miss);
        vec3 n = (d * hit - star) / 33.0;
        float crust = clouded(n * 7.0, 5), vein = smoothstep(0.10, 0.0, abs(clouded(n * 9.0 + 5.0, 4) - 0.47));
        vec3 skin = mix(vec3(1.0, 0.86, 0.56), vec3(0.34, 0.15, 0.08), smoothstep(0.40, 0.52, crust));
        skin = mix(skin, vec3(1.0, 0.80, 0.46), vein * 0.9);
        seen = vec4(skin + vec3(0.25, 0.14, 0.05) * pow(1.0 - max(dot(n, -d), 0.0), 2.0), smoothstep(70.0, 110.0, hit));
    }
    float reach = 158.0 * 158.0 - miss * miss;
    if (reach > 0.0) {
        float t = max(along - sqrt(reach), 0.5), end = min(along + sqrt(reach), hit), size = 0.0006;
        for (int i = 0; i < 90 && t < end; i++) {
            vec3 p = d * t - star;
            float far = rings(p);
            if (far < t * size) {
                vec2 e = vec2(0.4 + t * 0.0004, 0.0);
                vec3 n = normalize(vec3(rings(p + e.xyy) - rings(p - e.xyy), rings(p + e.yxy) - rings(p - e.yxy), rings(p + e.yyx) - rings(p - e.yyx)));
                float turn = degrees(atan(p.z, p.x)) / 7.5, rib = smoothstep(0.10, 0.06, abs(turn - floor(turn + 0.5)));
                vec3 metal = mix(vec3(0.42, 0.44, 0.48), vec3(0.62, 0.46, 0.24), rib);
                metal *= 0.80 + 0.35 * hash(floor(p / 3.0));
                float fire = max(dot(n, -normalize(p)), 0.0) * 1.1, sky = 0.16 + 0.42 * max(dot(n, SUN), 0.0);
                vec3 lit = metal * (vec3(1.0, 0.70, 0.40) * fire + vec3(0.72, 0.80, 1.0) * sky);
                float near = smoothstep(80.0, 120.0, t);
                seen = vec4(mix(seen.rgb, lit, near), max(seen.a, near));
                break;
            }
            t += max(far * 0.85, t * size);
        }
    }
    return seen;
}

// One goes along a tube: around, along, and how near the middle one looks.
vec3 tube(vec3 d, vec3 way) {
    float ahead = dot(d, way);
    vec3 side = d - way * ahead, u = normalize(abs(way.y) < 0.9 ? cross(way, vec3(0, 1, 0)) : cross(way, vec3(1, 0, 0)));
    return vec3(atan(dot(side, cross(way, u)), dot(side, u)) / 6.2831853, ahead / max(length(side), 1e-3), ahead);
}

vec3 dust(vec3 d, vec3 way, float gone) {
    vec3 at = tube(d, way), light = vec3(0.0);
    for (int layer = 0; layer < 3; layer++) {
        float wide = 24.0 + 16.0 * float(layer), lanes = 70.0 + 30.0 * float(layer);
        float lane = floor(at.x * lanes), along = at.y * wide + gone, cell = floor(along / 60.0);
        float h = hash(vec3(lane, mod(cell, 80.0), float(layer) * 7.0));
        if (h < 0.90) continue;
        float middle = (cell + 0.5) * 60.0, across = abs(fract(at.x * lanes) - 0.5);
        float size = 5.0 + 9.0 * fract(h * 71.0);
        light += vec3(0.62, 0.72, 0.9) * smoothstep(size, 0.0, abs(along - middle)) * smoothstep(0.16, 0.02, across) * smoothstep(9.0, 2.0, abs(at.y)) * (0.35 - 0.08 * float(layer));
    }
    return light;
}

float hexagon(vec2 p) {
    p = abs(p);
    return max(dot(p, vec2(0.5, 0.8660254)), p.x);
}

// The walls of a jump: honeycomb, rushing past.
vec4 jump(vec3 d, vec3 way, float time, float open) {
    vec3 at = tube(d, way);
    float reveal = smoothstep(1.0 - 2.4 * open, 1.25 - 2.4 * open, at.z);
    vec2 p = vec2(at.x * 24.0 * 0.8660254 * 1.1547, sign(at.y) * log(1.0 + abs(at.y)) * 5.0 + time * 9.0);
    const vec2 grid = vec2(1.0, 1.7320508);
    vec2 a = mod(p, grid) - grid * 0.5, b = mod(p - grid * 0.5, grid) - grid * 0.5;
    vec2 cell = dot(a, a) < dot(b, b) ? a : b, id = p - cell;
    float edge = smoothstep(0.36, 0.49, hexagon(cell)), pulse = hash(vec3(floor(vec2(mod(id.x + 0.25, 24.0), mod(id.y, 60.0)) * 2.0), 3.0));
    vec3 hue = mix(vec3(0.08, 0.35, 0.95), vec3(0.75, 0.25, 0.95), 0.5 + 0.5 * sin(at.x * 6.2831853 + time * 0.7));
    vec3 colour = hue * (0.10 + 0.55 * pulse * pulse) + mix(hue, vec3(1.0), 0.55) * edge * 0.9;
    colour += vec3(0.85, 0.94, 1.0) * smoothstep(0.86, 1.0, at.z);
    return vec4(colour, reveal);
}

void main() {
    float open = TextureMat[3].y;
    if (ColorModulator.a <= 0.0 && open <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }
    vec3 d = normalize(toward);
    float radius = TextureMat[0][0], time = TextureMat[0][1];
    vec4 rings = nidavellir(d, time);
    if (ColorModulator.a <= 0.0) {
        fragColor = vec4(rings.rgb, rings.a);
        return;
    }

    vec3 colour = stars(d);
    float sun = max(dot(d, SUN), 0.0);
    colour += vec3(1.0, 0.96, 0.88) * (smoothstep(0.9993, 0.9997, sun) * 3.0 + pow(sun, 900.0) * 0.8 + pow(sun, 60.0) * 0.12);
    colour = mix(colour + rings.rgb * (1.0 - rings.a), rings.rgb, rings.a);

    int here = EARTH;
    for (int i = 1; i < PLANETS; i++) if (length(middle(i)) < length(middle(here))) here = i;
    float height = max(length(middle(here)) - radius, 0.0), air = exp(-height / 7.0);
    if (air > 0.001) {
        // The air one is still in: from its colour to black.
        float level = dot(d, normalize(-middle(here)));
        vec3 day = mix(airLow(here), airHigh(here), smoothstep(-0.1, 0.55, level));
        colour = mix(colour, day + colour * 0.3 * (1.0 - air) * (1.0 - air), clamp(air * 1.15, 0.0, 1.0));
    }

    for (int i = 0; i < PLANETS; i++) {
        vec3 planet = middle(i);
        float away = length(planet), along = dot(d, planet);
        if (i != here && along < away * 0.97) continue;
        // d * along - planet, without the loss of a long subtraction.
        vec3 miss = d * along - planet;
        float nearest = length(miss), reach = (radius - nearest) * (radius + nearest);
        // The thin line of air; looking away from the planet, the nearest it gets is here.
        vec3 closest = along > 0.0 ? miss : -planet;
        float over = max(length(closest) - radius, 0.0);
        float lit = smoothstep(-0.35, 0.5, dot(normalize(closest), SUN));
        colour += airLine(i) * exp(-over / 3.2) * lit * 0.9 * (i == here ? 1.0 - clamp(air * 1.15, 0.0, 1.0) : 1.0);

        float edge = max(fwidth(reach), 1e-3);
        if (along > 0.0 && reach > 0.0) {
            float far = along - sqrt(reach), up = away - radius;
            vec3 n = (d * far - planet) / radius;
            float light = smoothstep(-0.15, 0.6, dot(n, SUN));
            vec3 seen = ground(i, n, up < 40.0 ? 1.0 : 0.0, time) * (0.03 + 1.05 * light);
            float rim = 1.0 - max(dot(n, -d), 0.0);
            seen = mix(seen, mix(airLine(i), vec3(1.0), 0.12) * (0.1 + light), pow(rim, 2.6) * 0.75);
            // Low down the horizon is lost in the haze.
            float haze = (1.0 - exp(-far / 9.0)) * exp(-max(up, 0.0) / 10.0);
            seen = mix(seen, mix(airLow(i), vec3(1.0), 0.05), clamp(haze, 0.0, 1.0));
            colour = mix(colour, seen, clamp(reach / edge, 0.0, 1.0));
        }
    }

    vec4 fall = TextureMat[1];
    if (fall.w > 0.001) {
        float ahead = dot(d, fall.xyz);
        vec3 side = d - fall.xyz * ahead;
        float tongues = clouded(normalize(side + 1e-4) * 5.0 + fall.xyz * (time * 9.0 - ahead * 5.0), 4);
        float burn = smoothstep(-0.6, 1.0, ahead) * smoothstep(0.42, 0.85, tongues + ahead * 0.12) * fall.w;
        colour = mix(colour, mix(vec3(1.0, 0.36, 0.08), vec3(1.0, 0.82, 0.5), burn), burn * 0.6);
    }
    vec4 way = TextureMat[2];
    if (way.w > 0.001) colour += dust(d, way.xyz, TextureMat[0].z) * way.w;
    if (TextureMat[3].x > 0.001) {
        vec4 walls = jump(d, way.xyz, time, TextureMat[3].x);
        colour = mix(colour, walls.rgb, walls.a);
    }
    // Hides the steps between dark shades.
    colour += (hash(vec3(gl_FragCoord.xy, 1.0)) - 0.5) / 255.0;
    fragColor = vec4(colour, max(ColorModulator.a, open * rings.a));
}
