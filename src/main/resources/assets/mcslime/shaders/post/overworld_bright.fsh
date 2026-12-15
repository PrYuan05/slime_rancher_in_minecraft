#version 330
#extension GL_ARB_separate_shader_objects : require

// Overworld (Rainbow Island archipelago, copied from the labyrinth pass) soft light, pass 1: keeps only the brightest pixels (cloud sea, lanterns, glow blocks), softly,
// at a quarter-ish resolution, for the bloom blur. Threshold from the parameter texture (pixel 2, alpha).

uniform sampler2D InSampler;
uniform sampler2D GradeSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

void main() {
    float threshold = texelFetch(GradeSampler, ivec2(2, 0), 0).a;
    vec3 c = texture(InSampler, texCoord).rgb;
    float l = dot(c, LUMA);
    float k = smoothstep(threshold, min(1.0, threshold + 0.2), l);
    fragColor = vec4(c * k, 1.0);
}
