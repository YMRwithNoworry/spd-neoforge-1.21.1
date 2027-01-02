#version 330 core
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;
in vec3 ray;
in vec3 center;
flat in vec3 eyeOffset;
in vec2 screen;
out vec4 fragColor;

const float radius = 1.8;

void main() {
    vec3 dir = normalize(ray);
    float along = dot(dir, center);
    float disc = along * along + radius * radius - dot(center, center);
    if (disc < 0.) discard;
    float entry = along - sqrt(disc);
    float hit = entry > .05 ? entry : along + sqrt(disc);
    if (hit < .05) discard;
    vec4 clip = ProjMat * ModelViewMat * vec4(eyeOffset + dir * hit, 1.);
    gl_FragDepth = .5 + .5 * clip.z / clip.w;

    vec3 n = (dir * hit - center) / radius;
    float rim = pow(1. - abs(dot(n, dir)), 2.);
    float t = GameTime * 3769.911;
    float angle = atan(n.z, n.x);
    float swell = .04 * sin(4. * angle + t) * (1. - n.y * n.y);
    float rings = .5 + .5 * cos(30. * (n.y + swell) - 2. * t);
    float crest = pow(rings, 12.);
    float secondary = pow(.5 + .5 * sin(44. * n.y + t + 3. * n.x), 8.);
    vec3 blue = mix(vec3(.035, .38, .92), vec3(.42, .93, 1.), rim + .23 * crest);
    float energy = .055 + .59 * rim + .19 * crest + .052 * secondary;
    if (entry <= .05) energy *= .24 * smoothstep(.3, 1.2, length(screen));
    fragColor = vec4(blue, energy);
}
