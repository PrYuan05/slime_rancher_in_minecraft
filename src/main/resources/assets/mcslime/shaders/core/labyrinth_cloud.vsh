#version 330
#extension GL_ARB_separate_shader_objects : require

// mcslime: the Impossible Sky's cloud sea, drawn as a stack of thin slices (see LabyrinthCloudLight).
// Written for mcslime; not derived from any other mod's shaders.

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;   // camera-relative (the pose carries the camera offset)
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;      // rgb: the slice's tint (haze, night, height shading), a: opacity
layout(location = 3) in vec3 Normal;     // x: height in the stack (0 bottom .. 1 top), y: daylight (1 noon .. 0 midnight),
                                         // z: the lowest mound top that shows this slice (LabyrinthCloudTops.encodeMinTop)

layout(location = 0) out vec2 texCoord0;
layout(location = 1) out vec4 vertexColor;
layout(location = 2) out vec3 relPos;
layout(location = 3) out vec3 sliceInfo;

void main() {
    vec3 p = Position + ModelOffset;
    gl_Position = ProjMat * ModelViewMat * vec4(p, 1.0);
    texCoord0 = UV0;
    vertexColor = Color;
    relPos = p;
    sliceInfo = Normal;
}
