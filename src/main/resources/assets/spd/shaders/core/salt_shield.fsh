#version 330 core
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;
in vec3 ray;
in vec3 center;
flat in vec3 eyeOffset;
in vec2 screen;
out vec4 fragColor;

const float radius = 1.5;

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
    float t = GameTime * 37699.112;
    // Two families of sloping crystal edges meet in long diamonds.
    float angle = atan(n.z, n.x);
    vec2 lattice = vec2(angle * 3.8197186, n.y * 5.);
    vec2 cell = vec2(lattice.x + lattice.y, lattice.x - lattice.y);
    vec2 edge = abs(fract(cell + .5) - .5);
    float line = min(edge.x, edge.y);
    float width = clamp(fwidth(line), .003, .075);
    float facet = 1. - smoothstep(.004, .015 + width, line);
    float node = exp(-24. * length(edge));
    float crest = sin(5. * angle - t) * .055 + .56 * sin(t * .4);
    float band = exp(-22. * abs(n.y - crest));
    float glint = pow(.5 + .5 * cos(7. * angle + n.y * 9. + t), 6.);
    float energy = .045 + .74 * rim + band * .23
                 + (facet * (.19 + .42 * glint + .35 * band) + node * .84) * (1. - n.y * n.y);
    vec3 frost = mix(vec3(.23, .75, 1.), vec3(.77, .51, 1.), .5 + .5 * sin(angle * 3. + t + n.y));
    frost = mix(frost, vec3(.9, 1., 1.), clamp(node + rim + band, 0., 1.));
    if (entry <= .05) energy *= .32 * smoothstep(.43, 1.2, length(screen));
    fragColor = vec4(frost, min(.98, energy));
}
