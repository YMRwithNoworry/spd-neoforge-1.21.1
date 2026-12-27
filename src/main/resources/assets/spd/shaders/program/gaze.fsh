#version 150
uniform sampler2D DiffuseSampler;
uniform float Shock;
uniform float Despair;
uniform vec2 OutSize;
in vec2 uv;
out vec4 fragColor;

void main() {
    vec2 p = uv - 0.5;
    float r = length(p * vec2(OutSize.x / OutSize.y, 1.0));
    float wave = sin(39.0 * r + 25.0 * Shock) * Shock * Shock;
    vec2 sampleUV = clamp(uv + p * (0.044 * wave - 0.02 * Shock), 0.001, 0.999);
    vec4 scene = texture(DiffuseSampler, sampleUV);
    float sky = smoothstep(0.37, 0.96, uv.y);
    float edge = smoothstep(0.22, 0.9, r);
    vec3 tint = vec3(0.94, 0.79, 0.82) * (1.0 - 0.42 * sky - 0.22 * edge);
    fragColor = vec4(scene.rgb * mix(vec3(1.0), tint, Despair), scene.a);
}
