#version 150

uniform vec2 ScreenSize;
uniform float Time;
uniform float Swell;
uniform vec3 CameraForward;
uniform vec3 CameraRight;
uniform vec3 CameraUp;
uniform float FovScale;

out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(.1031, .1030, .0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f*f*(3.0-2.0*f);
    return mix(mix(hash(i), hash(i+vec2(1,0)), f.x),
               mix(hash(i+vec2(0,1)), hash(i+1.0), f.x), f.y);
}

float mist(vec2 p) {
    mat2 turn = mat2(1.6,1.2,-1.2,1.6);
    return .57*noise(p) + .28*noise(turn*p) + .15*noise(turn*turn*p);
}

vec3 spectrum(float x) {
    return .55 + .45*cos(vec3(0,2.1,4.2)+x);
}

// A tilted ring of light, seen again at a different angle through each facet.
vec3 vault(vec3 d, float t) {
    vec2 p = d.xz / (1.0 + abs(d.y));
    float haze = mist(p*4.0 + vec2(.023*t,.07));
    float veil = mist(p*11.0 - vec2(.012*t,haze));
    float arc = d.y + .17*Swell - .48 - .23*d.x + .17*d.z + .065*sin(4.0*d.z + .11*t);
    float fold = arc + .175*(haze-.5) + .065*(veil-.5);
    vec3 pearl = mix(vec3(.24,.75,.94),vec3(.92,.42,.87),smoothstep(-.7,.8,d.x+veil-.5));
    vec3 sky = mix(vec3(.018,.022,.075),vec3(.105,.105,.255),haze*haze);
    sky += pearl * (.34*exp(-abs(fold)*7.0) + .16*exp(-abs(fold)*38.0)) * (.28+veil);
    sky += spectrum(19.0*arc+2.0*haze+t*.09)*.13*exp(-abs(fold)*12.0);
    // Thin silver caustics along the underside of the suspended ocean.
    float ripples = abs(sin(73.0*fold + 6.0*veil + .28*t));
    sky += pearl * exp(-ripples*9.0) * exp(-abs(fold)*15.0) * .36;
    vec2 stars = p * 155.0;
    vec2 cell = floor(stars);
    float seed = hash(cell);
    vec2 point = fract(stars) - .18 - .64*vec2(hash(cell+3.0), hash(cell+7.0));
    sky += smoothstep(.932,1.0,seed) * exp(-dot(point,point)*86.0)
         * (.65+.27*sin(t*.65+seed*500.0)) * vec3(.74,.9,1);
    return sky;
}

void main() {
    vec2 screen = 2.0*gl_FragCoord.xy / ScreenSize - 1.0;
    screen.x *= ScreenSize.x / ScreenSize.y;
    vec3 ray = normalize(CameraForward + (screen.x*CameraRight + screen.y*CameraUp)*FovScale);
    float t = Time;
    float h = abs(ray.y);
    vec3 d = vec3(ray.x,h,ray.z);
    vec2 plane = ray.xz / (h + .018);
    float surface = mist(vec2(plane.x*.95,plane.y*2.3)+vec2(.06*t,.19*t));
    float reflection = 1.0-smoothstep(-.025,.0,ray.y);
    d.y += reflection*(surface-.5)*(.065+.105*Swell)*smoothstep(.015,.16,h);
    d = normalize(d);

    // Oblique triangular mirror plates. Keep wide gaps of uninterrupted darkness.
    vec2 grid = d.xz / (1.0+d.y) * vec2(6.0,3.7);
    grid += vec2(.21*grid.y + .18*sin(.072*t),.24*cos(.051*t));
    vec2 f = fract(grid);
    float flip = step(1.0, f.x+f.y);
    vec2 id = floor(grid) + flip*17.4;
    f = mix(f,1.0-f,flip);
    float edge = min(min(f.x,f.y),1.0-f.x-f.y);
    float seed = hash(id);
    float glass = smoothstep(.68-.15*Swell,.92,seed)*smoothstep(.035,.3,h);
    vec3 normal = normalize(vec3(hash(id+2.0)-.5, .74+.09*sin(t*.14+seed*7.0),hash(id+5.0)-.5));
    vec3 echo = reflect(d,normal);
    echo.y = abs(echo.y);
    vec3 col = vault(d,t);
    if (glass > .001) {
        vec3 through = refract(-d,normal,.76);
        through.y = abs(through.y);
        vec3 shifted = vault(normalize(mix(echo,through,.24)),t);
        col = mix(col,shifted.brg*.4+shifted*.78,glass*.86);
        col += glass*spectrum(seed*15.0+edge*23.0+t*.12)*(.07+.53*exp(-edge*180.0));
    }
    col *= mix(vec3(1),vec3(.65,.77,.94)*(.74+.46*surface),reflection);
    vec3 dusk = mix(vec3(.23,.65,.92),vec3(.96,.43,.74),.5+.45*sin(3.0*ray.x+ray.z+.06*t));
    col += dusk*(.42*exp(-h*10.0)+.24*exp(-h*42.0));
    // As the caustics descend, the zenith falls into shadow. Leave the
    // horizon steady so the player retains a reference during combat.
    col *= 1.0 - .54*Swell*smoothstep(.08,.68,h);
    col += vec3(.64,.92,1.0)*exp(-h*580.0);
    fragColor = vec4(col,1);
}
