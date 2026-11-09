precision mediump float;

// Render target size (may be downscaled) and the logical view size in px
uniform vec2 uResolution;
uniform vec2 uViewSize;
uniform float uDensity;
uniform float uProgress;

// Translucency: the live screen behind shows through directly (no screenshot is used)
uniform float uOutsideDim;  // black alpha over the screen outside the card
uniform float uCardAlpha;   // white glass alpha of the card body

// Main card: (centerX, centerY, halfWidth, halfHeight) in view px
uniform vec4 uCard;
uniform float uCardRadius;

// Two glass buttons nested inside the card, each with its own tint (rgb, amount)
uniform vec4 uBtn0;
uniform float uBtn0Radius;
uniform vec4 uBtn0Tint;
uniform vec4 uBtn1;
uniform float uBtn1Radius;
uniform vec4 uBtn1Tint;

// Round glass bubble behind the mascot: (centerX, centerY, radius, unused) and its tint
uniform vec4 uAvatar;
uniform vec4 uAvatarTint;

// Light comes from the top-left (view space, y points down)
const vec2 LIGHT = vec2(-0.5547, -0.8321);

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// Outward normal of the rounded box at p
vec2 sdRoundBoxNormal(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    vec2 n;
    if (q.x > 0.0 && q.y > 0.0) {
        n = normalize(q);
    } else if (q.x > q.y) {
        n = vec2(1.0, 0.0);
    } else {
        n = vec2(0.0, 1.0);
    }
    return sign(p + vec2(1e-4)) * n;
}

// Premultiplied "source over" of a flat color layer
void over(inout vec3 P, inout float A, vec3 c, float a) {
    a = clamp(a, 0.0, 1.0);
    P = c * a + P * (1.0 - a);
    A = a + A * (1.0 - a);
}

// Thin specular edge + inner ridge that sell the glass thickness without any refraction
void glassEdge(inout vec3 P, inout float A, float e, float facing, float strength) {
    float dp = uDensity;
    float rimLine = 1.0 - smoothstep(0.0, 1.4 * dp, e);
    over(P, A, vec3(1.0), rimLine * (0.35 + 0.55 * max(facing, 0.0)) * strength);
    float rx = (e - 3.5 * dp) / (2.6 * dp);
    float ridge = exp(-rx * rx);
    over(P, A, vec3(1.0), ridge * (0.22 * max(facing, 0.0) + 0.10 * max(-facing, 0.0)) * strength);
}

void applyButton(inout vec3 P, inout float A, vec2 p, vec4 btn, float radius, vec4 tint, float aa) {
    if (btn.z <= 1.0 || btn.w <= 1.0) return;
    float dp = uDensity;
    vec2 bp = p - btn.xy;
    float r = min(radius, min(btn.z, btn.w));
    float d = sdRoundBox(bp, btn.zw, r);

    // Soft contact shadow of the button on the card glass
    float contact = (1.0 - smoothstep(0.0, 7.0 * dp, d - 2.0 * dp)) * step(0.0, d);
    over(P, A, vec3(0.0), 0.06 * contact);

    float m = 1.0 - smoothstep(-0.5 * aa, 0.5 * aa, d);
    if (m <= 0.0) return;

    float e = max(0.0, -d);
    vec2 n = sdRoundBoxNormal(bp, btn.zw, r);
    float facing = dot(n, LIGHT);

    // Light buttons: extra white glass on top of the card. Tinted buttons: dense colored glass.
    over(P, A, vec3(1.0), 0.42 * (1.0 - tint.a) * m);
    over(P, A, tint.rgb, tint.a * m);
    vec3 eP = vec3(0.0);
    float eA = 0.0;
    glassEdge(eP, eA, e, facing, 0.6 + 0.4 * (1.0 - tint.a));
    P = eP * m + P * (1.0 - eA * m);
    A = eA * m + A * (1.0 - eA * m);
}

