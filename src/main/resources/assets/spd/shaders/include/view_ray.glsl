// Minecraft applies walking and hurt transforms inside the projection matrix.
// Unproject the eye separately so its translation cannot tilt the ray.
vec3 viewEye(mat4 invProjection) {
    vec4 eye = invProjection[2];
    return eye.xyz / eye.w;
}

vec3 viewRay(mat4 invProjection, vec2 screen, vec3 eye) {
    vec4 point = invProjection * vec4(screen, 0., 1.);
    return point.xyz - eye * point.w;
}
