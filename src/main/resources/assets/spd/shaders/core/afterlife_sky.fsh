#version 150

uniform vec2 ScreenSize;
uniform float Time;
uniform vec3 CameraForward;
uniform vec3 CameraRight;
uniform vec3 CameraUp;
uniform float FovScale;

out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float valueNoise(vec2 p) {
    vec2 cell = floor(p);
    vec2 local = fract(p);
    vec2 blend = local * local * (3.0 - 2.0 * local);
    float lower = mix(hash21(cell), hash21(cell + vec2(1.0, 0.0)), blend.x);
    float upper = mix(hash21(cell + vec2(0.0, 1.0)), hash21(cell + vec2(1.0, 1.0)), blend.x);
    return mix(lower, upper, blend.y);
}

float cloudNoise(vec2 p) {
    float value = 0.0;
    float weight = 0.55;
    for (int octave = 0; octave < 2; octave++) {
        value += valueNoise(p) * weight;
        p = p * 2.02 + vec2(7.1, 3.7);
        weight *= 0.5;
    }
    return value;
}

void main() {
    vec2 screen = gl_FragCoord.xy / max(ScreenSize, vec2(1.0)) * 2.0 - 1.0;
    float aspect = ScreenSize.x / max(ScreenSize.y, 1.0);
    vec3 ray = normalize(CameraForward
            + CameraRight * screen.x * aspect * FovScale
            + CameraUp * screen.y * FovScale);

    // Equirectangular direction coordinates keep the sky anchored as the camera turns.
    vec2 uv = vec2(atan(ray.z, ray.x) * 0.15915494 + 0.5,
                   asin(clamp(ray.y, -1.0, 1.0)) * 0.31830989 + 0.5);
    float drift = Time * 0.018;
    float broadMist = cloudNoise(uv * vec2(4.0, 3.0) + vec2(drift, -drift * 0.45));
    float fineMist = cloudNoise(uv * vec2(11.0, 8.0) + vec2(-drift * 1.7, drift));

    // Reuse the two mist layers as a small refraction offset to keep fragment cost low.
    vec2 refracted = uv + vec2(broadMist - fineMist, fineMist - broadMist) * 0.035;
    vec2 mirrorCell = abs(fract(refracted * vec2(3.0, 2.0)) * 2.0 - 1.0);
    float mirrorCurveA = 0.48 + 0.12 * sin(mirrorCell.y * 7.0 + Time * 0.42);
    float mirrorCurveB = 0.52 + 0.10 * sin(mirrorCell.x * 8.0 - Time * 0.31);
    float mirrorA = exp(-abs(mirrorCell.x - mirrorCurveA) * 34.0);
    float mirrorB = exp(-abs(mirrorCell.y - mirrorCurveB) * 30.0);
    float mirrorC = exp(-abs(mirrorCell.x + mirrorCell.y - 0.9) * 22.0);

    vec3 lightDirection = normalize(vec3(0.32 + 0.08 * sin(Time * 0.08), 0.58, 0.72));
    float lightDisc = pow(max(dot(ray, lightDirection), 0.0), 18.0);
    float softGlow = exp(-max(0.0, 1.0 - dot(ray, lightDirection)) * 7.0);
    float horizonMist = exp(-abs(ray.y + 0.025) * 5.5);

    vec3 color = mix(vec3(0.22, 0.23, 0.25), vec3(0.62, 0.63, 0.65),
                     smoothstep(-0.52, 0.58, ray.y));
    color += vec3(0.30, 0.31, 0.32) * horizonMist * (0.42 + broadMist * 0.58);
    color += vec3(0.48, 0.49, 0.50) * softGlow * (0.24 + fineMist * 0.30);
    color += vec3(0.34, 0.35, 0.36) * lightDisc;
    color += vec3(0.12, 0.125, 0.13) * (mirrorA * 0.42 + mirrorB * 0.34 + mirrorC * 0.22);
    color *= 0.92 + broadMist * 0.12;

    float shimmer = pow(max(0.0, sin((uv.x * 41.0 + uv.y * 19.0 + Time * 0.06) * 6.28318)), 16.0)
            * smoothstep(0.1, 0.9, fineMist) * 0.08;
    color += vec3(shimmer);
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
