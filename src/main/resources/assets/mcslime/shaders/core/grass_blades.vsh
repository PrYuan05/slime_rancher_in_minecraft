#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime grass blades (Rainbow Fields). Written for mcslime; not derived from any other mod's shaders.
//
// One instance per blade. The instance carries only the blade's root, tint, length, facing and light; this shader
// builds the blade from gl_VertexIndex (0..10) as a rounded leaf: five left/right pairs that swell out from the
// root, then narrow into a round head, closed by the tip vertex 10.
// The blade's shape follows its length: short blades are plump and stand up, long ones are slimmer and bow over.
// Wind, the dark-root-to-bright-tip gradient and the distance thinning all happen here, so the cached instance
// buffers never change while the grass moves.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;   // blade root, relative to the section origin
layout(location = 1) in vec4 Color;      // rgb: tint of the grass, a: thinning rank (0..1)
layout(location = 2) in vec2 UV0;        // x: blade length in blocks, y: facing in radians
layout(location = 3) in ivec2 UV2;       // packed light at the blade's root

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;

// Per-draw parameters ride in DynamicTransforms (see GrassBladeRenderer#drawRange):
#define TIME           ColorModulator.x   // seconds
#define WIND           ColorModulator.y   // 0 = still, 1 = default breeze
#define RADIUS         ColorModulator.z   // blades fade out by this horizontal distance
#define FAR_KEEP       ColorModulator.w   // share of blades kept at the radius
#define SECTION_PHASE  TextureMat[0].xyz  // section origin (x, z wrapped at 1024): world-anchored noise
#define ROOT_SHADE     TextureMat[1].y    // root brightness relative to the tip (0.75)

