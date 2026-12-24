#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the film that closes a doorway of the Grey Labyrinth until a Nullifier opens it. Nearly as quiet as the stone round it;
// in its middle lies one large patch like oil on water, in rings, which drifts and goes slowly from violet and blue through sea green to
// rose. As large as the wall, 16 texels a block, lit by itself.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>

#define SIZE  TextureMat[0].xy   // the film's width and height, in blocks
#define OWN   TextureMat[0].zw   // whole numbers that give each wall a pattern of its own

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec2 place;

layout(location = 0) out vec4 fragColor;

const vec3 BASE = vec3(86, 84, 140), DEEP = vec3(76, 74, 128);
// the patch from its rim to its heart, in its three states
const int RINGS = 7;
const vec3 STATES[21] = vec3[21](
    vec3(138, 116, 134), vec3(168, 127, 142), vec3(189, 114, 176), vec3(168, 96, 210), vec3(127, 98, 224), vec3(95, 120, 234), vec3(98, 160, 240),
    vec3(90, 98, 174), vec3(90, 128, 200), vec3(90, 158, 210), vec3(92, 182, 208), vec3(98, 196, 192), vec3(116, 205, 166), vec3(150, 215, 156),
    vec3(134, 104, 154), vec3(168, 111, 168), vec3(204, 120, 184), vec3(220, 138, 168), vec3(230, 164, 140), vec3(216, 146, 184), vec3(180, 122, 224));
const float COVER[7] = float[7](0.38, 0.58, 0.70, 0.78, 0.83, 0.86, 0.88);
const float STATE_SECONDS = 9.0;

float lattice(ivec2 p, int seed) {
    uint h = uint(p.x) * 374761393u + uint(p.y) * 668265263u + uint(seed) * 1442695041u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    return float((h ^ (h >> 16u)) & 0xFFFFu) / 65535.0;
}

float noise(vec2 p, int seed) {
    vec2 c = floor(p), f = p - c;
    f = f * f * (3.0 - 2.0 * f);
    ivec2 i = ivec2(c);
    return mix(mix(lattice(i, seed), lattice(i + ivec2(1, 0), seed), f.x), mix(lattice(i + ivec2(0, 1), seed), lattice(i + ivec2(1, 1), seed), f.x), f.y);
}

vec3 ring(int state, int k, float turn) {
    return mix(STATES[state * RINGS + k], STATES[(state + 1) % 3 * RINGS + k], turn);
}

void main() {
    float t = abs(GameTime - 0.5) * 1200.0;   // seconds; to and fro, so nothing jumps where GameTime starts anew
    vec2 at = (floor(place * 16.0) + 0.5) / 16.0, p = at * 5.8 / min(SIZE.x, SIZE.y);
    vec2 bend = (vec2(noise(p * 0.42 + vec2(4.0, t * 0.08) + OWN, 41), noise(p * 0.42 + vec2(9.0, -t * 0.07) + OWN, 42)) - 0.5) * 1.7;
    float f = noise(p * 0.62 + bend + vec2(20.0, t * 0.07) + OWN, 43) * 0.64
            + noise(p * 1.35 + vec2(bend.y, -bend.x) + vec2(3.0, -t * 0.05) + OWN, 44) * 0.36;
    float v = (f - 0.375 - 0.34 * pow(max(length(at / SIZE) * 2.0 - 0.22, 0.0), 1.6)) / 0.42;

    float state = mod(t / STATE_SECONDS, 3.0);
    int s = min(int(state), 2);
    float turn = smoothstep(0.55, 1.0, state - float(s));
    vec2 aslant = vec2(at.x * 0.86 - at.y * 0.5, at.x * 0.5 + at.y * 0.86);   // or the two quiet tones part along upright lines as high as the wall
    vec3 color = noise(aslant * vec2(0.8, 0.55) + vec2(4.6, 1.1 - t * 0.03) + OWN, 46) > 0.55 ? BASE : DEEP;
    if (v > 0.0) {
        int k = min(int(v * float(RINGS)), RINGS - 1);
        color = mix(color, ring(s, k, turn), COVER[k]);
    } else if (v > -0.16) {
        color = mix(color, ring(s, 1, turn), 0.16);   // a breath of the rim's colour round it
    }
    fragColor = apply_fog(vec4(color / 255.0, 1.0), sphericalVertexDistance, cylindricalVertexDistance,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
