#version 330 core
uniform float GameTime;
in vec2 uv;
out vec4 fragColor;
void main() {
    float r = length(uv);
    if (r>1.) discard;
    float a = atan(uv.y,uv.x);
    float t = GameTime*2400.;
    float power = .55*exp(-4.8*r) + 2.*exp(-23.*r);
    float rim = abs(r-.25);
    power += .74*exp(-100.*rim);
    vec2 p = floor(uv*100.)*.01;
    for (int i=0;i<5;i++) {
        float k = float(i);
        float twist = a*(3.+k)+t+k*4.;
        float filament = r-.18-.064*sin(twist)-.031*cos(11.*twist-t);
        power += .46*exp(-145.*abs(filament));
    }
    float spark = sin(p.x*90.+t)*sin(p.y*76.-t*.75);
    power += smoothstep(.52,1.,spark)*(1.-smoothstep(.18,.36,r));
    vec3 tint = vec3(.36,.81,1.);
    fragColor = vec4(tint*power+vec3(.22)*power*power,1.);
}
