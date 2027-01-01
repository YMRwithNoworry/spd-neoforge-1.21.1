#version 330 core
#moj_import <photon:particle.glsl>
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 ray;
out vec3 center;

void main() {
    ParticleData p = getParticleData();
    vec2 screen = p.UV * 2. - 1.;
    vec4 view = inverse(ProjMat) * vec4(screen, 0., 1.);
    mat3 inverseRotation = transpose(mat3(ModelViewMat));
    ray = inverseRotation * view.xyz;
    center = inverseRotation * (ModelViewMat * vec4(p.Position, 1.)).xyz;
    gl_Position = vec4(screen, .999999, 1.);
}
