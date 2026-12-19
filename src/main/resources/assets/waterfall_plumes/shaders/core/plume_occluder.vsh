#version 150
// Waterfall Plumes for Forge. SPDX-License-Identifier: CC-BY-NC-SA-4.0
uniform mat4 ProjMat;
in vec3 Position;
in vec2 UV0;
in vec4 Color;
out vec2 texCoord;
out vec2 coverage;
void main() {
    gl_Position = ProjMat * vec4(Position, 1.0);
    texCoord = UV0;
    coverage = Color.ra;
}
