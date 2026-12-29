#version 120
uniform sampler2D textMask;
uniform vec2 maskSize;
uniform vec2 textSize;
uniform float padding;
uniform float opacity;
uniform float time;
uniform bool shadowPass;
uniform vec3 palette[8];
varying vec2 uv;

float ramp(float x, float width) {
    return 1.0 - smoothstep(0.0, width, abs(x));
}

float seed(vec2 x) {
    return fract(sin(dot(x, vec2(35.11, 153.91))) * 19341.137);
}

float stars(vec2 uv, float clock) {
    vec2 cell = floor(uv);
    float rnd = seed(cell);
    vec2 offset = vec2(rnd, seed(cell + 7.1)) * 0.65 + 0.175;
    float blink = 0.55 + 0.45 * sin(clock + rnd * 31.0);
    return ramp(length(fract(uv) - offset), 0.16) * blink;
}

void main() {
    vec2 v = vec2(uv.x, 1.0 - uv.y);
    vec2 p = (v * maskSize - padding) / max(textSize.y, 1.0);
    float mode = floor(palette[3].r * 255.0 + 0.5);
    float t = time;
    float a = texture2D(textMask, uv).a;
    if (shadowPass) {
        gl_FragColor = vec4(vec3(0.038), a * opacity * .64);
        return;
    }
    float shade = .24;
    float highlight = 0.0;
    if (mode < .5) {
        highlight = .87 * ramp(fract(.19*p.x - .35*t + .35*p.y) - .5, .115);
        shade = .17 + .20 * (1.0 - p.y);
    } else if (mode < 1.5) {
        shade = .3 + .26 * sin(p.y*9.0 + sin(p.x*.95 + t*2.2));
        highlight = max(stars(p*8.0 + vec2(0.0,t*2.6), t*4.0), .42*pow(.5+.5*sin(p.x*3.1+t*3.6), 5.0));
    } else if (mode < 2.5) {
        float wave = sin(p.x*3.2-t*1.5) * cos(p.y*8.0+p.x);
        shade = .37 + .30*wave;
        highlight = .67 * ramp(sin(p.y*8.6 + wave + t*.6), .21);
    } else if (mode < 3.5) {
        shade = .35 + .23*cos(p.x*.6-t*.3);
        highlight = max(stars(p*10.0, t*2.2), .12 + .18*(1.0-p.y));
    } else if (mode < 4.5) {
        shade = .45 + .39*sin(p.x*2.7-p.y*4.5-t*1.5);
        highlight = .45*pow(.5+.5*sin(p.x*1.4 + p.y*4.7 + t*1.9), 4.0);
    } else if (mode < 5.5) {
        vec2 q = p - vec2(fract(t*.17)*9.0, .5);
        vec2 bent = p + .22 * q / (.17 + dot(q,q));
        shade = .47 + .37*sin(bent.x*1.7 + sin(bent.y*6.0 + bent.x*.66+t*.27));
        highlight = max(stars(bent*11.0, t), .41*ramp(length(q)-.35,.16));
    } else if (mode < 6.5) {
        shade = .31 + .13*cos(p.y*20.0);
        highlight = .86*ramp(fract(p.x*.13-t*.67+p.y*.11)-.5,.063);
    } else if (mode < 7.5) {
        vec2 trace = p * vec2(4.0, 7.0);
        float light = pow(.5+.5*sin(floor(trace.x)*.57-floor(trace.y)*.49-t*2.6), 6.0);
        highlight = light * max(ramp(fract(trace.x)-.5,.085), ramp(fract(trace.y)-.5,.085));
        shade = .16 + .20*(1.0-light);
    } else if (mode < 8.5) {
        float angle = .78 * floor(p.x*2.2);
        vec2 r = fract(p*vec2(2.2, 2.8)) - vec2(.5);
        float rune = max(ramp(abs(r.x)+abs(r.y)-.33,.075), ramp(r.y+.38*r.x,.052));
        highlight = .83*rune * (.5 + .5*sin(t*1.8+angle));
        shade = .41 + .27*sin(p.y*9.0+p.x*.85-t*.7);
    } else {
        float slit = step(.77,seed(vec2(floor(p.y*14.0),floor(t*9.0))));
        float offset = (seed(vec2(floor(t*9.0), floor(p.y*11.0)))-.5)*.18;
        a = mix(a, texture2D(textMask,uv+vec2(offset*textSize.y/maskSize.x,0.0)).a*.68, slit);
        highlight = .31 * slit;
        shade = .49 + .29*sin(p.y*21.0+t*5.0);
    }
    vec3 color = mix(mix(palette[0], palette[1], shade), palette[2], highlight);
    gl_FragColor = vec4(color, a*opacity);
}
