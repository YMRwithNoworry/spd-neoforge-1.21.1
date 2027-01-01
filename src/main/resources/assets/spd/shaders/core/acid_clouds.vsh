#version 330 core
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 ray;

void main() {
    ParticleData p = getParticleData();
    vec2 screen = p.UV * 2. - 1.;
    vec4 view = inverse(ProjMat) * vec4(screen, 0., 1.);
    ray = transpose(mat3(ModelViewMat)) * view.xyz;
    // Only shade sky pixels. The depth buffer rejects terrain and roofs.
    gl_Position = vec4(screen, .999999, 1.);
}
