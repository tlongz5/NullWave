#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

uniform vec2 uResolution;
uniform float uTime;
uniform vec3 uEdge;
uniform vec3 uBody;
uniform vec3 uCore;
uniform float uPower;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.52;
    mat2 rot = mat2(0.8, -0.6, 0.6, 0.8);
    for (int i = 0; i < 3; i++) {
        v += a * noise(p);
        p = rot * p * 2.07 + vec2(3.1, 1.7);
        a *= 0.48;
    }
    return v;
}

float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b - a) / k, 0.0, 1.0);
    return mix(b, a, h) - k * h * (1.0 - h);
}

float flameLobe(vec2 q, float h, float r, float lean, float turb, float phase, float t) {
    float y = clamp(q.y / h, 0.0, 1.0);
    float profile = sin(pow(max(y, 0.0001), 0.62) * 3.14159265);
    float width = r * pow(max(profile, 0.0001), 0.72) * (1.0 - 0.34 * y);
    width += (turb - 0.5) * r * 0.30 * smoothstep(0.08, 0.85, y);

    float sway = lean * y * y
        + sin(y * 5.2 - t * 2.2 + phase) * 0.075 * y * (1.0 - 0.25 * y)
        + (turb - 0.5) * 0.12 * y;

    float dx = abs(q.x - sway) - max(width, 0.0);
    float dy = max(-q.y, q.y - h);
    return length(vec2(max(dx, 0.0), max(dy, 0.0))) + min(max(dx, dy), 0.0);
}

void main() {
    vec2 uv = gl_FragCoord.xy / max(uResolution, vec2(1.0));
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float scaleX = max(aspect / 0.75, 0.92);
    vec2 p = vec2((uv.x - 0.5) * 2.0 * scaleX, uv.y);

    float quietBlend = 1.0 - smoothstep(0.65, 1.0, uPower);
    float speed = mix(0.72 + clamp(uPower - 1.0, 0.0, 0.6) * 0.25, 0.48, quietBlend);
    float t = uTime * speed;
    float breath = 1.0 - quietBlend * 0.06 * (0.5 - 0.5 * sin(uTime * 2.1));
    float turb = fbm(vec2(p.x * 2.9, p.y * 3.4 - t * 2.1));

    // Twin-tongue stylized flame SDF (matches NullWave brand flame silhouette)
    float dMain = flameLobe(p - vec2(0.06, 0.13), 0.73 * breath, 0.42 * (1.0 - quietBlend * 0.06), 0.05, turb, 0.0, t);
    float dTongue = flameLobe(p - vec2(-0.18, 0.20), 0.48 * breath, 0.22 * (1.0 - quietBlend * 0.08), -0.15, turb, 1.85, t);
    float sdf = smin(dMain, dTongue, 0.085);

    float aa = 2.0 / max(min(uResolution.x, uResolution.y), 1.0);
    float bodyMask = 1.0 - smoothstep(-aa, aa * 1.4, sdf);

    // Volumetric internal heat ribbons
    float depth = clamp(-sdf / 0.34, 0.0, 1.0);
    float innerFlow = fbm(vec2(p.x * 3.8, p.y * 4.8 - t * 3.1));
    float heat = clamp(depth * 0.86 + (innerFlow - 0.45) * 0.34 * smoothstep(0.05, 0.45, depth), 0.0, 1.0);

    float verticalCore = smoothstep(0.12, 0.26, p.y) * (1.0 - smoothstep(0.38, 0.74, p.y));
    float coreMask = smoothstep(0.24, 0.88, heat) * (0.35 + 0.65 * verticalCore);

    // Crisp rim highlight inside the flame contour
    float rim = exp(-abs(sdf) * 26.0) * smoothstep(-0.08, 0.02, sdf) * 0.36;

    vec3 flameColor = mix(uEdge, uBody, smoothstep(0.04, 0.58, heat));
    flameColor = mix(flameColor, uCore, clamp(coreMask * 0.96, 0.0, 1.0));
    flameColor += uBody * pow(heat, 2.2) * 0.16 * uPower;
    flameColor += uCore * rim * 0.32;
    flameColor = clamp(flameColor, 0.0, 1.0);

    // Contour-hugging outer bloom + warm radial halo with soft edge fade
    float edgeFade = smoothstep(0.0, 0.12, uv.x) * smoothstep(1.0, 0.88, uv.x)
                   * smoothstep(0.0, 0.10, uv.y) * smoothstep(1.0, 0.90, uv.y);
    float dOuter = max(sdf, 0.0);
    float contourGlow = exp(-dOuter * 7.5) * 0.30;
    float radialBloom = exp(-4.8 * length(vec2(p.x * 1.25, (p.y - 0.42) * 1.35))) * 0.18;
    float halo = (contourGlow + radialBloom) * (0.72 + 0.28 * uPower) * edgeFade;

    // Rising embers
    float sparkAlpha = 0.0;
    vec3 sparkColor = vec3(0.0);
    for (int i = 0; i < 5; i++) {
        float idx = float(i);
        float life = fract(t * (0.26 + idx * 0.045) + idx * 0.21);
        float driftX = sin(idx * 4.3 + t * 2.1 + life * 6.283185) * (0.07 + life * 0.16) + (idx - 2.0) * 0.055;
        vec2 emberPos = vec2(driftX, 0.36 + life * 0.56);
        float dEmber = length((p - emberPos) * vec2(1.0, 1.15));
        float sizeScale = mix(0.022, 0.010, life);
        float ember = smoothstep(sizeScale + aa, 0.0, dEmber) * 0.95
                    + exp(-dEmber * 42.0) * 0.42;
        float fade = sin(life * 3.14159265);
        float w = ember * fade * edgeFade * clamp(uPower * 0.85, 0.45, 1.25);
        sparkAlpha += w;
        sparkColor += mix(uBody, uCore, 0.65) * w;
    }

    float glowOnly = halo * (1.0 - bodyMask);
    float totalAlpha = clamp(bodyMask + glowOnly + sparkAlpha * 0.85, 0.0, 1.0);
    vec3 glowCol = mix(uEdge, uBody, 0.35) * glowOnly;
    vec3 finalRgb = flameColor * bodyMask + glowCol + sparkColor;

    gl_FragColor = vec4(min(finalRgb, vec3(totalAlpha)), totalAlpha);
}
