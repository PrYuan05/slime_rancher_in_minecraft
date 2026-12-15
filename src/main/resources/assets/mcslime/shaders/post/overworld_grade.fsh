#version 330
#extension GL_ARB_separate_shader_objects : require

// Overworld (Rainbow Island archipelago, copied from the labyrinth pass) soft light, final pass: zone grading (OverworldSoftLight (via LabyrinthSoftLight).grade mirrors this), soft bloom, vignette.
// Parameter texture (4 x 1, RGBA):
//   0: shadow tint rgb, amount      1: highlight tint rgb, amount
//   2: contrast, saturation / 2, bloom, bloom threshold      3: vignette, master amount, shadow desaturation

uniform sampler2D InSampler;
uniform sampler2D BloomSampler;
uniform sampler2D GradeSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
    vec4 p0 = texelFetch(GradeSampler, ivec2(0, 0), 0);
    vec4 p1 = texelFetch(GradeSampler, ivec2(1, 0), 0);
    vec4 p2 = texelFetch(GradeSampler, ivec2(2, 0), 0);
    vec4 p3 = texelFetch(GradeSampler, ivec2(3, 0), 0);

    vec3 src = texture(InSampler, texCoord).rgb;
    vec3 c = src;
    float l = dot(c, LUMA);

    // shadows lean toward the zone's tint hue, luminance kept; pure black barely moves
    float sw = (1.0 - smoothstep(0.1, 0.75, l)) * smoothstep(0.0, 0.12, l);
    // first some of the true shadows' own colour out (the Lava Depths' red rock reads cool whatever its block light; the
    // mid-tones and lit rock keep their warm pink), then the tint
    float dw = (1.0 - smoothstep(0.22, 0.38, l)) * smoothstep(0.0, 0.12, l);
    c = vec3(l) + (c - vec3(l)) * (1.0 - p3.b * dw);
    vec3 st = p0.rgb - dot(p0.rgb, LUMA);
    // lit faces warm a little, but blue things (the sky, the cloud sea) keep their colour
    float blue = clamp((c.b - c.r) * 4.0, 0.0, 1.0);
    float hw = smoothstep(0.45, 0.95, l) * (1.0 - blue);
    vec3 ht = p1.rgb - dot(p1.rgb, LUMA);
    c = clamp(c + st * p0.a * sw + ht * p1.a * hw, 0.0, 1.0);

    // a gentle S-curve, then saturation
    c = mix(c, c * c * (3.0 - 2.0 * c), p2.r);
    float l2 = dot(c, LUMA);
    c = clamp(mix(vec3(l2), c, p2.g * 2.0), 0.0, 1.0);

    // soft bloom, screen-blended
    vec3 b = texture(BloomSampler, texCoord).rgb * p2.b;
    c = 1.0 - (1.0 - c) * (1.0 - b);

    // light vignette
    vec2 d = texCoord - 0.5;
    d.x *= OutSize.x / OutSize.y;
    c *= 1.0 - p3.r * smoothstep(0.45, 1.05, length(d) * 1.2);

    fragColor = vec4(mix(src, c, p3.g), 1.0);
}
