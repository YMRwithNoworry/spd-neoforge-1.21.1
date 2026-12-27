#version 330 core

#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 sea;
out float depth;

void main() {
    ParticleData data = getParticleData();
    sea = data.UV * 2.0 - 1.0;
    vec4 view = ModelViewMat * vec4(data.Position, 1.0);
    depth = -view.z;
    gl_Position = ProjMat * view;
}