// height along the blade, and the half-width there: widest a third of the way up, then a round head
const float LEVEL_T[6] = float[6](0.0, 0.28, 0.55, 0.76, 0.90, 1.0);
const float LEVEL_W[6] = float[6](0.80, 1.0, 0.96, 0.78, 0.48, 0.0);

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    int k = gl_VertexIndex;
    int lv = min(k >> 1, 5);
    float side = (k == 10) ? 0.0 : (((k & 1) == 0) ? -1.0 : 1.0);
    float t = LEVEL_T[lv];

    vec3 root = Position + ModelOffset;                  // camera-relative
    float dist = length(root.xz);

    // Thinning: past 40 % of the radius fewer blades survive; a blade whose rank is above the kept share sinks
    // into the ground, and every blade shrinks away over the last three blocks. Uses the root only, so all the
    // vertices of a blade agree.
    float keep = mix(1.0, FAR_KEEP, smoothstep(RADIUS * 0.4, RADIUS, dist));
    float grow = clamp((keep - Color.a) * 14.0, 0.0, 1.0) * (1.0 - smoothstep(RADIUS - 3.0, RADIUS, dist));

    vec2 wp = Position.xz + SECTION_PHASE.xz;

    if (UV0.x < 0.0) {
        // GPU plant part (FlowerPatches.java). Stem: UV0.x = -(10 + height); petal: UV0.x = -(offset + length).
        // UV0.y packs yaw + 8 * (height * 100) + 1024 * third, third = stem width (1/100 block) or petal tilt in
        // degrees (+200: darken the underside). All parts of one plant share the root, so they sway together; the
        // stalk leans straight, so a petal at height y rides the stalk at y.
        float third = floor(UV0.y / 1024.0);
        float rest = UV0.y - third * 1024.0;
        float hq = floor(rest / 8.0);
        float fyaw = rest - hq * 8.0;
        float baseH = hq / 100.0 * grow;
        vec2 fdir = vec2(cos(fyaw), sin(fyaw));
        vec2 fside = vec2(-fdir.y, fdir.x);
        vec2 wdir = vec2(0.83, 0.557);
        float fband = sin(dot(wp, wdir) * 0.31 - TIME * 1.3) * 0.5 + 0.5;
        vec2 fsway = (wdir * (0.03 + 0.10 * fband * fband)
                + vec2(-wdir.y, wdir.x) * sin(TIME * 2.6 + hash12(wp * 7.7) * 6.2832) * 0.04) * WIND;
        vec3 fpos;
        float fg;
        float flag = 1.0;
        if (UV0.x <= -10.0) {   // stem: a tapering ribbon, leaning with the wind
            float h = (-UV0.x - 10.0) * grow;
            float y = t * h;
            // third >= 400: a tendril (the Lava's ruby grass): width (third - 400) cm over its lower third, half that
            // above; it leans out along its yaw by hq cm, nearly straight low down and bending near the top
            // (t^1.6), and darkens strongly toward the root (crimson root -> bright tip)
            bool tendril = third >= 400.0;
            float wcm = tendril ? third - 400.0 : third;
            float w = tendril ? wcm / 100.0 * (t < 0.4 ? 1.0 : 0.6) * grow
                    : (third > 0.0 ? third / 100.0 : 0.05) * (1.0 - 0.35 * t) * grow;
            vec2 off = fsway * y + (tendril ? fdir * (hq / 100.0) * pow(t, 1.6) * grow : vec2(0.0));
            fpos = root + vec3(off.x + fside.x * side * w * 0.5, y, off.y + fside.y * side * w * 0.5);
            fg = tendril ? mix(0.50, 1.0, t) : mix(0.78, 1.0, t);
        } else {                 // petal: a rounded leaf from a point on (or beside) the stalk, tilted, tip curling up
            float offI = floor(-UV0.x);
            float L = (-UV0.x - offI) * grow;
            float tiltDeg = third;
            bool thin = tiltDeg > 300.0;   // +400: a thin hook (ruby grass crook), not a leaf
            if (thin) tiltDeg -= 400.0;
            if (tiltDeg > 100.0) { tiltDeg -= 200.0; flag = 0.5; }
            float tilt = radians(tiltDeg);
            vec2 centre = offI > 0.5 ? vec2(cos(offI * 0.785398), sin(offI * 0.785398)) * 0.1 * grow : vec2(0.0);
            vec2 off = centre + fsway * baseH;
            float along = cos(tilt) * t * L;
            float up = baseH + sin(tilt) * t * L + 0.3 * t * t * L;
            float w = (thin ? 0.05 : L * 0.66) * LEVEL_W[lv];
            fpos = root + vec3(off.x + fdir.x * along + fside.x * side * w * 0.5, up,
                    off.y + fdir.y * along + fside.y * side * w * 0.5);
            fg = mix(0.8, 1.06, t);
        }
        gl_Position = ProjMat * ModelViewMat * vec4(fpos, 1.0);
        sphericalVertexDistance = fog_spherical_distance(fpos);
        cylindricalVertexDistance = fog_cylindrical_distance(fpos);
        vertexColor = vec4(min(Color.rgb * fg, vec3(1.0)), flag) * sample_lightmap(Sampler2, UV2);
        return;
    }

    float r1 = hash12(wp * 13.7 + Color.a * 7.1);
    float r2 = hash12(wp.yx * 9.3 + 3.7);

    float len = UV0.x;
    float height = len * grow;
    // length decides the shape: short = plump round leaf, long = slim blade that bows over
    float longness = smoothstep(0.25, 1.4, len);
    float width = clamp(len * mix(0.46, 0.13, longness), 0.07, 0.15) * (0.85 + 0.3 * r1) * grow;
    vec2 facing = vec2(cos(UV0.y), sin(UV0.y));
    vec2 across = vec2(-facing.y, facing.x);
    float lean = (0.08 + 0.20 * r2) * mix(0.7, 1.5, longness) * height;

    // Wind: a broad gust band rolling across the meadow plus a quick per-blade flutter; long blades give more.
    vec2 windDir = vec2(0.83, 0.557);
    float band = sin(dot(wp, windDir) * 0.31 - TIME * 1.3) * 0.5 + 0.5;
    float gust = band * band;
    float flutter = sin(TIME * 3.1 + r1 * 6.2832 + wp.x * 0.9) * 0.6
                  + sin(TIME * 4.7 + r2 * 6.2832 + wp.y * 1.3) * 0.4;
    vec2 sway = (windDir * (0.08 + 0.34 * gust) + across * flutter * 0.08) * WIND * height * mix(0.8, 1.2, longness);

    float bend = t * t;
    vec2 bent = facing * lean * bend + sway * bend;
    vec2 xz = bent + across * (side * width * 0.5 * LEVEL_W[lv]);
    // keep the blade's length about the same as it bends over
    float y = max(t * height - 0.5 * t * dot(bent, bent) / max(height, 0.05), 0.0);
    vec3 pos = root + vec3(xz.x, y, xz.y);

    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);
    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);

    // dark root -> bright tip; blades seen edge-on against the sun a touch darker; a breath of light on gusting tips
    float grad = mix(ROOT_SHADE, 1.0, smoothstep(0.0, 1.0, t));
    float shade = 0.88 + 0.12 * abs(dot(facing, vec2(0.6, 0.8)));
    float gleam = 1.0 + 0.06 * gust * t * WIND;
    vec3 col = min(Color.rgb * grad * shade * gleam, vec3(1.0));
    vertexColor = vec4(col, 1.0) * sample_lightmap(Sampler2, UV2);
}
