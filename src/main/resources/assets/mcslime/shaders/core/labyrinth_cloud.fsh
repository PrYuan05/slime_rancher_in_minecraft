#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the Impossible Sky's cloud sea, one slice of the stack. The texture's alpha is a density field shared by
// every slice; each slice keeps only the density above its own threshold, which rises with height, so the stack
// narrows into rounded puffs with gaps between them (volume from flat sheets). Each puff's thin rim catches the light
// (silver lining): a little from every side, most when looking toward the sun. Thick cores sit a touch in their own
// shade. LabyrinthCloudLight mirrors this file in Java (keep the constants in step; LabyrinthCloudLightTest checks).

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;
layout(location = 2) in vec3 relPos;
layout(location = 3) in vec2 sliceInfo;

layout(location = 0) out vec4 fragColor;

const float MASK_LO_BOTTOM = 0.62;
const float MASK_LO_TOP = 0.76;
const float MASK_SPAN = 0.20;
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

void main() {
    float density = texture(Sampler0, texCoord0).a;
    float slope = clamp((density - texture(Sampler0, texCoord0 + SUN_UV).a) * SLOPE_GAIN, -1.0, 1.0);
    float h = sliceInfo.x;
    float day = sliceInfo.y;
    float lo = mix(MASK_LO_BOTTOM, MASK_LO_TOP, h);
    float m = smoothstep(lo, lo + MASK_SPAN, density);
    float a = vertexColor.a * m;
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
    vec3 body = vertexColor.rgb * (1.0 - CORE_SHADE * smoothstep(0.6, 1.0, m)) * (1.0 - SLOPE_SHADE * max(-slope, 0.0));
    vec3 lit = min(vertexColor.rgb * LINING_GAIN * mix(MOON_LINING, SUN_LINING, day), vec3(1.0));
    fragColor = vec4(mix(body, lit, lining), a);
}
