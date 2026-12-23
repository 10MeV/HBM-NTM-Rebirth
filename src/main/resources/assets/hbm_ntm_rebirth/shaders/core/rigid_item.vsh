#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat3 IViewRotMat;
uniform mat4 ItemPose;
uniform mat3 ItemNormal;
uniform mat4 Joints[32];
uniform ivec4 ItemLight;
uniform int FogShape;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float vertexDistance;
out vec4 vertexColor;
out vec4 lightMapColor;
out vec4 overlayColor;
out vec2 texCoord0;
out vec4 normal;

void main() {
    // The mesh uses NEW_ENTITY's overlay slot for a rigid joint index.
    // Light and overlay remain per item, independent of the cached vertex bytes.
    mat4 joint = Joints[UV1.x];
    vec4 vertex = ItemPose * (joint * vec4(Position, 1.0));
    vec3 n = ItemNormal * (mat3(joint) * Normal);
    gl_Position = ProjMat * ModelViewMat * vertex;
    vertexDistance = fog_distance(ModelViewMat, IViewRotMat * vertex.xyz, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, n, Color);
    lightMapColor = texelFetch(Sampler2, (UV2 + ItemLight.xy) / 16, 0);
    overlayColor = texelFetch(Sampler1, ItemLight.zw, 0);
    texCoord0 = UV0;
    normal = ProjMat * ModelViewMat * vec4(n, 0.0);
}
