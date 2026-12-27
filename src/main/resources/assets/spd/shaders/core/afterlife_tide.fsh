#version 330 core

in vec2 sea;
in float depth;
out vec4 fragColor;

void main() {
    float radius = length(sea);
    if (radius > .97 || radius < .24) discard;
    vec2 n = sea / radius;
    float a = atan(n.y,n.x);
    float swell = .063*sin(3.0*a+.68) + .034*cos(7.0*a) + .013*sin(16.0*a);
    float x = radius + swell - .64;
    float fibre = sin(39.0*a+19.0*x) + .43*sin(73.0*a-35.0*x);
    float crest = x + .009*fibre;
    float width = max(.0025,fwidth(crest));
    float rim = 1.0-smoothstep(.0,width*1.3,abs(crest));
    float foam = exp(-abs(crest)*36.0);
    float wake = abs(sin(crest*54.0+fibre*.5));
    float thread = exp(-wake*6.0)*exp(-abs(x)*10.0);
    float caustic = .5+.5*sin(12.0*a + fibre + 26.0*x);
    vec3 tint = mix(vec3(.12,.84,1.0),vec3(.91,.32,.96),.5+.5*sin(5.0*a+17.0*x));
    float alpha = (.36*rim+.33*foam+.51*thread+.075*exp(-abs(x)*8.0))*(.55+.45*caustic);
    alpha *= smoothstep(.24,.38,radius)*(1.0-smoothstep(.84,.97,radius))*smoothstep(.2,1.8,depth);
    fragColor = vec4(tint+vec3(.45,.55,.65)*rim,alpha);
}
