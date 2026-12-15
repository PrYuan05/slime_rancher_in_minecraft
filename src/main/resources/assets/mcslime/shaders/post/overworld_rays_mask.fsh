#version 330
#extension GL_ARB_separate_shader_objects : require

// Overworld (Rainbow Island archipelago, copied from the labyrinth pass) god rays, pass 1 (OverworldGodRays mirrors the constants): the light source at a low resolution.
// The open sky (depth still at its cleared 0: reverse-Z) round the sun's place on the screen is a white source, falling
// off over GLOW_RADIUS; anything drawn in front of it (walls, towers, arches, cloud blocks) gives nothing, so the
// next pass smears the gaps between them into shafts.
// Parameter texture (2 x 1, RGBA): 0 the sun's u (r hi, g lo) and v (b hi, a lo), 1 tint rgb, amount.

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D RaysSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const float SKY_DEPTH = 0.0000001;
const float GLOW_RADIUS = 0.10;
const float GLOW_FLOOR = 0.0;
const float UV_MIN = -1.0;
const float UV_RANGE = 3.0;

vec2 sunUv() {
    vec4 p = texelFetch(RaysSampler, ivec2(0, 0), 0) * 255.0;
    return vec2(p.r * 256.0 + p.g, p.b * 256.0 + p.a) / 65535.0 * UV_RANGE + UV_MIN;
}

void main() {
    float amount = texelFetch(RaysSampler, ivec2(1, 0), 0).a;
    if (amount <= 0.0 || texture(DepthSampler, texCoord).r > SKY_DEPTH) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 d = texCoord - sunUv();
    d.x *= OutSize.x / OutSize.y;
    float glow = GLOW_FLOOR + (1.0 - GLOW_FLOOR) * exp(-dot(d, d) / (GLOW_RADIUS * GLOW_RADIUS));
    // a white sun (the composite tints it), not the pale sky's own colour, so the shafts stand out at dusk too
    fragColor = vec4(vec3(glow), 1.0);
}
