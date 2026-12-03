#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // Legacy Torex disables fog, lighting and alpha testing for the entire quad.
    // In particular, an opaque black flare texel must add exactly zero light.
    fragColor = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
}
