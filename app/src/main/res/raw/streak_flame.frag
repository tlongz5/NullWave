precision mediump float;
uniform vec2 uResolution;
uniform float uTime;
uniform vec3 uEdge;
uniform vec3 uBody;
uniform vec3 uCore;
uniform float uPower;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}
float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), f.x), f.y);
}
float turbulence(vec2 p) {
    return noise(p) * 0.55 + noise(p * 2.03 + 4.7) * 0.28 + noise(p * 4.1) * 0.17;
}
void main() {
    vec2 uv = gl_FragCoord.xy / uResolution;
    vec2 p = vec2((uv.x - 0.5) * 2.0, uv.y);
    float t = uTime * 0.65;
    float y = clamp((p.y - 0.14) / 0.72, 0.0, 1.0);
    float flow = turbulence(vec2(p.x * 3.8, p.y * 4.5 - t * 2.6));
    float sway = sin(y * 5.0 - t * 1.7) * 0.12 * y + y * y * 0.11;
    float width = 0.53 * pow(max(0.0, sin(y * 3.14159)), 0.62);
    width *= 1.0 - y * 0.54;
    width += (flow - 0.46) * 0.16 * y;
    float edge = width - abs(p.x - sway);
    float tongueY = clamp((p.y - 0.24) / 0.52, 0.0, 1.0);
    float tongueWidth = 0.22 * pow(max(0.0, sin(tongueY * 3.14159)), 0.75);
    float tongueCenter = -0.25 - tongueY * 0.12 + sin(t * 1.3 + tongueY * 5.0) * 0.025;
    float tongue = tongueWidth - abs(p.x - tongueCenter);
    tongue -= (1.0 - step(0.24, p.y) * step(p.y, 0.76)) * 2.0;
    edge = max(edge, tongue);
    float notch = exp(-length((p - vec2(-0.19, 0.75)) * vec2(1.5, 1.0)) * 18.0) * 0.15;
    edge -= notch;
    float ends = smoothstep(0.13, 0.22, p.y) * (1.0 - smoothstep(0.81, 0.9, p.y));
    float body = smoothstep(-0.018, 0.035, edge) * ends;
    float heat = clamp(edge / max(width, 0.04), 0.0, 1.0);
    float core = smoothstep(0.10, 0.85, heat) * (1.0 - smoothstep(0.3, 0.72, p.y));
    vec3 flame = mix(uEdge, uBody, heat);
    flame = mix(flame, uCore, core * 0.96);
    flame += uBody * pow(heat, 3.0) * 0.18 * uPower;

    float halo = exp(-5.8 * length(vec2(p.x * 1.55, (p.y - 0.4) * 1.6)));
    float rim = exp(-abs(edge) * 30.0) * ends * 0.18;
    float glow = (halo * 0.16 + rim) * uPower;
    float spark = 0.0;
    for (int i = 0; i < 4; i++) {
        float seed = float(i);
        float phase = fract(t * (0.28 + seed * 0.03) + seed * 0.24);
        vec2 center = vec2(sin(seed * 7.0 + t) * (0.06 + phase * 0.14), 0.32 + phase * 0.59);
        float dotGlow = exp(-length((p - center) * vec2(1.0, 1.3)) * 170.0);
        spark += dotGlow * sin(phase * 3.14159) * 0.7;
    }
    float alpha = clamp(body + glow + spark, 0.0, 1.0);
    vec3 color = (flame * body + uEdge * glow + uCore * spark) / max(alpha, 0.001);
    gl_FragColor = vec4(clamp(color, 0.0, 1.0) * alpha, alpha);
}
