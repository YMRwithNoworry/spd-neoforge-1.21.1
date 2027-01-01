#version 330 core
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform float GameTime;
in vec3 ray;
in vec3 center;
flat in vec3 eyeOffset;
out vec4 fragColor;

const float radius = 68.;

float honeycomb(vec2 uv) {
    vec2 period = vec2(1., 1.73205);
    vec2 a = mod(uv, period) - period * .5;
    vec2 b = mod(uv + period * .5, period) - period * .5;
    vec2 cell = abs(dot(a,a) < dot(b,b) ? a : b);
    float edge = .5 - max(cell.x, dot(cell, vec2(.5, .866025)));
    return 1. - smoothstep(.004, .015 + min(.04, fwidth(edge)), edge);
}

void main() {
    vec3 dir = normalize(ray);
    float along = dot(dir, center);
    float disc = along * along + radius * radius - dot(center, center);
    if (disc < 0.) discard;
    float entry = along - sqrt(disc);
    float distanceToShell = entry > .05 ? entry : along + sqrt(disc);
    vec3 pos = dir * distanceToShell - center;
    if (distanceToShell < .05 || pos.y < -3.) discard;
    vec4 clip = ProjMat * ModelViewMat * vec4(eyeOffset + dir * distanceToShell, 1.);
    gl_FragDepth = .5 + .5 * clip.z / clip.w;

    vec3 n = pos / radius;
    float rim = pow(1. - abs(dot(n, dir)), 3.);
    float time = GameTime * 37699.112;
    // Stereographic projection keeps the hexagonal lattice continuous across the apex.
    float grid = honeycomb(pos.xz / (1. + n.y) / 3.8);
    float flow = sin(pos.x * .2 + time) + cos(pos.z * .28 - time);
    float wave = pow(.5 + .5 * cos(pos.y * .31 - time + flow * .35), 14.);
    float seam = exp(-abs(pos.y - 1. + flow * .35) * .7);
    float energy = .055 + .45 * rim + .11 * wave + .55 * seam
                 + grid * (.24 + .32 * wave + .07 * flow);
    vec3 jade = mix(vec3(.045, .91, .67), vec3(.55, 1., .91), min(1., rim + wave + seam));
    fragColor = vec4(jade, min(.95, energy));
}
