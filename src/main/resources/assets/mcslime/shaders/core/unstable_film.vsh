#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the film of an unstable wall, one sheet over all its blocks (UnstableFilm.java).

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;   // blocks from the wall's lowest corner
layout(location = 1) in vec2 UV0;        // blocks from the middle of the film

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec2 place;

void main() {
    vec3 pos = Position + ModelOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    place = UV0;
}
