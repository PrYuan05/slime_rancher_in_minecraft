#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: a wall of rainbow flames (RainbowFlames.java).

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;     // where on the sheet, see the fragment shader
layout(location = 2) in vec4 Color;   // the wall's own numbers, see the fragment shader

layout(location = 0) out vec3 seen;   // from the eye; a sheet is too large for a distance worked out at its corners only
layout(location = 1) out vec2 place;
layout(location = 2) flat out vec4 wall;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    seen = Position;
    place = UV0;
    wall = Color;
}
