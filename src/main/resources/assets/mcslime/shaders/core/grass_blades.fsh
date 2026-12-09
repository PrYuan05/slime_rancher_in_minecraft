#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime grass blades: flat-shaded, lit in the vertex shader, faded into the fog like terrain.

#include <minecraft:fog.glsl>

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 col = vertexColor;
    if (col.a < 0.75) {   // a mushroom cap or hanging bell: the underside (back face) is the darker gills
        col = vec4(col.rgb * (gl_FrontFacing ? 1.0 : 0.62), 1.0);
    }
    fragColor = apply_fog(col, sphericalVertexDistance, cylindricalVertexDistance,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
