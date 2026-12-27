#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the skin of the Prisma Core, a soft thing that shines by itself. A splashed one, dark wine red and violet, whose light sits in the ball in its middle
// and dies away over the petals; and the calm one, mother of pearl. As on SR2's own: bright in the hollows near the light, magenta or violet where the skin turns
// away, a thin line of light and a film of colours at the edge. The colours wander slowly over it.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>

#define MIDDLE TextureMat[0].xyz   // what it draws in to and grows out of
#define SIZE   TextureMat[0].w     // 1: full grown
#define LOOK   TextureMat[1].x     // 0: splashed, 1: calm

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec3 place;   // blocks from the middle of its heart
layout(location = 3) in vec3 way;     // where the skin faces
layout(location = 4) in vec2 lie;     // how hollow it lies, how thin the body is

layout(location = 0) out vec4 fragColor;

// The colours of both looks (docs/art_spec_v7/labyrinth/materials.json: core_splashed*, core_calm*): the body from its dark to its light, the same where the skin
// turns away, and the film near the edge.
const int TONES = 10, HUES = 5;
const vec3 BODY[20] = vec3[20](
    vec3(42, 15, 56), vec3(66, 19, 74), vec3(94, 26, 89), vec3(126, 39, 107), vec3(159, 56, 123),
    vec3(192, 77, 140), vec3(219, 109, 163), vec3(239, 149, 188), vec3(250, 194, 212), vec3(255, 232, 234),
    vec3(124, 130, 220), vec3(148, 142, 228), vec3(172, 144, 220), vec3(194, 141, 204), vec3(211, 146, 192),
    vec3(227, 163, 196), vec3(238, 186, 208), vec3(246, 210, 220), vec3(251, 232, 230), vec3(255, 248, 238));
const vec3 SIDE[20] = vec3[20](
    vec3(32, 14, 60), vec3(51, 21, 86), vec3(77, 29, 112), vec3(109, 42, 138), vec3(143, 61, 160),
    vec3(176, 88, 180), vec3(204, 122, 200), vec3(226, 160, 218), vec3(242, 198, 234), vec3(252, 230, 246),
    vec3(108, 134, 216), vec3(132, 160, 224), vec3(156, 188, 230), vec3(178, 212, 230), vec3(196, 230, 222),
    vec3(212, 240, 212), vec3(228, 246, 204), vec3(240, 248, 202), vec3(248, 248, 214), vec3(254, 252, 232));
const vec3 FILM[10] = vec3[10](
    vec3(167, 84, 193), vec3(224, 92, 180), vec3(245, 143, 174), vec3(246, 188, 144), vec3(244, 226, 160),
    vec3(168, 184, 240), vec3(168, 230, 224), vec3(200, 242, 184), vec3(246, 240, 168), vec3(248, 200, 168));
// How much light each thing gives or takes: everywhere, near the light, in hollows, in thin petals, where the skin turns away, at the very edge, the wandering; and the film
const float BASE[2] = float[2](0.11, 0.33), HEART[2] = float[2](0.46, 0.12), HOLLOW[2] = float[2](0.20, 0.0), THIN[2] = float[2](0.05, 0.0),
        TURN[2] = float[2](0.15, -0.14), EDGE[2] = float[2](0.34, 0.26), FLOW[2] = float[2](0.20, 0.68), OIL[2] = float[2](0.40, 0.55);
// the light: its middle and how large it is, and how far it reaches
const vec4 LIGHT[2] = vec4[2](vec4(0.9, -7.7, -0.2, 5.3), vec4(0.7, 1.0, -1.05, 3.6));
const float REACH[2] = float[2](7.0, 2.6);

float lattice(ivec3 p, int seed) {
    uint h = uint(p.x) * 374761393u + uint(p.y) * 668265263u + uint(p.z) * 1610612741u + uint(seed) * 1442695041u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    return float((h ^ (h >> 16u)) & 0xFFFFu) / 65535.0;
}

float layer(ivec3 i, vec2 f, int seed) {
    return mix(mix(lattice(i, seed), lattice(i + ivec3(1, 0, 0), seed), f.x), mix(lattice(i + ivec3(0, 1, 0), seed), lattice(i + ivec3(1, 1, 0), seed), f.x), f.y);
}

