#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Time;

in vec2 texCoord;

out vec4 fragColor;

float hash(vec2 point) {
    return fract(sin(dot(point, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 point) {
    vec2 cell = floor(point);
    vec2 local = fract(point);
    vec2 smoothLocal = local * local * (3.0 - 2.0 * local);
    float bottom = mix(hash(cell), hash(cell + vec2(1.0, 0.0)), smoothLocal.x);
    float top = mix(hash(cell + vec2(0.0, 1.0)), hash(cell + vec2(1.0, 1.0)), smoothLocal.x);
    return mix(bottom, top, smoothLocal.y);
}

float fbm(vec2 point) {
    float value = 0.0;
    float amplitude = 0.5;
    for (int i = 0; i < 4; i++) {
        value += amplitude * noise(point);
        point *= 2.03;
        amplitude *= 0.5;
    }
    return value;
}

void main() {
    vec2 texel = 1.0 / max(InSize, vec2(1.0));
    vec2 uv = texCoord;

    // 轻微模糊的水下画面
    vec3 color = texture(DiffuseSampler, uv).rgb * 0.55;
    color += texture(DiffuseSampler, uv + vec2(texel.x * 2.0, 0.0)).rgb * 0.11;
    color += texture(DiffuseSampler, uv - vec2(texel.x * 2.0, 0.0)).rgb * 0.11;
    color += texture(DiffuseSampler, uv + vec2(0.0, texel.y * 2.0)).rgb * 0.11;
    color += texture(DiffuseSampler, uv - vec2(0.0, texel.y * 2.0)).rgb * 0.11;

    // 偏青绿的病态色调
    float luminance = dot(color, vec3(0.299, 0.587, 0.114));
    color = mix(color, vec3(luminance) * vec3(0.62, 0.95, 0.86), 0.45);

    // 画面边缘向内蠕动的黑色触手
    vec2 edgeDistance = min(uv, vec2(1.0) - uv);
    float nearestEdge = min(edgeDistance.x, edgeDistance.y);
    float tendrilNoise = fbm(vec2((uv.x + uv.y) * 6.0, (uv.x - uv.y) * 4.0 + Time * 0.18));
    float tendril = smoothstep(0.26, 0.0, nearestEdge + tendrilNoise * 0.16 - 0.07);
    color = mix(color, color * vec3(0.06, 0.05, 0.07), clamp(tendril, 0.0, 1.0) * 0.92);

    // 偶尔闪过的暗红色金属冷光
    float glint = smoothstep(0.986, 1.0, fbm(uv * 7.0 + vec2(Time * 0.4, -Time * 0.3)));
    color += vec3(0.42, 0.06, 0.08) * glint;

    // 呼吸般的压暗与暗角
    float pulse = 0.86 + 0.14 * sin(Time * 1.7);
    vec2 centered = (texCoord - 0.5) * vec2(InSize.x / max(InSize.y, 1.0), 1.0);
    float vignette = smoothstep(0.25, 0.95, length(centered));
    color *= pulse * mix(1.0, 0.5, vignette);

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
