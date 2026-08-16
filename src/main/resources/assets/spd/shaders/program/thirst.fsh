#version 150

uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Time;

in vec2 texCoord;

out vec4 fragColor;

float noise(vec2 point) {
    return fract(sin(dot(point, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec2 texel = 1.0 / max(InSize, vec2(1.0));
    vec2 uv = texCoord;

    float tapePosition = fract(Time * 0.45);
    float tapeBand = exp(-pow((uv.y - tapePosition) * 18.0, 2.0));
    float horizontalJitter = sin(uv.y * 155.0 + Time * 45.0) * (1.2 + tapeBand * 5.0);
    uv.x += horizontalJitter * texel.x;
    uv = clamp(uv, texel * 2.0, vec2(1.0) - texel * 2.0);

    vec3 blurred = texture(DiffuseSampler, uv).rgb * 0.20;
    blurred += texture(DiffuseSampler, uv + vec2(texel.x * 2.0, 0.0)).rgb * 0.12;
    blurred += texture(DiffuseSampler, uv - vec2(texel.x * 2.0, 0.0)).rgb * 0.12;
    blurred += texture(DiffuseSampler, uv + vec2(0.0, texel.y * 2.0)).rgb * 0.12;
    blurred += texture(DiffuseSampler, uv - vec2(0.0, texel.y * 2.0)).rgb * 0.12;
    blurred += texture(DiffuseSampler, uv + texel * 1.5).rgb * 0.08;
    blurred += texture(DiffuseSampler, uv - texel * 1.5).rgb * 0.08;
    blurred += texture(DiffuseSampler, uv + vec2(texel.x, -texel.y) * 1.5).rgb * 0.08;
    blurred += texture(DiffuseSampler, uv + vec2(-texel.x, texel.y) * 1.5).rgb * 0.08;

    vec3 splitColor = blurred;
    splitColor.r = texture(DiffuseSampler, uv + vec2(texel.x * 2.5, 0.0)).r;
    splitColor.b = texture(DiffuseSampler, uv - vec2(texel.x * 2.5, 0.0)).b;
    vec3 color = mix(blurred, splitColor, 0.22);

    float scanline = 0.94 + 0.06 * sin(uv.y * InSize.y * 3.14159265);
    float grain = (noise(floor(uv * InSize) + vec2(Time * 113.0, Time * 71.0)) - 0.5) * 0.045;
    color = color * scanline + grain;

    vec2 centered = (texCoord - 0.5) * vec2(InSize.x / max(InSize.y, 1.0), 1.0);
    float edge = smoothstep(0.25, 0.85, length(centered));
    color *= mix(1.0, 0.72, edge);

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
