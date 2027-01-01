#version 330 core
#moj_import <photon:particle.glsl>
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec2 uv;
void main() {
    ParticleData p = getParticleData();
    uv = p.UV * 2. - 1.;
    gl_Position = ProjMat * ModelViewMat * vec4(p.Position,1.);
}
