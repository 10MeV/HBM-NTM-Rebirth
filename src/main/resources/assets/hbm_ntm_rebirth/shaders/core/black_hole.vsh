#version 150

in vec3 Position;

uniform mat4 projectionMatrix;
uniform mat4 modelViewMatrix;

out vec2 texCoord;
flat out mat4 inverseWorldMatrix;

void main()
{
    gl_Position = vec4(Position, 1.0);
    texCoord = Position.xy * 0.5 + 0.5;
    // Uniform for the whole pass; retain the same GPU inverse without per-pixel work.
    inverseWorldMatrix = inverse(projectionMatrix * modelViewMatrix);
}
