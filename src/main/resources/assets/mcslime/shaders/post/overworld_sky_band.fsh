#version 330
#extension GL_ARB_separate_shader_objects : require

// Overworld sky, scheme B (OverworldSkyBand mirrors the constants): SR2's soft cloud band along the horizon, over the
// open sky only (depth still at its cleared 0: reverse-Z). Each pixel's view direction is rebuilt from the camera
// basis in the parameter texture; the band's top edge is a few octaves of looping value noise round the horizon,
// lit on the sun's side and shaded underneath.
// Parameter texture (7 x 1, RGBA): 0-4 the basis F, R, U (16-bit: r hi, g lo, b hi, a lo), 5 lit rgb + amount,
// 6 shade rgb + the sun's azimuth / 2 pi, 7 the overhead clouds' noise offset (u: r hi, g lo; v: b hi, a lo, as a
// fraction of the loop), 8 the overhead clouds' amount (r) and extra cover (g).
// The overhead clouds (in place of vanilla's blocks): each view ray meets a plane over the camera; looping value noise
// there, thresholded softly, is the clouds; a second look a little toward the sun shades their far sides.

uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D BandSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

const float VEC_MIN = -2.0;
const float VEC_RANGE = 4.0;
const float SKY_DEPTH = 0.0000001;
const float BASE = 0.04;
const float RISE = 0.17;
const float EDGE = 0.022;
const float SINK = -0.04;
const float TAU = 6.2831853;
const float CLOUD_SCALE = 0.35;
const float CLOUD_PERIOD = 16.0;
const float COVER_LO = 0.50;
const float COVER_HI = 0.74;

float value(int px, bool second) {
    vec4 p = texelFetch(BandSampler, ivec2(px, 0), 0) * 255.0;
    float v = second ? p.b * 256.0 + p.a : p.r * 256.0 + p.g;
    return v / 65535.0 * VEC_RANGE + VEC_MIN;
}

float hash(float n) {
    return fract(sin(n * 127.1) * 43758.5453);
}

// value noise on a loop of `cells` cells: t in 0..1 wraps
float loopNoise(float t, float cells) {
    float x = t * cells;
    float i = floor(x);
    float f = fract(x);
    float a = hash(mod(i, cells));
    float b = hash(mod(i + 1.0, cells));
    return mix(a, b, f * f * (3.0 - 2.0 * f));
}

// rounded lumps (cumulus tops): 1 at each cell's middle, 0 at its edges, the height varied per cell
float lumps(float t, float cells) {
    float x = t * cells;
    float f = fract(x);
    float h = 0.45 + 0.55 * hash(mod(floor(x), cells) + 17.0);
    return h * sqrt(max(0.0, 1.0 - (2.0 * f - 1.0) * (2.0 * f - 1.0)));
}

float hash2(vec2 c) {
    return fract(sin(dot(c, vec2(127.1, 311.7))) * 43758.5453);
}

// value noise looping every CLOUD_PERIOD cells (times the octave's factor) in both directions
float tileNoise(vec2 p, float period) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash2(mod(i, period));
    float b = hash2(mod(i + vec2(1.0, 0.0), period));
    float c = hash2(mod(i + vec2(0.0, 1.0), period));
    float d = hash2(mod(i + vec2(1.0, 1.0), period));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float cloudNoise(vec2 p) {
    return 0.5 * tileNoise(p, CLOUD_PERIOD) + 0.3 * tileNoise(p * 2.0, CLOUD_PERIOD * 2.0)
        + 0.14 * tileNoise(p * 4.0, CLOUD_PERIOD * 4.0) + 0.06 * tileNoise(p * 8.0, CLOUD_PERIOD * 8.0);
}

void main() {
    vec4 sky = texture(InSampler, texCoord);
    vec4 lit = texelFetch(BandSampler, ivec2(5, 0), 0);
    vec4 shade = texelFetch(BandSampler, ivec2(6, 0), 0);
    float amount = lit.a;
    if (amount <= 0.0 || texture(DepthSampler, texCoord).r > SKY_DEPTH) {
        fragColor = sky;
        return;
    }
    vec3 F = vec3(value(0, false), value(0, true), value(1, false));
    vec3 R = vec3(value(1, true), value(2, false), value(2, true));
    vec3 U = vec3(value(3, false), value(3, true), value(4, false));
    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 dir = normalize(F + ndc.x * R + ndc.y * U);
    float elev = dir.y;
    float t = atan(dir.z, dir.x) / TAU + 0.5;
    float sunT = shade.a;
    vec3 base = sky.rgb;

    // the overhead clouds, behind the horizon band
    vec4 cl = texelFetch(BandSampler, ivec2(8, 0), 0);
    if (cl.r > 0.0 && elev > 0.015) {
        vec4 o = texelFetch(BandSampler, ivec2(7, 0), 0) * 255.0;
        vec2 off = vec2(o.r * 256.0 + o.g, o.b * 256.0 + o.a) / 65535.0 * CLOUD_PERIOD;
        vec2 p = dir.xz / elev * CLOUD_SCALE + off;
        float n = cloudNoise(p) + cl.g;
        float c = smoothstep(COVER_LO, COVER_HI, n) * smoothstep(0.015, 0.24, elev);
        if (c > 0.0) {
            vec2 toSun = vec2(cos(sunT * TAU), sin(sunT * TAU));
            float ahead = cloudNoise(p + toSun * 0.22) + cl.g;
            float light = clamp(0.62 + (n - ahead) * 2.6 + 0.25 * (1.0 - smoothstep(COVER_LO, COVER_HI + 0.12, n)), 0.0, 1.0);
            vec3 cc = mix(shade.rgb, lit.rgb, light);
            base = mix(base, cc, c * cl.r);
        }
    }

    float n = 0.35 * loopNoise(t, 7.0) + 0.4 * lumps(t + 0.13, 19.0) + 0.25 * lumps(t + 0.61, 43.0);
    float top = BASE + RISE * n;
    float cover = (1.0 - smoothstep(top - EDGE, top, elev)) * smoothstep(SINK, 0.0, elev);
    if (cover <= 0.0) {
        fragColor = vec4(base, sky.a);
        return;
    }
    // lit toward the cloud tops and on the sun's side, shaded underneath and away from it
    float facing = 0.5 + 0.5 * cos((t - 0.5 - sunT) * TAU);
    float height = smoothstep(top - 0.12, top - 0.01, elev) + 0.12 * (loopNoise(t + elev * 0.8, 61.0) - 0.5);
    vec3 col = mix(shade.rgb, lit.rgb, clamp(0.25 + 0.5 * height + 0.35 * facing, 0.0, 1.0));
    fragColor = vec4(mix(base, col, cover * amount), sky.a);
}
