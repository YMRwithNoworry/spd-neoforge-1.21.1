#version 330 core
#moj_import <photon:particle.glsl>
#moj_import <spd:view_ray.glsl>

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 ray;
out vec3 center;
flat out vec3 eyeOffset;
out vec2 screen;

void main() {
    ParticleData p = getParticleData();
    mat4 invProjection = inverse(ProjMat);
    vec3 eye = viewEye(invProjection);
    mat3 toWorld = transpose(mat3(ModelViewMat));
    eyeOffset = toWorld * eye;
    vec3 viewCenter = (ModelViewMat * vec4(p.Position, 1.)).xyz - eye;
    center = toWorld * viewCenter;
    vec2 corner = p.UV * 2. - 1.;
    screen = corner;
    // Bound the sphere in the rotated camera basis, including view bobbing.
    vec3 projected = (ProjMat * vec4(viewCenter, 0.)).xyw;
    vec2 rowSize = vec2(length(vec3(ProjMat[0].x, ProjMat[1].x, ProjMat[2].x)),
                        length(vec3(ProjMat[0].y, ProjMat[1].y, ProjMat[2].y)));
    if (projected.z > 1.81) {
        vec2 extent = projected.xy + corner * rowSize * 1.81;
        vec2 depth = projected.z - sign(extent * corner) * 1.81;
        screen = clamp(extent / depth, -1., 1.);
    }
    ray = toWorld * viewRay(invProjection, screen, eye);
    gl_Position = vec4(screen, 0., 1.);
}
