#version 330 core
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 plane;
out float layer;
out float depth;

void main() {
    ParticleData p = getParticleData();
    plane = (p.UV * 2.0 - 1.0) * 1.25;
    layer = p.Color.r;
    vec4 view = ModelViewMat * vec4(p.Position, 1.0);
    depth = -view.z;
    gl_Position = ProjMat * view;
}
