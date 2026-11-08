precision highp float;

// Render target size (may be downscaled) and the logical view size in px
uniform vec2 uResolution;
uniform vec2 uViewSize;
// Position of the view on screen and the full display size (screenshot space)
uniform vec2 uViewOffset;
uniform vec2 uDisplaySize;
uniform float uDensity;
uniform float uProgress;

// Screenshot of the screen behind the overlay, pre-blurred at two strengths
uniform int uHasBackdrop;
uniform sampler2D uTexMid;
uniform sampler2D uTexLow;
uniform vec2 uMidTexel;
uniform vec2 uLowTexel;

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

const vec3 LUMA = vec3(0.299, 0.587, 0.114);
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

vec2 clampUV(vec2 uv) {
    return clamp(uv, vec2(0.001), vec2(0.999));
}

// Light blur: 5 taps on the 1/4 resolution texture
vec3 sampleMid(vec2 uv) {
    vec2 o = uMidTexel;
    vec3 c = texture2D(uTexMid, clampUV(uv)).rgb * 0.36;
    c += texture2D(uTexMid, clampUV(uv + vec2(o.x, o.y))).rgb * 0.16;
    c += texture2D(uTexMid, clampUV(uv + vec2(-o.x, o.y))).rgb * 0.16;
    c += texture2D(uTexMid, clampUV(uv + vec2(o.x, -o.y))).rgb * 0.16;
    c += texture2D(uTexMid, clampUV(uv + vec2(-o.x, -o.y))).rgb * 0.16;
    return c;
}

// Heavy frosted blur: 9 taps on the 1/16 resolution texture
vec3 sampleLow(vec2 uv) {
    vec2 o = uLowTexel * 0.9;
    vec3 c = texture2D(uTexLow, clampUV(uv)).rgb * 0.2;
    c += texture2D(uTexLow, clampUV(uv + vec2(o.x, 0.0))).rgb * 0.12;
    c += texture2D(uTexLow, clampUV(uv - vec2(o.x, 0.0))).rgb * 0.12;
    c += texture2D(uTexLow, clampUV(uv + vec2(0.0, o.y))).rgb * 0.12;
    c += texture2D(uTexLow, clampUV(uv - vec2(0.0, o.y))).rgb * 0.12;
    c += texture2D(uTexLow, clampUV(uv + o)).rgb * 0.08;
    c += texture2D(uTexLow, clampUV(uv - o)).rgb * 0.08;
    c += texture2D(uTexLow, clampUV(uv + vec2(o.x, -o.y))).rgb * 0.08;
    c += texture2D(uTexLow, clampUV(uv + vec2(-o.x, o.y))).rgb * 0.08;
    return c;
}

vec3 saturateColor(vec3 c, float amount) {
    return clamp(mix(vec3(dot(c, LUMA)), c, amount), 0.0, 1.0);
}

// Smallest white mix that lifts the color to the target luminance (keeps dark text readable)
float whiteMixFor(vec3 c, float targetLuma, float minMix) {
    float l = dot(c, LUMA);
    return clamp(max(minMix, (targetLuma - l) / max(1.0 - l, 0.001)), 0.0, 0.96);
}

// Refracted, frosted backdrop seen through a glass lens with the given rim factor
vec3 refractedBackdrop(vec2 suv, vec2 normal, float rim, float lensPx) {
    vec2 disp = -normal * rim * rim * lensPx / uDisplaySize;
    float rimMix = smoothstep(0.05, 0.7, rim);
    vec3 body = sampleLow(suv + disp);
    vec3 edge = vec3(
        sampleMid(suv + disp * 1.10).r,
        sampleMid(suv + disp).g,
        sampleMid(suv + disp * 0.90).b
    );
    return saturateColor(mix(body, edge, rimMix), 1.35);
}

