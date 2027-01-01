#version 330 core
uniform mat4 ProjMat;
uniform mat4 ModelViewMat;
uniform float GameTime;
in vec3 ray;
in vec3 center;
flat in vec3 eyeOffset;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 v = fract(p.xyx * vec3(.1031,.103,.0973));
    v += dot(v,v.yzx + 33.33);
    return fract((v.x + v.y) * v.z);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}

mat2 turn(float a) {
    return mat2(cos(a),sin(a),-sin(a),cos(a));
}

float billows(vec2 p) {
    return .52*noise(p) + .27*noise(p*2.3) + .14*noise(p*5.2) + .07*noise(p*12.);
}

vec4 sky(vec3 d, float t) {
    vec3 haze = vec3(.26,.31,.34);
    if (d.y < .015) return vec4(haze, .96*smoothstep(-.13,.015,d.y));
    vec2 p = d.xz * max(5.,center.y+47.) / max(.045,d.y) - center.xz;
    float r = length(p);
    float a = atan(p.y,p.x);
    vec2 q = turn(-t*.09 - 2.3*log(1.+r*.023)) * p;
    vec2 cells = floor(q*.65)/.65;
    float cloud = billows(cells*.085) + .05*sin(r*.52 + 3.*a - t*1.2);
    float lower = billows(turn(.17)*cells*.115+vec2(t*.13,0));
    float detail = hash(floor(q*.77));
    float light = smoothstep(.12,.92,.84-cloud*.92+.37*lower+.09*detail);
    light *= smoothstep(7.,33.,r);
    vec3 silver = mix(vec3(.34,.48,.48),vec3(.48,.46,.65),.5+.5*cos(a+.5));
    vec3 color = mix(vec3(.025,.035,.052),silver,light*.68);
    float halo = exp(-abs(r-37.)*.085);
    color += silver * halo * (.09+.32*lower) * pow(.5+.5*sin(a*5.-t*2.),4.);
    color = mix(haze,color,smoothstep(.015,.4,d.y));
    return vec4(color,.994);
}

void main() {
    vec3 d = normalize(ray);
    float t = GameTime * 1200.;
    gl_FragDepth = .9999995;
    vec4 background = sky(d,t);
    fragColor = background;
    // Intersect the view ray with the vertical plane through the eye of the storm.
    float horizontal = max(.0001,length(d.xz));
    vec2 forward = d.xz/horizontal;
    float along = dot(center.xz,forward);
    if (along <= 0. || along > 225.) return;
    float side = dot(center.xz,vec2(-forward.y, forward.x));
    float y = d.y*along/horizontal - center.y;
    if (y < -7. || y > 52. || abs(side)>42.) return;
    float h = clamp(y/47.,0.,1.);
    float axis = 1.25*sin(h*5.+t*.42) + .55*sin(h*9.-t*.7);
    float radius = 3.3 + 4.8*h + 16.*pow(h,4.);
    float x = (side-axis)/radius;
    float dust = exp(-.022*side*side-.064*(y-1.)*(y-1.));
    if (abs(x)>1.85 && dust < .01) return;
    float angle = asin(clamp(x,-1.,1.)) + atan(forward.y,forward.x);
    float spin = angle + t*1.54 - y*.31;
    vec2 uv = vec2(spin*1.4,y*.47 - t*.57);
    float rolls = billows(floor(uv*5.)*.2);
    float lip = 1. + .32*(noise(vec2(y*.68,t*.6))-.5) + .42*(rolls-.5);
    float shell = 1.-smoothstep(lip-.15,lip+.09,abs(x));
    float ribbons = pow(.5+.5*sin(y*1.24-angle*1.9+t*1.62+rolls*4.),3.);
    float rubble = hash(floor(uv*1.75));
    float wisps = (1.-smoothstep(.8,1.72,abs(x)))*ribbons;
    float shade = .023 + .21*rolls*rolls + .039*ribbons + .041*abs(x) + .057*rubble;
    vec3 smoke = vec3(.80,.88,.99)*shade*(.8+.33*x);
    smoke += vec3(.081,.09,.1)*wisps;
    float grit = noise(vec2(side*.48+t,y*.63-t));
    smoke = mix(smoke,vec3(.38,.36,.32)*(.5+grit),dust);
    float opacity = max(shell, .68*wisps);
    opacity = max(opacity,.88*dust*(.63+grit));
    opacity *= smoothstep(-6.,.3,y)*(1.-smoothstep(41.,52.,y));
    if (opacity<.015) return;
    float depth = max(.1,(along-radius*sqrt(max(0.,1.-x*x)))/horizontal);
    vec4 clip = ProjMat * ModelViewMat * vec4(eyeOffset + d*depth, 1.);
    gl_FragDepth = .5+.5*clip.z/clip.w;
    float alpha = mix(opacity,1.,background.a);
    fragColor = vec4(mix(background.rgb,smoke,opacity/max(alpha,.001)),alpha);
}
