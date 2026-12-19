#version 150
// Waterfall Plumes for Forge. SPDX-License-Identifier: CC-BY-NC-SA-4.0
uniform sampler2D Sampler0;
uniform float Textured;
in vec2 texCoord;
in vec2 coverage;
out vec4 fragColor;
void main() {
    float opacity = coverage.y;
    if (Textured > 0.5) opacity *= texture(Sampler0, texCoord).a;
    if (opacity <= 0.0) discard;
    // A solid texel must not authorize replacing world depth, even in an alpha material.
    fragColor = vec4(opacity < 254.5 / 255.0 ? coverage.x : 0.0, 0.0, 0.0, opacity);
}