void main() {
    vec2 fragUV = vec2(gl_FragCoord.x / uResolution.x, 1.0 - gl_FragCoord.y / uResolution.y);
    vec2 p = fragUV * uViewSize;
    float aa = max(1.0, uViewSize.x / uResolution.x);
    float dp = uDensity;

    bool hasCard = uCard.z > 1.0 && uCard.w > 1.0;
    vec2 cp = p - uCard.xy;
    float cr = min(uCardRadius, min(uCard.z, uCard.w));
    float dC = hasCard ? sdRoundBox(cp, uCard.zw, cr) : 1e5;

    // Outside: plain black dim over the live screen, a bit deeper in the card's soft shadow
    float dS = hasCard ? sdRoundBox(cp - vec2(0.0, 18.0 * dp), uCard.zw, cr) : 1e5;
    float shadow = (1.0 - smoothstep(-28.0 * dp, 56.0 * dp, dS)) * 0.18;
    float cardMask = 1.0 - smoothstep(-0.5 * aa, 0.5 * aa, dC);

    vec3 P = vec3(0.0);
    float A = (uOutsideDim + shadow * (1.0 - uOutsideDim)) * (1.0 - cardMask);

    if (cardMask > 0.0) {
        float e = max(0.0, -dC);
        float rim = clamp(1.0 - e / (20.0 * dp), 0.0, 1.0);
        vec2 n = sdRoundBoxNormal(cp, uCard.zw, cr);
        float facing = dot(n, LIGHT);

        // Body: translucent white glass, slightly brighter at the top, a little clearer at the rim
        float vy = clamp(cp.y / max(uCard.w, 1.0) * 0.5 + 0.5, 0.0, 1.0);
        vec3 body = mix(vec3(1.0), vec3(0.94, 0.95, 0.97), vy);
        float bodyA = uCardAlpha * mix(1.0, 0.80, smoothstep(0.2, 1.0, rim));
        over(P, A, body, bodyA * cardMask);

        // Faint darker band along the lower inner edge for depth
        over(P, A, vec3(0.0), 0.05 * rim * max(-facing, 0.0) * cardMask);

        vec3 eP = vec3(0.0);
        float eA = 0.0;
        glassEdge(eP, eA, e, facing, 1.0);
        P = eP * cardMask + P * (1.0 - eA * cardMask);
        A = eA * cardMask + A * (1.0 - eA * cardMask);

        applyButton(P, A, p, uBtn0, uBtn0Radius, uBtn0Tint, aa);
        applyButton(P, A, p, uBtn1, uBtn1Radius, uBtn1Tint, aa);
    }

    // Avatar bubble straddling the card's top edge
    if (uAvatar.z > 1.0) {
        vec2 ap = p - uAvatar.xy;
        float ar = uAvatar.z;
        float dA = length(ap) - ar;

        float bubbleShadow = (1.0 - smoothstep(-6.0 * dp, 22.0 * dp, length(ap - vec2(0.0, 8.0 * dp)) - ar)) * 0.14;
        over(P, A, vec3(0.0), bubbleShadow * step(0.0, dA));

        float m = 1.0 - smoothstep(-0.5 * aa, 0.5 * aa, dA);
        if (m > 0.0) {
            float e = max(0.0, -dA);
            vec2 n = ap / max(length(ap), 0.001);
            float facing = dot(n, LIGHT);
            // Brand tint stronger toward the center so the white mascot separates from the glass
            float centerWeight = 1.0 - smoothstep(0.0, ar, length(ap)) * 0.45;

            vec3 bP = vec3(0.0);
            float bA = 0.0;
            over(bP, bA, vec3(1.0), clamp(uCardAlpha + 0.15, 0.0, 0.95));
            over(bP, bA, uAvatarTint.rgb, uAvatarTint.a * centerWeight);
            glassEdge(bP, bA, e, facing, 1.0);
            P = bP * m + P * (1.0 - bA * m);
            A = bA * m + A * (1.0 - bA * m);
        }
    }

    // Fade the whole overlay in/out (premultiplied, so scale both)
    float prog = clamp(uProgress, 0.0, 1.0);
    gl_FragColor = vec4(P, A) * prog;
}