float noise(vec3 p, int seed) {
    vec3 c = floor(p), f = p - c;
    f = f * f * (3.0 - 2.0 * f);
    ivec3 i = ivec3(c);
    return mix(layer(i, f.xy, seed), layer(i + ivec3(0, 0, 1), f.xy, seed), f.z);
}

void main() {
    int look = LOOK > 0.5 ? 1 : 0;
    float t = abs(GameTime - 0.5) * 1200.0;   // seconds; to and fro, so nothing jumps where GameTime starts anew

    // One colour a texel, 16 to a block: the place moves to the middle of its square, seen along the axis that the skin faces most, and stays on its triangle.
    // Where a texel is smaller than a pixel it stays where it is, or the skin would shimmer.
    vec3 right = dFdx(place), up = dFdy(place), plane = cross(right, up), front = abs(way);
    float area = max(dot(plane, plane), 1e-20), fine = clamp(1.5 - 16.0 * max(length(right), length(up)), 0.0, 1.0);
    vec3 along = front.x >= front.y && front.x >= front.z ? vec3(1.0, 0.0, 0.0) : front.y >= front.z ? vec3(0.0, 1.0, 0.0) : vec3(0.0, 0.0, 1.0);
    vec3 off = ((floor(place * 16.0) + 0.5) / 16.0 - place) * (1.0 - along), flat_ = plane * inversesqrt(area);
    float lean = dot(flat_, along);
    off = (off - along * dot(off, flat_) / (lean < 0.0 ? min(lean, -0.25) : max(lean, 0.25))) * fine;
    vec2 px = vec2(dot(cross(off, up), plane), dot(cross(right, off), plane)) / area;   // the same way in pixels, to have there what the corners hold
    vec3 s = place + off, n = normalize(way + clamp(dFdx(way) * px.x + dFdy(way) * px.y, -0.3, 0.3));
    vec2 l = clamp(lie + dFdx(lie) * px.x + dFdy(lie) * px.y, 0.0, 1.0);

    float side = 1.0 - min(abs(dot(n, normalize(MIDDLE + (s - MIDDLE) * SIZE + ModelOffset))), 1.0);   // 0 where one looks straight at the skin
    vec3 drift = vec3(0.05, -0.11, 0.04) * t, p = s * 0.13 + drift;
    vec3 bend = vec3(noise(p, 7), noise(p + 1.0, 8), noise(p + 2.0, 9)) - 0.5;
    float flow = noise(s * 0.17 + bend * 2.2 + drift, 11) * 0.65 + noise(s * 0.38 + bend * 1.4 - drift * 1.3, 12) * 0.35 - 0.5;
    float grain = (noise(s * 5.0, 21) - 0.5) * fine * fine;

    // What stays goes in steps, as if painted. What moves with the eye or with time glides, so no texel ever jumps.
    float warm = exp(-max(length(s - LIGHT[look].xyz) - LIGHT[look].w, 0.0) / REACH[look]);
    float still = BASE[look] + HEART[look] * warm + HOLLOW[look] * min(l.x * 1.5, 1.0) * warm + THIN[look] * l.y + 0.04 * n.y + 0.055 * grain;
    float tone = floor(still * 31.5) / 31.5 - TURN[look] * smoothstep(0.10, 0.74, side) + EDGE[look] * smoothstep(0.80, 0.98, side) * (1.0 - 0.8 * l.x) + FLOW[look] * flow;
    tone = clamp(tone, 0.0, 0.9999) * float(TONES - 1);
    int k = look * TONES + int(tone);
    vec3 color = mix(mix(BODY[k], BODY[k + 1], fract(tone)), mix(SIDE[k], SIDE[k + 1], fract(tone)),
            clamp(smoothstep(0.30, 0.85, side) * 0.85 + flow * 0.9 + grain * 0.12 - 0.08, 0.0, 1.0));

    float hue = fract(side * 3.0 + flow * 2.4 + s.y * 0.06 + grain * 0.25) * float(HUES);
    int h = min(int(hue), HUES - 1);
    vec3 film = mix(FILM[look * HUES + h], FILM[look * HUES + (h + 1) % HUES], hue - float(h));
    color = mix(color, film, OIL[look] * smoothstep(0.50, 0.72, side) * (1.0 - smoothstep(0.90, 0.99, side)) * smoothstep(-0.14, 0.10, flow) * (1.0 - l.x));

    fragColor = apply_fog(vec4(color / 255.0, 1.0), sphericalVertexDistance, cylindricalVertexDistance,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
