#version 330 core
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 ray;
out vec3 center;

void main() {
    ParticleData p = getParticleData();
    vec2 corner = p.UV * 2.0 - 1.0;
    vec4 view = inverse(ProjMat) * vec4(corner, 0., 1.);
    ray = transpose(mat3(ModelViewMat)) * view.xyz;
    center = transpose(mat3(ModelViewMat)) * (ModelViewMat * vec4(p.Position, 1.)).xyz;
    gl_Position = vec4(corner, 0., 1.);
}
