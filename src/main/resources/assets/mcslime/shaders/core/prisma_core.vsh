#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the body of the Prisma Core (PrismaCoreRenderer.java). Every place is seen from the middle of its heart, the hall's way in towards +x.

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

#define MIDDLE TextureMat[0].xyz   // what it draws in to and grows out of
#define SIZE   TextureMat[0].w     // 1: full grown

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Normal;
layout(location = 2) in vec4 Color;      // x: how hollow the skin lies here, y: how thin the body is

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec3 place;
layout(location = 3) out vec3 way;
layout(location = 4) out vec3 lie;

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
    vec3 pos = MIDDLE + (Position - MIDDLE) * SIZE + ModelOffset;   // from the eye; the hall's turn is in ModelViewMat
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    place = Position;
    way = Normal.xyz;

    // What wanders over the skin. Its waves are blocks long and the corners a quarter of a block apart, so it is worked out here: the pixels have enough to do.
    float t = abs(GameTime - 0.5) * 1200.0;   // seconds; to and fro, so nothing jumps where GameTime starts anew
    vec3 drift = vec3(0.05, -0.11, 0.04) * t, p = Position * 0.13 + drift;
    vec3 bend = vec3(noise(p, 7), noise(p + 1.0, 8), noise(p + 2.0, 9)) - 0.5;
    lie = vec3(Color.xy, noise(Position * 0.17 + bend * 2.2 + drift, 11) * 0.65 + noise(Position * 0.38 + bend * 1.4 - drift * 1.3, 12) * 0.35 - 0.5);
}
