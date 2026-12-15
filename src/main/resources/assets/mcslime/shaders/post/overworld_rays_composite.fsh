#version 330
#extension GL_ARB_separate_shader_objects : require

// Overworld (Rainbow Island archipelago, copied from the labyrinth pass) god rays, last pass (in place of the plain blit back to the main target): the blurred shafts,
// tinted and scaled by the amount (OverworldGodRays.amount: by day and at sunrise/sunset, 0 at night, in rain,
// under water or with MCSLIME_OW_GOD_RAYS=0), screen-blended over the graded image. With amount 0 it is the blit it replaces.

uniform sampler2D InSampler;
uniform sampler2D ShaftsSampler;
uniform sampler2D RaysSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const float SHAFT_GAMMA = 1.3;
const float SHAFT_GAIN = 1.0;
const float BRIGHT_LO = 0.55;
const float BRIGHT_HI = 0.9;
const float BRIGHT_KEEP = 0.3;
const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    vec4 p1 = texelFetch(RaysSampler, ivec2(1, 0), 0);
    if (p1.a > 0.0) {
        vec3 r = clamp(pow(texture(ShaftsSampler, texCoord).rgb, vec3(SHAFT_GAMMA)) * SHAFT_GAIN * p1.rgb * p1.a, 0.0, 1.0);
        // the beams on the walls and the shade; only a little on the pale sky and the white cloud tops
        r *= 1.0 - (1.0 - BRIGHT_KEEP) * smoothstep(BRIGHT_LO, BRIGHT_HI, dot(c, LUMA));
        c = 1.0 - (1.0 - c) * (1.0 - r);
    }
    // MCSLIME_RAYS_DEBUG=mask or shafts: that low-resolution image alone, doubled
    vec4 dbg = texelFetch(RaysSampler, ivec2(2, 0), 0);
    if (dbg.r > 0.5 || dbg.g > 0.5) c = clamp(texture(ShaftsSampler, texCoord).rgb * 2.0, 0.0, 1.0);
    fragColor = vec4(c, 1.0);
}
