#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the Impossible Sky's cloud sea, one slice of the stack. The texture's alpha is a density field shared by
// every slice; each slice keeps only the density above its own threshold, which rises with height, so the stack
// narrows into rounded puffs with gaps between them (volume from flat sheets). Each puff's thin rim catches the light
// (silver lining): a little from every side, most when looking toward the sun. Thick cores sit a touch in their own
// shade. LabyrinthCloudLight mirrors this file in Java (keep the constants in step; LabyrinthCloudLightTest checks).

// Sampler1 is LabyrinthCloudTops: each block column's cloud-mound top (red, as block y), wrapped to 256 texels.
// A slice draws only where the mound under it reaches up to it, so the slices thicken the mound tops and the
// valleys stay clear; past the texture's window they fade out instead of drawing unmasked.

#include <minecraft:globals.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec3 relPos;
layout(location = 3) in vec3 sliceInfo;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

const float MASK_LO_BOTTOM = 0.6;
const float MASK_LO_TOP = 0.74;
const float MASK_SPAN = 0.012;
const vec3 SUN_DIR = vec3(-0.86, 0.42, -0.29);
const float HG_G = 0.45;
const float RIM_AMBIENT = 0.25;
const float NIGHT_LINING = 0.45;
const float LINING_AMOUNT = 1.0;
const float LINING_GAIN = 1.2;
const vec3 SUN_LINING = vec3(1.06, 1.0, 0.9);
const vec3 MOON_LINING = vec3(0.92, 0.98, 1.1);
const float CORE_SHADE = 0.06;
// each mound's slopes: the side facing the sun lit, the far side in shade (a second density sample toward the sun)
const vec2 SUN_UV = vec2(-0.0113, -0.0038);
const float SLOPE_GAIN = 6.0;
const float SLOPE_SHADE = 0.25;
const float SLOPE_LIGHT = 0.55;
// stacked look: the sheet one step up, seen toward the sun, casts a cool shade on this one
const float STEP_H = 0.1111111;
const float CAST_SHADE = 0.3;
const vec3 CAST_TINT = vec3(0.84, 0.88, 1.0);
// each sheet is soft only at its rim: deeper into a thick puff it goes near opaque, so a crown reads as a solid lit
// mound over the darker sheets below, not a pile of pale veils
const float CORE_DEPTH = 0.06;
const float CORE_BOOST = 3.4;
// LabyrinthCloudTops
const int TOPS_SIZE = 256;
const float TOP_BASE = 24.0;
const float TOP_RANGE = 16.0;
const float FADE_START = 110.0;
const float FADE_END = 126.0;

void main() {
    // the block column under this fragment (CameraOffset is the camera's block corner minus its position)
    vec2 local = relPos.xz - CameraOffset.xz;
    ivec2 column = (CameraBlockPos.xz + ivec2(floor(local))) & (TOPS_SIZE - 1);
    float top = floor(texelFetch(Sampler1, column, 0).r * 255.0 + 0.5);
    float minTop = floor(sliceInfo.z * TOP_RANGE + 0.5) + TOP_BASE;
    float edge = 1.0 - smoothstep(FADE_START, FADE_END, length(relPos.xz));
    if (top < minTop || edge <= 0.0) {
        discard;
    }
    #ifdef OIT
    // with the video setting "improved transparency" the cloud blocks hide nothing behind them: drop what is inside a mound
    if (float(CameraBlockPos.y) + relPos.y - CameraOffset.y < top) {
        discard;
    }
    #endif
    float density = texture(Sampler0, texCoord0).a;
    float towardSun = texture(Sampler0, texCoord0 + SUN_UV).a;
    float slope = clamp((density - towardSun) * SLOPE_GAIN, -1.0, 1.0);
    float h = sliceInfo.x;
    float day = sliceInfo.y;
    float lo = mix(MASK_LO_BOTTOM, MASK_LO_TOP, h);
    float m = smoothstep(lo, lo + MASK_SPAN, density);
    float coreness = smoothstep(lo + MASK_SPAN, lo + MASK_SPAN + CORE_DEPTH, density);
    float a = vertexColor.a * m * mix(1.0, CORE_BOOST, coreness) * edge;
    if (a < 0.003) {
        discard;
    }
    // forward scattering (Henyey-Greenstein), 1 looking straight at the sun
    float c = dot(normalize(relPos), normalize(SUN_DIR));
    float g2 = HG_G * HG_G;
    float hg = (1.0 - g2) / pow(1.0 + g2 - 2.0 * HG_G * c, 1.5) * (1.0 - HG_G) * (1.0 - HG_G) / (1.0 + HG_G);
    float rim = 4.0 * m * (1.0 - m);
    float lining = clamp((rim * (RIM_AMBIENT + (1.0 - RIM_AMBIENT) * hg) * LINING_AMOUNT + SLOPE_LIGHT * max(slope, 0.0))
            * mix(NIGHT_LINING, 1.0, day), 0.0, 1.0);
    float loUp = mix(MASK_LO_BOTTOM, MASK_LO_TOP, h + STEP_H);
    float shadeUp = h + STEP_H <= 1.0 ? smoothstep(loUp, loUp + MASK_SPAN, towardSun) * (1.0 - smoothstep(loUp, loUp + MASK_SPAN, density)) : 0.0;
    vec3 body = vertexColor.rgb * (1.0 - CORE_SHADE * smoothstep(0.6, 1.0, m)) * (1.0 - SLOPE_SHADE * max(-slope, 0.0));
    body *= mix(vec3(1.0), CAST_TINT * (1.0 - CAST_SHADE), shadeUp);
    lining *= 1.0 - shadeUp;
    vec3 lit = min(vertexColor.rgb * LINING_GAIN * mix(MOON_LINING, SUN_LINING, day), vec3(1.0));
    vec4 color = vec4(mix(body, lit, lining), a);

    // with "improved transparency" the game draws each slice three times: how deep and how thick, then its colour
    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #elif defined(OIT_ACCUMULATE)
    fragColor = sampleColorForAccumulation(color);
    #else
    fragColor = color;
    #endif
}
