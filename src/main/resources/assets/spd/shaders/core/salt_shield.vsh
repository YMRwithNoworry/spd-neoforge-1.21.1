#version 330 core
#moj_import <photon:particle.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 ray;
out vec3 center;
out vec2 screen;

void main() {
    ParticleData p = getParticleData();
    vec3 viewCenter = (ModelViewMat * vec4(p.Position, 1.)).xyz;
    center = transpose(mat3(ModelViewMat)) * viewCenter;
    vec2 corner = p.UV * 2. - 1.;
    screen = corner;
    // Bound distant shields to the projected enclosing box, including off-axis views.
    if (-viewCenter.z > 1.51) {
        vec2 extent = viewCenter.xy + corner * 1.51;
        vec2 depth = -viewCenter.z - sign(extent * corner) * 1.51;
        screen = clamp(extent * vec2(ProjMat[0][0], ProjMat[1][1]) / depth, -1., 1.);
    }
    vec4 view = inverse(ProjMat) * vec4(screen, 0., 1.);
    ray = transpose(mat3(ModelViewMat)) * view.xyz;
    gl_Position = vec4(screen, 0., 1.);
}
