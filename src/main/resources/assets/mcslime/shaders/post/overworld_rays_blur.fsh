#version 330
#extension GL_ARB_separate_shader_objects : require

// Overworld (Rainbow Island archipelago, copied from the labyrinth pass) god rays, pass 2 (OverworldGodRays mirrors the constants): a radial blur of the sky mask toward the
// sun's place on the screen, each tap a little dimmer (DECAY), so every gap between walls and cloud mounds streaks
// into a shaft pointing away from the sun. Taps off the screen count as dark (no edge smear); a per-pixel jitter of
// the start hides the steps.

uniform sampler2D InSampler;
uniform sampler2D RaysSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const int SAMPLES = 64;
const float DENSITY = 1.0;
const float DECAY = 0.976;
const float WEIGHT = 0.04;
const float EXPOSURE = 2.2;
const float UV_MIN = -1.0;
const float UV_RANGE = 3.0;

vec2 sunUv() {
    vec4 p = texelFetch(RaysSampler, ivec2(0, 0), 0) * 255.0;
    return vec2(p.r * 256.0 + p.g, p.b * 256.0 + p.a) / 65535.0 * UV_RANGE + UV_MIN;
}

void main() {
    float amount = texelFetch(RaysSampler, ivec2(1, 0), 0).a;
    if (amount <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    if (texelFetch(RaysSampler, ivec2(2, 0), 0).r > 0.5) {   // MCSLIME_RAYS_DEBUG=mask: the source unblurred
        fragColor = vec4(texture(InSampler, texCoord).rgb, 1.0);
        return;
    }
    vec2 delta = (texCoord - sunUv()) * (DENSITY / float(SAMPLES));
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec2 uv = texCoord - delta * jitter;
    float illum = 1.0;
    vec3 sum = vec3(0.0);
    for (int i = 0; i < SAMPLES; i++) {
        uv -= delta;
        float inside = step(0.0, uv.x) * step(uv.x, 1.0) * step(0.0, uv.y) * step(uv.y, 1.0);
        sum += texture(InSampler, uv).rgb * (illum * WEIGHT * inside);
        illum *= DECAY;
    }
    fragColor = vec4(sum * EXPOSURE, 1.0);
}
