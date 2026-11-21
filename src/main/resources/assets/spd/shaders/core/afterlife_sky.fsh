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
    float weight = 0.57;
    float totalWeight = 0.0;
    for (int octave = 0; octave < 3; octave++) {
        value += valueNoise(p) * weight;
        totalWeight += weight;
        p = p * 2.03 + vec2(7.1, 3.7);
        weight *= 0.5;
    }
    return value / totalWeight;
}

void main() {
    vec2 screen = gl_FragCoord.xy / max(ScreenSize, vec2(1.0)) * 2.0 - 1.0;
    float aspect = ScreenSize.x / max(ScreenSize.y, 1.0);
    vec3 ray = normalize(CameraForward
            + CameraRight * screen.x * aspect * FovScale
            + CameraUp * screen.y * FovScale);

    // Equirectangular coordinates keep the drifting veil anchored to the sky.
    vec2 uv = vec2(atan(ray.z, ray.x) * 0.15915494 + 0.5,
                   asin(clamp(ray.y, -1.0, 1.0)) * 0.31830989 + 0.5);
    float drift = Time * 0.014;
    float broadMist = cloudNoise(uv * vec2(3.4, 2.7) + vec2(drift, -drift * 0.42));
    float fineMist = cloudNoise(uv * vec2(10.5, 8.0) + vec2(-drift * 1.45, drift * 0.8));
    float cloudForm = broadMist * 0.68 + fineMist * 0.32;
    float cloudDensity = smoothstep(0.43, 0.68, cloudForm);
    float cloudRim = exp(-abs(cloudForm - 0.57) * 15.0);

    // A veiled light source with restrained, slowly shifting shafts.
    vec3 lightDirection = normalize(vec3(0.30 + 0.07 * sin(Time * 0.07), 0.57, 0.76));
    float lightDot = dot(ray, lightDirection);
    float lightCore = pow(max(lightDot, 0.0), 150.0);
    float tightHalo = exp(-max(0.0, 1.0 - lightDot) * 8.0);
    float broadHalo = exp(-max(0.0, 1.0 - lightDot) * 2.2);

    vec3 lightRight = normalize(cross(lightDirection, vec3(0.0, 1.0, 0.0)));
    vec3 lightUp = cross(lightRight, lightDirection);
    vec2 lightPlane = vec2(dot(ray, lightRight), dot(ray, lightUp));
    float rayAngle = atan(lightPlane.y, lightPlane.x);
    float projectedRadius = length(lightPlane) / max(lightDot, 0.16);
    float rayPattern = pow(max(sin(rayAngle * 11.0 + Time * 0.16), 0.0), 12.0);
    float lightRays = rayPattern * exp(-projectedRadius * 1.65)
            * pow(max(lightDot, 0.0), 1.4) * (0.22 + cloudDensity * 0.78);

    float horizonMist = exp(-abs(ray.y + 0.025) * 4.6);
    vec3 color = mix(vec3(0.105, 0.115, 0.15), vec3(0.31, 0.28, 0.31),
                     smoothstep(-0.55, 0.50, ray.y));

    // Layered cloud shadows deepen the sky while the upper veil catches pale red light.
    color *= 1.0 - cloudDensity * 0.22;
    color += vec3(0.25, 0.19, 0.21) * horizonMist * (0.36 + broadMist * 0.42);
    color += vec3(0.23, 0.17, 0.19) * cloudDensity * 0.34;
    color += vec3(0.44, 0.31, 0.32) * cloudRim * (0.16 + tightHalo * 0.34);

    vec3 lightColor = vec3(1.0, 0.79, 0.76);
    color += lightColor * broadHalo * 0.14;
    color += lightColor * tightHalo * (0.24 + fineMist * 0.22);
    color += vec3(1.0, 0.91, 0.86) * lightCore * 0.36;
    color += vec3(0.75, 0.47, 0.45) * lightRays * 0.24;

    // Subtle liquid-metal fractures remain visible through the haze.
    vec2 mirrorCell = abs(fract((uv + vec2(broadMist - fineMist, fineMist - broadMist) * 0.025)
            * vec2(3.0, 2.0)) * 2.0 - 1.0);
    float mirrorCurveA = 0.48 + 0.12 * sin(mirrorCell.y * 7.0 + Time * 0.42);
    float mirrorCurveB = 0.52 + 0.10 * sin(mirrorCell.x * 8.0 - Time * 0.31);
    float mirrorA = exp(-abs(mirrorCell.x - mirrorCurveA) * 34.0);
    float mirrorB = exp(-abs(mirrorCell.y - mirrorCurveB) * 30.0);
    float mirrorC = exp(-abs(mirrorCell.x + mirrorCell.y - 0.9) * 22.0);
    color += vec3(0.045, 0.035, 0.04)
            * (mirrorA * 0.42 + mirrorB * 0.34 + mirrorC * 0.22) * (1.0 - cloudDensity * 0.55);

    float shimmer = pow(max(0.0, sin((uv.x * 41.0 + uv.y * 19.0 + Time * 0.06) * 6.28318)), 16.0)
            * smoothstep(0.48, 0.78, fineMist) * 0.045;
    color += vec3(shimmer * 0.92, shimmer * 0.78, shimmer * 0.78);

    // Gentle highlight rolloff preserves the misty glow without washing out the shadows.
    color = max(color, vec3(0.0));
    color = color / (1.0 + color * 0.16);
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
