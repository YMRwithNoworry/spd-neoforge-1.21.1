#version 150

uniform sampler2D DiffuseSampler;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 color = texture(DiffuseSampler, texCoord);
    float grayscale = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    vec3 darkened = vec3(grayscale) * 0.45;
    fragColor = vec4(darkened, 1.0);
}
