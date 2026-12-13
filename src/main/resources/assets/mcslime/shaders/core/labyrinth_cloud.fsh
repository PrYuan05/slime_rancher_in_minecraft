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

const float MASK_LO_BOTTOM = 0.46;
const float MASK_LO_TOP = 0.72;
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

void main() {
    float density = texture(Sampler0, texCoord0).a;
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
    float lining = clamp(rim * (RIM_AMBIENT + (1.0 - RIM_AMBIENT) * hg) * mix(NIGHT_LINING, 1.0, day) * LINING_AMOUNT, 0.0, 1.0);
    vec3 body = vertexColor.rgb * (1.0 - CORE_SHADE * smoothstep(0.6, 1.0, m));
    vec3 lit = min(vertexColor.rgb * LINING_GAIN * mix(MOON_LINING, SUN_LINING, day), vec3(1.0));
    fragColor = vec4(mix(body, lit, lining), a);
}