void applyButton(
    inout vec3 col,
    vec2 p,
    vec2 suv,
    vec4 btn,
    float radius,
    vec4 tint,
    float aa
) {
    if (btn.z <= 1.0 || btn.w <= 1.0) return;
    float dp = uDensity;
    vec2 bp = p - btn.xy;
    float r = min(radius, min(btn.z, btn.w));
    float d = sdRoundBox(bp, btn.zw, r);

    // Soft contact shadow of the button on the card glass
    float contact = (1.0 - smoothstep(0.0, 7.0 * dp, d - 2.0 * dp)) * step(0.0, d);
    col *= 1.0 - 0.07 * contact;

    float m = 1.0 - smoothstep(-0.5 * aa, 0.5 * aa, d);
    if (m <= 0.0) return;

    float e = max(0.0, -d);
    float rim = clamp(1.0 - e / (12.0 * dp), 0.0, 1.0);
    vec2 n = sdRoundBoxNormal(bp, btn.zw, r);
    float facing = dot(n, LIGHT);

    vec3 c;
    if (uHasBackdrop == 1) {
        c = refractedBackdrop(suv, n, rim, 12.0 * dp);
        c = mix(c, vec3(1.0), mix(whiteMixFor(c, 0.90, 0.45), 0.30, rim * 0.6));
    } else {
        c = vec3(0.985);
    }
    c = mix(c, tint.rgb, tint.a);

    float isLight = 1.0 - tint.a;
    float rimLine = 1.0 - smoothstep(0.0, 1.2 * dp, e);
    c = mix(c, vec3(1.0), rimLine * (0.18 + 0.42 * max(facing, 0.0)) * (0.5 + 0.5 * isLight));
    float rx = (e - 2.5 * dp) / (2.0 * dp);
    float ridge = exp(-rx * rx);
    c += ridge * (0.10 * max(facing, 0.0) + 0.05 * max(-facing, 0.0));

    col = mix(col, clamp(c, 0.0, 1.0), m);
}

