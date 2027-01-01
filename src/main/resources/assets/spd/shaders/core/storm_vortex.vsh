#version 330 core
#moj_import <photon:particle.glsl>
#moj_import <spd:view_ray.glsl>
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 ray;
out vec3 center;
flat out vec3 eyeOffset;

void main() {
    ParticleData p = getParticleData();
    mat4 invProjection = inverse(ProjMat);
    vec3 eye = viewEye(invProjection);
    mat3 toWorld = transpose(mat3(ModelViewMat));
    eyeOffset = toWorld * eye;
    vec3 viewCenter = (ModelViewMat * vec4(p.Position, 1.)).xyz - eye;
    center = toWorld * viewCenter;
    vec2 screen = p.UV * 2. - 1.;
    ray = toWorld * viewRay(invProjection, screen, eye);
    gl_Position = vec4(screen, .999999, 1.);
}
