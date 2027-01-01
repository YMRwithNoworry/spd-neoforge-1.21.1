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
    vec2 corner = p.UV * 2.0 - 1.0;
    ray = toWorld * viewRay(invProjection, corner, eye);
    gl_Position = vec4(corner, 0., 1.);
}
