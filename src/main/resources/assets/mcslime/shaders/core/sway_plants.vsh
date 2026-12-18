#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime swaying plants (garden crops). Written for mcslime; not derived from any other mod's shaders.
//
// The plant's own block model, pushed sideways by the wind in proportion to each vertex's height above the block's
// base (Color.a), so roots stay planted and tops move a little. The whole plant moves together: the wind phase
// comes from the block, not the vertex.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;   // section-relative
layout(location = 1) in vec4 Color;      // rgb: face shade, a: sway weight (height above the base)
layout(location = 2) in vec2 UV0;        // block atlas
layout(location = 3) in ivec2 UV2;       // packed light
layout(location = 4) in ivec2 UV1;       // the plant's block (x, z) in the section
layout(location = 5) in vec2 Grow;       // x: second (draw clock) a stage's growth began, y: its starting scale
layout(location = 6) in vec3 GrowOrigin; // the point it grows from (section space): a crop's base, a fruit's stem

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;

#define TIME           ColorModulator.x
#define WIND           ColorModulator.y
#define SECTION_PHASE  TextureMat[0].xyz
#define GROW_SECONDS   3.0

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec2 wp = vec2(UV1) + SECTION_PHASE.xz;
    float r1 = hash12(wp * 13.7), r2 = hash12(wp.yx * 9.3 + 3.7);
    vec2 windDir = vec2(0.83, 0.557);
    float band = sin(dot(wp, windDir) * 0.31 - TIME * 1.3) * 0.5 + 0.5;
    float gust = band * band;
    float flutter = sin(TIME * 2.3 + r1 * 6.2832) * 0.6 + sin(TIME * 3.7 + r2 * 6.2832) * 0.4;
    // growing up a stage: the new model starts at the old one's size and grows into it, about where it grows from
    float since = mod(TIME - Grow.x + 3600.0, 3600.0);
    float scale = since < GROW_SECONDS ? mix(Grow.y, 1.0, smoothstep(0.0, GROW_SECONDS, since)) : 1.0;
    vec3 base = GrowOrigin;
    vec3 grown = base + (Position - base) * scale;

    float h = Color.a * 1.275 * scale;  // blocks above the base
    float w = h * h;                    // stems bend most near the top
    vec2 across = vec2(-windDir.y, windDir.x);
    vec2 sway = (windDir * (0.015 + 0.045 * gust) + across * flutter * 0.025) * WIND * w;

    vec3 pos = grown + ModelOffset + vec3(sway.x, -0.25 * dot(sway, sway), sway.y);
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    vertexColor = vec4(Color.rgb, 1.0) * sample_lightmap(Sampler2, UV2);
    texCoord0 = UV0;
}
