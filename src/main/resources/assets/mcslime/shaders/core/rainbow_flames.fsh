#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: one sheet of rainbow flames, 16 texels a block and of any size. Its upper edge runs in points with round hollows between them and
// sways; drops of nothing open in it, rise and close again, ringed like agate; large fields of colour climb slowly; tongues of yellow stand at
// the foot, and light over it. A wall higher than some blocks is a curtain instead: straight at its ends, thin, and gone before its top.
// It is kindled in three steps: crumbs and light on the floor, then it shoots up as fire, then it cools to its colours.
// The crumbs of colour that rise from it and its light on the floor are drawn here too, so that a wall is one draw.
// Everything that moves comes round when GameTime does, so nothing ever jumps.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:oit.glsl>

layout(location = 0) in vec3 seen;
layout(location = 1) in vec2 place;       // blocks along the foot and up from it; FRONT more along it: the sheet that also carries the light
                                          // below 0 along it: a crumb of colour; about FLOOR up: on the floor, blocks from the middle of the foot
layout(location = 2) flat in vec4 wall;   // of 255: its width and height in eighths of a block, a number of its own, how far it is kindled
                                          // on the floor: its width, 256ths of a turn, how far behind it the point it runs round (0: straight), kindled

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float FRONT = 64.0, FLOOR = -128.0, TAU = 6.2831853;
const float SHINE = 0.10;   // so much of its colour is added on besides, so that it shines before something dark
const vec3 FIELD[17] = vec3[17](
    vec3(111, 157, 255), vec3(127, 139, 255), vec3(162, 116, 250), vec3(207, 95, 240), vec3(234, 85, 220), vec3(242, 84, 200), vec3(245, 86, 180),
    vec3(251, 111, 154), vec3(255, 141, 116), vec3(255, 171, 98), vec3(255, 207, 110), vec3(207, 224, 124), vec3(152, 224, 142), vec3(120, 223, 164),
    vec3(111, 220, 180), vec3(111, 217, 196), vec3(106, 207, 220));
const vec3 HEAT[5] = vec3[5](vec3(0), vec3(255, 159, 92), vec3(255, 193, 95), vec3(255, 224, 124), vec3(255, 246, 198));
const float MIXED[5] = float[5](0.0, 0.45, 0.72, 0.90, 1.0), SOLID[5] = float[5](0.0, 165.0, 200.0, 232.0, 250.0);

float lattice(int x, int y, int seed) {
    uint h = uint(x) * 374761393u + uint(y) * 668265263u + uint(seed) * 1442695041u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    return float((h ^ (h >> 16u)) & 0xFFFFu) / 65535.0;
}

// soft noise that is the same again 48 further along y
float noise(vec2 p, int seed) {
    vec2 c = floor(p), f = p - c;
    f = f * f * (3.0 - 2.0 * f);
    int x = int(c.x), y = (int(c.y) % 48 + 48) % 48, over = (y + 1) % 48;
    return mix(mix(lattice(x, y, seed), lattice(x + 1, y, seed), f.x), mix(lattice(x, over, seed), lattice(x + 1, over, seed), f.x), f.y);
}

float turned(float turns) {
    return TAU * fract(turns * GameTime);
}

float post(int k, float wide, int seed) {
    return (float(k) + 0.5 + (lattice(k, 3, seed) - 0.5) * 0.55) * wide;
}

float stands(int k, int seed, float turns) {
    float own = floor(turns * (1.0 + lattice(k, 6, seed)));
    return (0.62 + 0.38 * lattice(k, 5, seed)) * (1.0 + 0.09 * sin(TAU * fract(own * GameTime + lattice(k, 7, seed))));
}

// the upper edge, 0..1 of the height, and how steep it is there; no point is narrower than 2 tip, or it would fall apart into single texels
vec2 cusps(float u, float wide, int seed, vec3 form, float turns, float tip) {
    int k = int(floor(u / wide));
    if (u < post(k, wide, seed)) k--;
    float l = post(k, wide, seed), gap = post(k + 1, wide, seed) - l, q = clamp((u - l) / gap, 0.0, 1.0);
    float a = stands(k, seed, turns), b = stands(k + 1, seed, turns), low = min(a, b) * (form.x + form.y * lattice(k, 9, seed));
    float over = (q < 0.5 ? a : b) - low, w = abs(2.0 * q - 1.0), cut = 1.0 - 2.0 * tip / gap;
    if (w > cut) return vec2(low + over * pow(cut, form.z), 0.0);
    return vec2(low + over * pow(w, form.z), over * form.z * pow(max(w, 1e-4), form.z - 1.0) * 2.0 / gap);
}