void main() {
    vec2 fragUV = vec2(gl_FragCoord.x / uResolution.x, 1.0 - gl_FragCoord.y / uResolution.y);
    vec2 p = fragUV * uViewSize;
    float aa = max(1.0, uViewSize.x / uResolution.x);
    float dp = uDensity;
    float prog = clamp(uProgress, 0.0, 1.0);
    vec2 suv = (p + uViewOffset) / max(uDisplaySize, vec2(1.0));

    bool hasCard = uCard.z > 1.0 && uCard.w > 1.0;
    vec2 cp = p - uCard.xy;
    float cr = min(uCardRadius, min(uCard.z, uCard.w));
    float dC = hasCard ? sdRoundBox(cp, uCard.zw, cr) : 1e5;

    // Wide, soft ambient shadow under the floating card
    float dS = hasCard ? sdRoundBox(cp - vec2(0.0, 18.0 * dp), uCard.zw, cr) : 1e5;
    float shadow = (1.0 - smoothstep(-28.0 * dp, 56.0 * dp, dS)) * 0.20;

    // Outside the card: slightly blurred and slightly dimmed screen
    vec3 outsideCol;
    float outsideA;
    if (uHasBackdrop == 1) {
        outsideCol = sampleMid(suv) * 0.88 * (1.0 - shadow);
        outsideA = prog;
    } else {
        // The OS blur-behind (if supported) provides the blur, we only dim a little
        outsideCol = vec3(0.0);
        outsideA = (0.20 + shadow) * prog;
    }

    vec3 premul = outsideCol * outsideA;
    float alpha = outsideA;

    float cardMask = 1.0 - smoothstep(-0.5 * aa, 0.5 * aa, dC);
    if (cardMask > 0.0) {
        float e = max(0.0, -dC);
        float rim = clamp(1.0 - e / (20.0 * dp), 0.0, 1.0);
        vec2 n = sdRoundBoxNormal(cp, uCard.zw, cr);
        float facing = dot(n, LIGHT);

        vec3 col;
        float cardA;
        if (uHasBackdrop == 1) {
            col = refractedBackdrop(suv, n, rim, 24.0 * dp);
            // Clear light glass: as little white as possible while keeping dark text readable,
            // and even less at the rim so refracted colors show through
            float k = whiteMixFor(col, 0.84, 0.36);
            col = mix(col, vec3(1.0), mix(k, k * 0.45, smoothstep(0.15, 1.0, rim)));
            cardA = prog;
        } else {
            col = vec3(0.975, 0.978, 0.985);
            cardA = 0.80 * prog;
        }

        // Soft top-to-bottom sheen
        float vy = clamp(cp.y / max(uCard.w, 1.0) * 0.5 + 0.5, 0.0, 1.0);
        col += vec3(0.04) * (1.0 - vy);

        // Specular rim: thin bright edge facing the light, faint on the opposite side
        float rimLine = 1.0 - smoothstep(0.0, 1.4 * dp, e);
        col = mix(col, vec3(1.0), rimLine * (0.30 + 0.55 * max(facing, 0.0)));
        float rx = (e - 3.5 * dp) / (2.6 * dp);
        float ridge = exp(-rx * rx);
        col += ridge * (0.14 * max(facing, 0.0) + 0.07 * max(-facing, 0.0));
        col *= 1.0 - 0.05 * rim * max(-facing, 0.0);

        applyButton(col, p, suv, uBtn0, uBtn0Radius, uBtn0Tint, aa);
        applyButton(col, p, suv, uBtn1, uBtn1Radius, uBtn1Tint, aa);

        col = clamp(col, 0.0, 1.0);
        alpha = mix(outsideA, cardA, cardMask);
        premul = mix(premul, col * cardA, cardMask);
    }

    // Avatar bubble: a round glass lens behind the mascot, straddling the card's top edge
    if (uAvatar.z > 1.0) {
        vec2 ap = p - uAvatar.xy;
        float ar = uAvatar.z;
        float dA = length(ap) - ar;

        // Soft drop shadow of the bubble on whatever is below it
        float bubbleShadow = (1.0 - smoothstep(-6.0 * dp, 22.0 * dp, length(ap - vec2(0.0, 8.0 * dp)) - ar)) * 0.16 * prog;
        premul *= 1.0 - bubbleShadow * step(0.0, dA);
        alpha = max(alpha, bubbleShadow * step(0.0, dA));

        float m = 1.0 - smoothstep(-0.5 * aa, 0.5 * aa, dA);
        if (m > 0.0) {
            float e = max(0.0, -dA);
            float rim = clamp(1.0 - e / (16.0 * dp), 0.0, 1.0);
            vec2 n = ap / max(length(ap), 0.001);
            float facing = dot(n, LIGHT);

            vec3 c;
            float bubbleA;
            if (uHasBackdrop == 1) {
                c = refractedBackdrop(suv, n, rim, 20.0 * dp);
                c = mix(c, vec3(1.0), mix(whiteMixFor(c, 0.88, 0.42), 0.25, rim * 0.7));
                bubbleA = prog;
            } else {
                c = vec3(0.985);
                bubbleA = 0.90 * prog;
            }
            // Soft brand tint, stronger toward the center so the white mascot separates from the glass
            float centerWeight = 1.0 - smoothstep(0.0, ar, length(ap)) * 0.45;
            c = mix(c, uAvatarTint.rgb, uAvatarTint.a * centerWeight);

            float rimLine = 1.0 - smoothstep(0.0, 1.4 * dp, e);
            c = mix(c, vec3(1.0), rimLine * (0.35 + 0.55 * max(facing, 0.0)));
            float rx = (e - 3.0 * dp) / (2.4 * dp);
            float ridge = exp(-rx * rx);
            c += ridge * (0.16 * max(facing, 0.0) + 0.08 * max(-facing, 0.0));
            c = clamp(c, 0.0, 1.0);

            float over = bubbleA * m;
            premul = c * over + premul * (1.0 - over);
            alpha = over + alpha * (1.0 - over);
        }
    }

    gl_FragColor = vec4(premul, alpha);
}
