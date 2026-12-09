#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime swaying plants: the block atlas, cut out like terrain's cutout layer, lit and fogged like terrain.

#include <minecraft:fog.glsl>
#include <minecraft:texture_sampling.glsl>

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

layout(location = 0) out vec4 fragColor;

void main() {
    // sampled like vanilla's terrain shader (crisp texels, no smearing at a distance or on slanted leaves)
    vec4 color = sampleNearest(Sampler0, texCoord0, 1.0 / vec2(textureSize(Sampler0, 0))) * vertexColor;
    if (color.a < 0.5) discard;
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance,
            FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
