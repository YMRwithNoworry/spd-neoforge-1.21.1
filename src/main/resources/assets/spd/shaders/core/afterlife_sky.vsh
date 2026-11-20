#version 150

in vec3 Position;

void main() {
    // The dimension effect draws a camera-aligned full-screen quad before terrain.
    gl_Position = vec4(Position.xy, 0.0, 1.0);
}
