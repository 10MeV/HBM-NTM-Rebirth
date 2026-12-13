#version 150
in vec3 Position;
in vec4 Color;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float iTime;
uniform float Ring;
uniform float Start;
uniform float Alpha;
out vec4 vertexColor;
float hash(float x) { return fract(cos(x * 124.123) * 412.0); }
void main() {
    // Source renderSwarm gives each ring a local gl_VertexID, while
    // its CPU angle uses the interleaved, global member index.
    float v = float(gl_VertexID) + Start + Position.x;
    float t = v + iTime;
    float r = hash(v), r2 = hash(v + 0.5), r3 = hash(v + 0.75);
    float y = (cos(t) * r + sin(t) * (1.0 - r)) * 0.2 * r2 * r2;
    float o = cos(y * 2.0) * (1.0 - (r3 - 0.5) * 0.05);
    float angle = v * 3.0 + Ring + iTime;
    vec3 orbit = vec3(cos(angle) * o, y, sin(angle) * o);
    float tilt = radians(80.0);
    orbit = vec3(orbit.x, orbit.y * cos(tilt) - orbit.z * sin(tilt), orbit.y * sin(tilt) + orbit.z * cos(tilt));
    float turn = radians(Ring == 1.0 ? 60.0 : Ring == 2.0 ? -60.0 : 0.0);
    orbit = vec3(orbit.x * cos(turn) + orbit.z * sin(turn), orbit.y, -orbit.x * sin(turn) + orbit.z * cos(turn));
    vec3 point = vec3(orbit.x * 15.0, 100.0 + orbit.y * 15.0, orbit.z * 15.0);
    vec4 projected = ModelViewMat * vec4(point, 1.0);
    // Source sun writes a small central depth occluder before the swarm.
    // Use its angular disc here without clearing the world's depth buffer.
    bool behindSun = point.y > 100.1 && abs(point.x / point.y) < 0.075 && abs(point.z / point.y) < 0.075;
    vertexColor = vec4(Color.rgb, behindSun ? 0.0 : Alpha * Color.a);
    gl_Position = ProjMat * projected;
    gl_PointSize = 1.0;
}
