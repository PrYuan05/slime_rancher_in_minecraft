#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the Impossible Sky's night stars, procedural (no texture). Two layers of stars hashed on a 3D grid around
// the sky sphere: many fine white / pale lavender stars, and a few (about 4%) bright cyan, pink and violet ones that
// twinkle slowly; behind them a faint lavender-blue nebula band. ColorModulator.a is tonight's star amount (0 by day),
// so they fade in over dusk and out before dawn; they thin out toward the horizon. LabyrinthStars mirrors the
// constants in Java (LabyrinthStarsTest keeps them in step).

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 direction;

layout(location = 0) out vec4 fragColor;

const float FINE_SCALE = 120.0;
const float FINE_CHANCE = 0.08;
const float FINE_SIZE = 0.1;
const float BRIGHT_SCALE = 40.0;
const float BRIGHT_CHANCE = 0.025;
const float BRIGHT_SIZE = 0.04;
const float HORIZON_LOW = 0.04;
const float HORIZON_HIGH = 0.3;
const float TWINKLE_SPEED = 0.8;
const float TWINKLE_DEPTH = 0.35;
const float NEBULA_ALPHA = 0.1;
const vec3 NEBULA_AXIS = vec3(0.36, 0.48, -0.8);
const vec3 FINE_WHITE = vec3(1.0, 0.98, 0.96);
const vec3 FINE_LAVENDER = vec3(0.86, 0.84, 1.0);
const vec3 BRIGHT_CYAN = vec3(0.55, 0.95, 1.0);
const vec3 BRIGHT_PINK = vec3(1.0, 0.62, 0.86);
const vec3 BRIGHT_VIOLET = vec3(0.76, 0.6, 1.0);
const vec3 NEBULA_LAVENDER = vec3(0.62, 0.55, 0.95);
const vec3 NEBULA_BLUE = vec3(0.38, 0.52, 0.95);

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec3 hash33(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.xxy + p.yxx) * p.zyx);
}

float valueNoise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash13(i), n100 = hash13(i + vec3(1, 0, 0)), n010 = hash13(i + vec3(0, 1, 0)), n110 = hash13(i + vec3(1, 1, 0));
    float n001 = hash13(i + vec3(0, 0, 1)), n101 = hash13(i + vec3(1, 0, 1)), n011 = hash13(i + vec3(0, 1, 1)), n111 = hash13(i + vec3(1, 1, 1));
    return mix(mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y), mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y), f.z);
}

// one layer of stars: each grid cell near the sphere holds a star with probability `chance`, at a hashed point pulled
// onto the sphere; returns its light (rgb) at this direction. `bright` picks the colour set and the twinkle.
vec3 starLayer(vec3 d, float scale, float chance, float size, bool bright, float pixel, float seconds) {
    vec3 p = d * scale;
    vec3 base = floor(p);
    vec3 light = vec3(0.0);
    for (int i = -1; i <= 1; i++) {
        for (int j = -1; j <= 1; j++) {
            for (int k = -1; k <= 1; k++) {
                vec3 cell = base + vec3(i, j, k);
                float pick = hash13(cell + (bright ? 17.0 : 0.0));
                if (pick >= chance) continue;
                vec3 star = normalize(cell + 0.15 + 0.7 * hash33(cell)) * scale;
                float dist = length(p - star);
                float r = max(size, pixel * 0.7);   // never thinner than a pixel, so no star flickers in and out
                float glow = exp(-dist * dist / (r * r)) * (size * size) / (r * r);
                float h = pick / chance;   // 0..1, this star's own random
                vec3 colour;
                float mag;
                if (bright) {
                    colour = h < 0.34 ? BRIGHT_CYAN : h < 0.67 ? BRIGHT_PINK : BRIGHT_VIOLET;
                    mag = 1.5 * (1.0 - TWINKLE_DEPTH + TWINKLE_DEPTH * (0.5 + 0.5 * sin(seconds * TWINKLE_SPEED + h * 40.0)));
                    glow += 0.06 * exp(-dist / (r * 2.5)) * (size / r);   // a small soft halo
                } else {
                    colour = mix(FINE_WHITE, FINE_LAVENDER, hash13(cell + 5.0));
                    mag = 0.8 + 2.4 * h * h * h;   // most fine stars faint, a few brighter (a pixel wide, so dimmed by the spread)
                }
                light += colour * mag * glow;
            }
        }
    }
    return light;
}

void main() {
    vec3 d = normalize(direction);
    float amount = ColorModulator.a;
    float horizon = smoothstep(HORIZON_LOW, HORIZON_HIGH, d.y);
    if (amount <= 0.0 || horizon <= 0.0) {
        discard;
    }
    float seconds = GameTime * 1200.0;
    float pixelFine = length(fwidth(d * FINE_SCALE));
    float pixelBright = length(fwidth(d * BRIGHT_SCALE));
    vec3 light = starLayer(d, FINE_SCALE, FINE_CHANCE, FINE_SIZE, false, pixelFine, seconds)
            + starLayer(d, BRIGHT_SCALE, BRIGHT_CHANCE, BRIGHT_SIZE, true, pixelBright, seconds);
    // the nebula: a soft band across the sky, patchy, lavender into blue
    float band = exp(-pow(dot(d, normalize(NEBULA_AXIS)), 2.0) / 0.06);
    float cloud = valueNoise(d * 3.0) * 0.6 + valueNoise(d * 7.0 + 11.0) * 0.4;
    float nebula = band * smoothstep(0.35, 0.85, cloud) * NEBULA_ALPHA;
    vec3 neb = mix(NEBULA_LAVENDER, NEBULA_BLUE, valueNoise(d * 2.0 + 5.0)) * nebula;
    vec3 rgb = (light + neb) * amount * horizon;
    float a = clamp(max(rgb.r, max(rgb.g, rgb.b)), 0.0, 1.0);
    if (a < 0.002) {
        discard;
    }
    fragColor = vec4(rgb / max(a, 1e-4), a);
}