void main() {
    float t = GameTime * 1200.0, wide = round(wall.r * 255.0) / 8.0, high = round(wall.g * 255.0) / 8.0;
    float lit = smoothstep(0.0, 0.29, wall.a), rise = smoothstep(0.27, 0.57, wall.a), cooled = smoothstep(0.55, 1.0, wall.a);
    int seed = int(round(wall.b * 255.0));
    vec3 color = FIELD[seed % 17] * 0.5 + 127.0, glow = vec3(255.0, 170.0, 104.0);
    float alpha = 235.0, light = 0.0;
    if (place.y < FLOOR * 0.5) {
        vec2 at = (floor(vec2(place.x, place.y - FLOOR) * 16.0) + 0.5) / 16.0;
        float turn = wall.g * 255.0 / 256.0 * TAU, about = wall.b * 255.0 / 8.0;
        at = vec2(at.x * cos(turn) + at.y * sin(turn), at.y * cos(turn) - at.x * sin(turn));   // along the foot, and before it
        if (about > 0.0) at = vec2(atan(at.x, at.y + about) * about, length(vec2(at.x, at.y + about)) - about);
        float off = length(vec3(max(abs(at.x) - wide * 0.5 + 0.9, 0.0), at.y, 0.7));
        glow = mix(vec3(168.0, 118.0, 60.0), vec3(160.0, 104.0, 76.0), noise(vec2(at.x * 0.45, t * 0.12), 41));
        light = pow(clamp(1.0 - off / 4.2, 0.0, 1.0), 2.0) * (0.76 + 0.30 * noise(vec2(at.x * 0.7, t * 0.56), 62)) * lit;
        alpha = 0.0;
    } else if (place.x >= 0.0) {
        bool front = place.x > FRONT * 0.5;
        vec2 at = (floor(vec2(front ? place.x - FRONT : place.x, place.y) * 16.0) + 0.5) / 16.0;
        float curtain = smoothstep(9.5, 15.0, high), open = curtain * smoothstep(0.8, 1.0, rise);   // while it rises, its upper edge is that of flames
        vec2 sway = curtain * min(at.y / 5.0, 1.0) * (0.24 + 0.24 * sin(at.y * 0.9 + float(seed) + vec2(0.0, 2.1) - turned(260.0)));
        float end = min(at.x - sway.x, wide - at.x - sway.y), kx = clamp(min(high / 3.4, wide / 4.5), 1.0, 2.0), ky = mix(clamp(high / 3.4, 1.0, 3.0), 1.7, curtain);
        vec2 p = at / vec2(kx, ky);
        float u = p.x + clamp(p.y / 1.6, 0.0, 1.5) * (0.21 * sin(p.y * 1.15 + p.x * 0.40 + float(seed) - turned(200.0)) + 0.07 * sin(p.y * 2.6 + p.x * 0.9 - turned(325.0)));

        vec2 edge = cusps(u, 1.5, 151 + seed, vec3(0.50 + 0.16 * smoothstep(5.0, 8.0, high), 0.26, 1.55), 191.0, 0.036 / kx);
        float run = 1.2 * mix(kx, 1.0, smoothstep(5.0, 8.0, high)), whole = clamp(end / run, 0.002, 1.0), top = high * rise * mix(pow(whole, 0.6), 1.0, open);   // both ends of flames run down to the ground
        vec2 slope = vec2(edge.y * top / kx, whole < 1.0 ? edge.x * top * 0.6 / whole / run : 0.0) * (1.0 - open);
        float d = min((mix(edge.x, 1.0, open) * top - at.y) / sqrt(1.0 + dot(slope, slope)), mix(9.0, end, open));
        float crest = high * min(1.0, 0.46 + 0.64 * edge.x);   // where a curtain is gone, in soft tongues
        if (at.y > 4.0 && (d <= 0.0 || curtain >= 1.0 && at.y >= crest)) discard;   // over the flames; the foot's tongues and light never come so high

        float e = 9.0;   // how far from the nearest drop, 1 on its edge
        for (int j = 0; j < (curtain > 0.0 ? 3 : 2); j++) {
            float every = j == 0 ? 2.1 : j == 1 ? 1.3 : 1.7;
            int c = int(floor(u / every)), own = 160 + seed + 10 * j;
            float late = lattice(c, 13, own), kind = lattice(c, 14, own), third = lattice(c, 15, own);
            float life = fract((120.0 + floor(60.0 * third)) * GameTime + late), big = sin(0.5 * TAU * life) * (j == 1 ? 0.60 : 1.45);
            if (big > 0.18 && kind > 0.30) {
                float up = mix(3.4 * (0.24 + 0.34 * life + 0.10 * kind * float(j)), high / ky * (j == 2 ? 0.28 + 0.40 * life : 0.05 + 0.28 * life + 0.10 * kind), curtain);
                vec2 r = vec2(0.25, 0.46) * big + 1e-3, o = vec2(u - (float(c) + 0.30 + 0.40 * third) * every, p.y - up * rise);
                o.y /= r.y;
                if (o.y > 0.0) r.x *= 1.0 - 0.55 * min(o.y, 1.0);
                e = min(e, length(vec2(o.x / r.x, o.y)));
            }
        }

        vec2 bend = (vec2(noise(vec2(u * 0.55, p.y * 0.45 - t * 0.20), 58 + seed), noise(vec2(u * 0.55 + 5.0, p.y * 0.45 - t * 0.16), 57 + seed)) - 0.5) * 0.84;
        float v = noise(vec2(u * 0.33, p.y * 0.24 - t * 0.16) + bend, 59 + seed) * 1.45 + clamp((2.6 - e) / 1.6, 0.0, 1.0) * 0.36 + t * 0.015 + float(seed) * 0.37;
        color = FIELD[int(fract(v) * 17.0) % 17];

        int hot = 0;
        if (at.y < 4.0) {
            float foot = cusps(at.x + 0.16 * sin(at.y * 3.0 - turned(439.0)), 0.62, 171 + seed, vec3(0.25, 0.3, 1.8), 325.0, 0.036).x;
            foot *= (0.34 + 2.1 * clamp(noise(vec2(at.x * 0.55, t * 0.28), 172 + seed) - 0.18, 0.0, 1.0)) * sqrt(ky) * pow(clamp(end / 1.1, 0.0, 1.0), 0.8 * (1.0 - curtain)) * lit;
            float z = clamp(1.0 - at.y / max(foot, 0.05), 0.0, 1.0) * clamp(foot / 0.22, 0.0, 1.0) * (0.62 + 0.62 * noise(vec2(at.x * 1.3, at.y * 0.8 - t * 0.48), 173 + seed));
            hot = int(z >= 0.02) + int(z >= 0.22) + int(z >= 0.46) + int(z >= 0.80);
        }
        color = mix(color, HEAT[hot], MIXED[hot]);
        color = mix(HEAT[1 + int(2.99 * clamp(1.0 - at.y / max(top, 0.1) + 0.5 * v - floor(0.5 * v) - 0.4, 0.0, 1.0))], color, hot < 3 ? cooled : 1.0);

        bool rim = d < 1.15 / 16.0, lip = e >= 1.0 && e < 1.0 + 0.34 / sqrt(kx * ky);
        if (d > 0.0 && (rim || lip) && hot < 3) color = color * 0.5 + vec3(116.0, 127.5, 103.0);
        alpha = max((d < 0.25 ? 172.0 : 150.0) - 26.0 * ky * clamp(at.y / high, 0.0, 1.0) - 46.0 * curtain, SOLID[hot]);
        if (rim || lip) alpha = 226.0 - 66.0 * curtain;
        if (e < 1.0 && !rim && hot < 3) alpha = 22.0;
        alpha *= mix(1.0, pow(clamp(1.0 - at.y / crest, 0.0, 1.0), 0.55), curtain);
        if ((d <= 0.0 && hot == 0) || end <= 0.0) alpha = 0.0;

        if (front && end > 0.0 && at.y < 3.5) {
            float tall = high / 0.88, reach = 1.9 * pow(clamp(tall / 3.4, 1.0, 3.0), 0.3) * (0.7 + 0.5 * noise(vec2(at.x * 0.7, t * 0.56), 62 + seed));
            float k = pow(clamp(1.0 - abs(at.y - 0.1) / reach, 0.0, 1.0), 1.8) * clamp(end / 1.2, 0.0, 1.0);
            light = floor(k * 9.0 + 0.5) / 9.0 * 0.44 * lit;
        }
    }
    float a = alpha / 255.0;
    vec3 shown = color / 255.0 * (a + SHINE * smoothstep(0.1, 0.36, a)) + glow / 255.0 * light;   // already weighed by a
    if (a <= 0.0 && light <= 0.0) discard;

    #ifdef OIT_DEPTH_BOUNDS
    executeAlphaOnlyPhase(gl_FragCoord.z, max(a, 0.02));   // where there is light only, the game still has to know how far away it is
    #elif defined(OIT_ALPHA_ONLY)
    executeAlphaOnlyPhase(gl_FragCoord.z, a);
    #else
    vec4 result = vec4(shown, a);
    #ifdef OIT_ACCUMULATE
    result.a = max(a, 1e-6);   // light only: so little that the game takes it for light that is added
    result = sampleColorForAccumulation(vec4(shown / result.a, result.a));
    #endif
    fragColor = apply_fog(result, fog_spherical_distance(seen), fog_cylindrical_distance(seen), FogEnvironmentalStart, FogEnvironmentalEnd,
            FogRenderDistanceStart, FogRenderDistanceEnd, vec4(FogColor.rgb * result.a, FogColor.a));
    #endif
}
