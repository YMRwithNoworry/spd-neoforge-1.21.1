#version 330 core
uniform float GameTime;
in vec2 plane;
in float layer;
in float depth;
out vec4 fragColor;

void main() {
    float r = length(plane);
    if (r < .56 || r > 1.17) discard;
    float a = atan(plane.y, plane.x);
    float t = GameTime * 150796.447; // one turn per second, seamless at day boundaries
    float warp = sin(13.*a - t) + .56*sin(31.*a + 2.*t) + .25*cos(67.*a - 3.*t);
    float x = r - 1. + .006*warp;
    float aa = max(.002, fwidth(x));
    float heat;
    float alpha;
    if (layer > .75) {
        // A narrow white-hot edge at the hit radius, with pressure ripples on its inner side.
        heat = 1. - smoothstep(.003, .008 + aa, abs(x));
        float halo = exp(-abs(x)*32.);
        float wake = sin(69.*x + 1.6*warp + t);
        float pulse = pow(max(0., wake), 6.) * exp(-abs(x)*7.) * step(x, 0.);
        alpha = .98*heat + .76*halo + .85*pulse;
    } else if (layer > .25) {
        float vein = x + .061 + .026*warp + .008*sin(89.*a + t);
        heat = exp(-abs(vein)*95.);
        alpha = (heat + .38*exp(-abs(vein+.04)*55.)) * smoothstep(-.6,.5,sin(7.*a+t)+warp);
    } else {
        // Split the crest into alternating radial shards, each with its own travel phase.
        float cell = (a / 6.2831853 + .5) * 192.;
        float seed = fract(sin(floor(cell)*17.13)*1234.5);
        float phase = fract(seed + t*.31831);
        float tail = abs(x + .15*phase - .055*seed);
        heat = 1. - phase;
        alpha = (1.-smoothstep(.03,.23,abs(fract(cell)-.5))) * exp(-tail*35.) * heat;
    }
    vec3 color = mix(vec3(1.18,.018,.035), vec3(1.7,.87,.32), heat*heat);
    alpha *= smoothstep(.25,1.65,depth) * smoothstep(.56,.74,r) * (1.-smoothstep(1.08,1.17,r));
    fragColor = vec4(color, min(1.,alpha));
}
