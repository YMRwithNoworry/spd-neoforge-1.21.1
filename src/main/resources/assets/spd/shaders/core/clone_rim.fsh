#version 150
uniform float GameTime;
in vec3 viewPosition;
in vec3 viewNormal;
out vec4 fragColor;

void main() {
    float grazing = 1. - abs(dot(normalize(viewNormal), normalize(viewPosition)));
    float rim = pow(max(0., grazing), 2.2);
    float wave = .5 + .5 * sin(viewPosition.y * 16. - GameTime * 3769.911);
    vec3 tint = mix(vec3(.04, .52, .87), vec3(.40, .92, 1.), rim);
    fragColor = vec4(tint, .15 + .36 * rim + .045 * wave);
}
