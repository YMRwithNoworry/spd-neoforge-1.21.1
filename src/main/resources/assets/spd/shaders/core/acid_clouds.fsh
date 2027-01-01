#version 330 core
uniform float GameTime;
in vec3 ray;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(.1031, .1030, .0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3. - 2. * f);
    return mix(mix(hash(i), hash(i + vec2(1,0)), f.x),
               mix(hash(i + vec2(0,1)), hash(i + 1.), f.x), f.y);
}

void main() {
    vec3 d = normalize(ray);
    vec3 haze = vec3(.29, .33, .105);
    if (d.y < -.14) discard;
    if (d.y < -.04) {
        fragColor = vec4(haze, .96 * smoothstep(-.14, -.04, d.y));
        return;
    }
    vec2 slope = d.xz / max(.12, d.y + .23);
    vec2 wind = vec2(1., .32) * GameTime * 42.;
    vec3 sky = mix(vec3(.66, .70, .19), vec3(.23, .30, .075), max(d.y, 0.));
    float transmission = 1.;
    vec3 cloud = vec3(0.);
    // Integrate through a wind-sheared deck from its shadowed base to the lit cap.
    for (int i = 0; i < 7; i++) {
        float height = float(i) / 6.;
        vec2 p = slope * (2.3 + height * .49) + wind;
        float body = .56 * noise(p) + .28 * noise(p * 2.56 + wind * .09)
                   + .12 * noise(p * 6.7) + .04 * noise(p * 17.);
        float density = smoothstep(.32, .68, body - .48 * (height - .5) * (height - .5));
        vec3 light = mix(vec3(.068, .092, .05), vec3(.63, .67, .24),
                         clamp(.49 + height * .58 - density * .52, 0., 1.));
        cloud += transmission * density * light;
        transmission *= 1. - density;
        if (transmission < .025) break;
    }
    vec3 color = mix(haze, cloud + transmission * sky, smoothstep(-.04, .33, d.y));
    fragColor = vec4(color, .96);
}
