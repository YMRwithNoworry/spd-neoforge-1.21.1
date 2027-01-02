#version 150
in vec3 Position;
in vec3 Normal;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
out vec3 viewPosition;
out vec3 viewNormal;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.);
    viewPosition = view.xyz;
    viewNormal = mat3(ModelViewMat) * Normal;
    gl_Position = ProjMat * view;
}
