#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the body of the Prisma Core (PrismaCoreRenderer.java). Every place is seen from the middle of its heart, the hall's way in towards +x.

#include <minecraft:fog.glsl>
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
layout(location = 4) out vec2 lie;

void main() {
    vec3 pos = MIDDLE + (Position - MIDDLE) * SIZE + ModelOffset;   // from the eye; the hall's turn is in ModelViewMat
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    place = Position;
    way = Normal.xyz;
    lie = Color.xy;
}
