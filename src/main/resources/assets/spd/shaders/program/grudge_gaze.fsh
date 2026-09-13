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
    vec2 aspect = vec2(InSize.x / max(InSize.y, 1.0), 1.0);
    vec2 centered = (texCoord - 0.5) * aspect;
    float radius = length(centered);
    vec2 direction = centered / max(radius, 1e-4);

    // 边缘权重：画面中央几乎无感，越靠边越强
    float edge = smoothstep(0.16, 0.92, radius);
    float pulse = 0.84 + 0.16 * sin(Time * 2.1);

    // 径向向外的扭曲：越靠边被拉得越开，fbm 让它缓慢蠕动
    float warpNoise = fbm(centered * 3.2 + vec2(Time * 0.19, -Time * 0.15));
    float warp = edge * edge * (0.010 + 0.028 * warpNoise) * pulse;
    vec2 uv = clamp(texCoord - direction / aspect * warp, texel * 2.0, vec2(1.0) - texel * 2.0);

    // 顺着扭曲方向做一点色散，边缘的血色会更"脏"
    float split = edge * 0.006 * pulse;
    vec2 splitOffset = direction / aspect * split;
    vec3 color = texture(DiffuseSampler, uv).rgb;
    color.r = texture(DiffuseSampler, clamp(uv + splitOffset, texel * 2.0, vec2(1.0) - texel * 2.0)).r;
    color.b = texture(DiffuseSampler, clamp(uv - splitOffset, texel * 2.0, vec2(1.0) - texel * 2.0)).b;

    // 血红色扭曲暗角：边缘混入暗红，脉络用 fbm 拉开浓淡
    float veins = fbm(centered * 5.4 + vec2(0.0, Time * 0.11));
    float blood = clamp(edge * (0.55 + 0.75 * veins), 0.0, 1.0) * pulse;
    vec3 bloodTint = vec3(0.34, 0.02, 0.05);
    color = mix(color, color * vec3(0.34, 0.06, 0.08) + bloodTint * (0.35 + 0.4 * veins), blood * 0.8);

    // 整体压暗一点点，边缘更暗，像被血色从四周包住
    color *= mix(1.0, 0.55, edge);

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
