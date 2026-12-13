#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the Impossible Sky's night stars (see LabyrinthStars), on a camera-centred dome.
// Written for mcslime; not derived from any other mod's shaders.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;   // a point on the dome, world-oriented (the view matrix only rotates)
layout(location = 1) in vec4 Color;

layout(location = 0) out vec3 direction;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    direction = Position;
}
